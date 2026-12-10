package com.wms.mq.consumer;

import com.rabbitmq.client.Channel;
import com.wms.mq.MqIdempotentService;
import com.wms.mq.RabbitMqConstants;
import com.wms.mq.message.InventoryChangedMessage;
import lombok.extern.log4j.Log4j2;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 看板/统计缓存异步失效消费者：订阅库存变动事件，在事务提交后清理汇总缓存。
 */
@Log4j2
@Component
@ConditionalOnProperty(name = "wms.mq.enabled", havingValue = "true")
public class DashboardCacheConsumer {

    private static final String INVENTORY_COUNT_CACHE_KEY = "wms:cache:inventory:total_count";

    private final StringRedisTemplate redisTemplate;
    private final MqIdempotentService idempotentService;

    @Autowired
    public DashboardCacheConsumer(@Autowired(required = false) StringRedisTemplate redisTemplate,
                                  MqIdempotentService idempotentService) {
        this.redisTemplate = redisTemplate;
        this.idempotentService = idempotentService;
    }

    @RabbitListener(queues = RabbitMqConstants.DASHBOARD_CACHE_QUEUE)
    public void onInventoryChanged(InventoryChangedMessage payload, Channel channel, Message message) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        if (payload == null) {
            channel.basicAck(deliveryTag, false);
            return;
        }
        if (!idempotentService.tryAcquire("dashboard-cache", payload.getMessageId())) {
            channel.basicAck(deliveryTag, false);
            return;
        }
        try {
            if (redisTemplate != null) {
                redisTemplate.delete(INVENTORY_COUNT_CACHE_KEY);
            }
            channel.basicAck(deliveryTag, false);
        } catch (RuntimeException e) {
            log.warn("看板缓存异步失效降级跳过: reason={}", e.getMessage());
            channel.basicAck(deliveryTag, false);
        }
    }
}
