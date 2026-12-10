package com.wms.mq.consumer;

import com.rabbitmq.client.Channel;
import com.wms.mq.MqIdempotentService;
import com.wms.mq.RabbitMqConstants;
import com.wms.mq.message.RagIndexMessage;
import com.wms.service.RagService;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 私有知识库异步抽取与向量化消费者。
 * 限制单消费者并发为 1，保护 JVM 内嵌 ONNX Runtime 内存峰值。
 */
@Log4j2
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "wms.mq.enabled", havingValue = "true")
public class RagIndexConsumer {

    private final RagService ragService;
    private final MqIdempotentService idempotentService;

    @RabbitListener(queues = RabbitMqConstants.RAG_INDEX_QUEUE, concurrency = "1")
    public void onRagIndex(RagIndexMessage payload, Channel channel, Message message) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        if (payload == null || payload.getDocumentId() == null || payload.getOwnerUserId() == null) {
            channel.basicAck(deliveryTag, false);
            return;
        }
        if (!idempotentService.tryAcquire("rag-index", payload.getMessageId())) {
            log.info("RAG 索引消息重复投递，幂等跳过: docId={}, msgId={}",
                    payload.getDocumentId(), payload.getMessageId());
            channel.basicAck(deliveryTag, false);
            return;
        }
        try {
            boolean processed = ragService.processAsyncIndex(
                    payload.getOwnerUserId(), payload.getDocumentId(), payload.getRevision());
            log.info("RAG 异步索引任务完成: docId={}, rev={}, processed={}",
                    payload.getDocumentId(), payload.getRevision(), processed);
            channel.basicAck(deliveryTag, false);
        } catch (RuntimeException e) {
            log.error("RAG 异步索引任务失败: docId={}, rev={}",
                    payload.getDocumentId(), payload.getRevision(), e);
            throw e;
        }
    }
}
