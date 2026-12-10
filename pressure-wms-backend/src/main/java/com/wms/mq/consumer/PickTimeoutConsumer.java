package com.wms.mq.consumer;

import com.rabbitmq.client.Channel;
import com.wms.mq.MqIdempotentService;
import com.wms.mq.RabbitMqConstants;
import com.wms.mq.message.PickLockTimeoutMessage;
import com.wms.service.PickService;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 领料锁库超时自动释放消费者：消费死信队列到期消息，幂等释放未完结的锁定库存。
 */
@Log4j2
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "wms.mq.enabled", havingValue = "true")
public class PickTimeoutConsumer {

    private final PickService pickService;
    private final MqIdempotentService idempotentService;

    @RabbitListener(queues = RabbitMqConstants.PICK_TIMEOUT_QUEUE)
    public void onPickTimeout(PickLockTimeoutMessage payload, Channel channel, Message message) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        if (payload == null || payload.getPickId() == null) {
            channel.basicAck(deliveryTag, false);
            return;
        }
        if (!idempotentService.tryAcquire("pick-timeout", payload.getMessageId())) {
            log.info("领料超时消息重复投递，幂等跳过: pickId={}, msgId={}", payload.getPickId(), payload.getMessageId());
            channel.basicAck(deliveryTag, false);
            return;
        }
        try {
            boolean released = pickService.releaseTimeoutLock(payload.getPickId());
            log.info("领料锁库超时处理完成: pickId={}, released={}", payload.getPickId(), released);
            channel.basicAck(deliveryTag, false);
        } catch (RuntimeException e) {
            log.error("领料锁库超时处理异常: pickId={}", payload.getPickId(), e);
            throw e;
        }
    }
}
