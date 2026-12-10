package com.wms.mq.consumer;

import com.rabbitmq.client.Channel;
import com.wms.dto.InventoryWarning;
import com.wms.mq.MqIdempotentService;
import com.wms.mq.RabbitMqConstants;
import com.wms.mq.message.InventoryChangedMessage;
import com.wms.service.InventoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

/**
 * 库存变动预警检测消费者：在库存变更事务提交后异步核对预警阈值。
 */
@Log4j2
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "wms.mq.enabled", havingValue = "true")
public class InventoryWarningConsumer {

    private final InventoryService inventoryService;
    private final MqIdempotentService idempotentService;

    @RabbitListener(queues = RabbitMqConstants.INVENTORY_WARNING_QUEUE)
    public void onInventoryChanged(InventoryChangedMessage payload, Channel channel, Message message) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        if (payload == null || payload.getMaterialId() == null) {
            channel.basicAck(deliveryTag, false);
            return;
        }
        if (!idempotentService.tryAcquire("inventory-warning", payload.getMessageId())) {
            channel.basicAck(deliveryTag, false);
            return;
        }
        try {
            List<InventoryWarning> warnings = inventoryService.getInventoryWarnings();
            warnings.stream()
                    .filter(w -> Objects.equals(payload.getMaterialId(), w.getMaterialId()))
                    .forEach(w -> log.warn("库存预警触发: materialId={}, code={}, level={}, msg={}",
                            w.getMaterialId(), w.getMaterialCode(), w.getWarningLevel(), w.getWarningMessage()));
            channel.basicAck(deliveryTag, false);
        } catch (RuntimeException e) {
            log.error("库存预警异步检查异常: materialId={}", payload.getMaterialId(), e);
            throw e;
        }
    }
}
