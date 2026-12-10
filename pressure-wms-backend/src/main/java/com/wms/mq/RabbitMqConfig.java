package com.wms.mq;

import lombok.extern.log4j.Log4j2;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ 拓扑声明、JSON 序列化及生产者 Confirm/Return 回调配置。
 * 仅在 {@code wms.mq.enabled=true} 时声明队列与连接回调，避免无 MQ 环境启动报错。
 */
@Log4j2
@Configuration
@ConditionalOnProperty(name = "wms.mq.enabled", havingValue = "true")
public class RabbitMqConfig {

    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        template.setMandatory(true);
        template.setConfirmCallback((correlationData, ack, cause) -> {
            String id = correlationData != null ? correlationData.getId() : "unknown";
            if (!ack) {
                log.error("RabbitMQ 消息投递到 Exchange 失败: correlationId={}, cause={}", id, cause);
            } else {
                log.debug("RabbitMQ 消息确认到达 Exchange: correlationId={}", id);
            }
        });
        template.setReturnsCallback(returned -> log.error(
                "RabbitMQ 消息未能路由到队列: exchange={}, routingKey={}, replyCode={}, replyText={}",
                returned.getExchange(), returned.getRoutingKey(),
                returned.getReplyCode(), returned.getReplyText()));
        return template;
    }

    // ===== 全局死信兜底 =====
    @Bean
    public DirectExchange globalDlxExchange() {
        return new DirectExchange(RabbitMqConstants.GLOBAL_DLX_EXCHANGE, true, false);
    }

    @Bean
    public Queue globalDeadLetterQueue() {
        return QueueBuilder.durable(RabbitMqConstants.GLOBAL_DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Binding globalDeadLetterBinding() {
        return BindingBuilder.bind(globalDeadLetterQueue())
                .to(globalDlxExchange())
                .with(RabbitMqConstants.GLOBAL_DEAD_LETTER_KEY);
    }

    // ===== 1. 领料锁库延迟队列与超时释放队列 =====
    @Bean
    public DirectExchange pickDelayExchange() {
        return new DirectExchange(RabbitMqConstants.PICK_DELAY_EXCHANGE, true, false);
    }

    @Bean
    public Queue pickDelayQueue() {
        return QueueBuilder.durable(RabbitMqConstants.PICK_DELAY_QUEUE)
                .deadLetterExchange(RabbitMqConstants.PICK_DLX_EXCHANGE)
                .deadLetterRoutingKey(RabbitMqConstants.PICK_TIMEOUT_KEY)
                .build();
    }

    @Bean
    public Binding pickDelayBinding() {
        return BindingBuilder.bind(pickDelayQueue())
                .to(pickDelayExchange())
                .with(RabbitMqConstants.PICK_LOCK_KEY);
    }

    @Bean
    public DirectExchange pickDlxExchange() {
        return new DirectExchange(RabbitMqConstants.PICK_DLX_EXCHANGE, true, false);
    }

    @Bean
    public Queue pickTimeoutQueue() {
        return QueueBuilder.durable(RabbitMqConstants.PICK_TIMEOUT_QUEUE)
                .deadLetterExchange(RabbitMqConstants.GLOBAL_DLX_EXCHANGE)
                .deadLetterRoutingKey(RabbitMqConstants.GLOBAL_DEAD_LETTER_KEY)
                .build();
    }

    @Bean
    public Binding pickTimeoutBinding() {
        return BindingBuilder.bind(pickTimeoutQueue())
                .to(pickDlxExchange())
                .with(RabbitMqConstants.PICK_TIMEOUT_KEY);
    }

    // ===== 2. AI 知识库与图谱异步任务 =====
    @Bean
    public TopicExchange aiExchange() {
        return new TopicExchange(RabbitMqConstants.AI_EXCHANGE, true, false);
    }

    @Bean
    public Queue ragIndexQueue() {
        return QueueBuilder.durable(RabbitMqConstants.RAG_INDEX_QUEUE)
                .deadLetterExchange(RabbitMqConstants.GLOBAL_DLX_EXCHANGE)
                .deadLetterRoutingKey(RabbitMqConstants.GLOBAL_DEAD_LETTER_KEY)
                .build();
    }

    @Bean
    public Binding ragIndexBinding() {
        return BindingBuilder.bind(ragIndexQueue())
                .to(aiExchange())
                .with(RabbitMqConstants.RAG_INDEX_PATTERN);
    }

    @Bean
    public Queue graphSyncQueue() {
        return QueueBuilder.durable(RabbitMqConstants.GRAPH_SYNC_QUEUE)
                .deadLetterExchange(RabbitMqConstants.GLOBAL_DLX_EXCHANGE)
                .deadLetterRoutingKey(RabbitMqConstants.GLOBAL_DEAD_LETTER_KEY)
                .build();
    }

    @Bean
    public Binding graphSyncBinding() {
        return BindingBuilder.bind(graphSyncQueue())
                .to(aiExchange())
                .with(RabbitMqConstants.GRAPH_SYNC_PATTERN);
    }

    // ===== 3. 库存变动事件驱动 =====
    @Bean
    public TopicExchange inventoryExchange() {
        return new TopicExchange(RabbitMqConstants.INVENTORY_EXCHANGE, true, false);
    }

    @Bean
    public Queue inventoryWarningQueue() {
        return QueueBuilder.durable(RabbitMqConstants.INVENTORY_WARNING_QUEUE)
                .deadLetterExchange(RabbitMqConstants.GLOBAL_DLX_EXCHANGE)
                .deadLetterRoutingKey(RabbitMqConstants.GLOBAL_DEAD_LETTER_KEY)
                .build();
    }

    @Bean
    public Binding inventoryWarningBinding() {
        return BindingBuilder.bind(inventoryWarningQueue())
                .to(inventoryExchange())
                .with(RabbitMqConstants.INVENTORY_CHANGED_KEY);
    }

    @Bean
    public Queue dashboardCacheQueue() {
        return QueueBuilder.durable(RabbitMqConstants.DASHBOARD_CACHE_QUEUE)
                .deadLetterExchange(RabbitMqConstants.GLOBAL_DLX_EXCHANGE)
                .deadLetterRoutingKey(RabbitMqConstants.GLOBAL_DEAD_LETTER_KEY)
                .build();
    }

    @Bean
    public Binding dashboardCacheBinding() {
        return BindingBuilder.bind(dashboardCacheQueue())
                .to(inventoryExchange())
                .with(RabbitMqConstants.INVENTORY_CHANGED_KEY);
    }
}
