package com.wms.mq;

import lombok.extern.log4j.Log4j2;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

/**
 * 事务感知的 RabbitMQ 消息发布器：
 * 若当前线程处于活跃数据库事务中，则自动注册 {@code afterCommit} 回调后再发送，
 * 避免事务回滚产生“幽灵消息”或消费者先于事务提交读取到旧数据。
 */
@Log4j2
@Component
public class MqMessagePublisher {

    private final MqProperties mqProperties;
    private final RabbitTemplate rabbitTemplate;

    @Autowired
    public MqMessagePublisher(MqProperties mqProperties,
                              @Autowired(required = false) RabbitTemplate rabbitTemplate) {
        this.mqProperties = mqProperties;
        this.rabbitTemplate = rabbitTemplate;
    }

    public boolean isEnabled() {
        return mqProperties != null && mqProperties.isEnabled() && rabbitTemplate != null;
    }

    public void publishAfterCommit(String exchange, String routingKey, Object payload) {
        publishAfterCommit(exchange, routingKey, payload, null, null);
    }

    public void publishDelayedAfterCommit(String exchange, String routingKey, Object payload,
                                          long delayMs, String correlationId) {
        MessagePostProcessor ttlProcessor = message -> {
            message.getMessageProperties().setExpiration(String.valueOf(Math.max(1000L, delayMs)));
            return message;
        };
        publishAfterCommit(exchange, routingKey, payload, correlationId, ttlProcessor);
    }

    public void publishAfterCommit(String exchange, String routingKey, Object payload,
                                   String correlationId, MessagePostProcessor postProcessor) {
        if (!isEnabled()) {
            log.debug("MQ 未启用，跳过发送: exchange={}, routingKey={}", exchange, routingKey);
            return;
        }
        String finalId = (correlationId == null || correlationId.isBlank())
                ? UUID.randomUUID().toString() : correlationId;

        Runnable sendTask = () -> doSend(exchange, routingKey, payload, finalId, postProcessor);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sendTask.run();
                }
            });
        } else {
            sendTask.run();
        }
    }

    private void doSend(String exchange, String routingKey, Object payload,
                        String correlationId, MessagePostProcessor postProcessor) {
        try {
            CorrelationData correlation = new CorrelationData(correlationId);
            if (postProcessor != null) {
                rabbitTemplate.convertAndSend(exchange, routingKey, payload, postProcessor, correlation);
            } else {
                rabbitTemplate.convertAndSend(exchange, routingKey, payload, correlation);
            }
            log.debug("MQ 消息已发送: exchange={}, routingKey={}, correlationId={}",
                    exchange, routingKey, correlationId);
        } catch (RuntimeException e) {
            log.error("MQ 消息发送异常: exchange={}, routingKey={}, correlationId={}",
                    exchange, routingKey, correlationId, e);
        }
    }
}
