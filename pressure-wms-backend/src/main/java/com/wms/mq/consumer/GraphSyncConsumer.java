package com.wms.mq.consumer;

import com.rabbitmq.client.Channel;
import com.wms.mq.RabbitMqConstants;
import com.wms.mq.message.GraphSyncMessage;
import com.wms.service.GraphSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 知识图谱异步增量同步消费者：复用 kg_sync_job 持久化版本控制，消除上传接口的 Neo4j 同步阻塞。
 */
@Log4j2
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "wms.mq.enabled", havingValue = "true")
public class GraphSyncConsumer {

    private final GraphSyncService graphSyncService;

    @RabbitListener(queues = RabbitMqConstants.GRAPH_SYNC_QUEUE, concurrency = "1")
    public void onGraphSync(GraphSyncMessage payload, Channel channel, Message message) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        if (payload == null || payload.getOwnerUserId() == null || payload.getDocumentId() == null) {
            channel.basicAck(deliveryTag, false);
            return;
        }
        try {
            boolean ok = graphSyncService.process(payload.getOwnerUserId(), payload.getDocumentId());
            log.debug("图谱异步同步执行: owner={}, docId={}, ok={}",
                    payload.getOwnerUserId(), payload.getDocumentId(), ok);
            channel.basicAck(deliveryTag, false);
        } catch (RuntimeException e) {
            log.error("图谱异步同步异常: owner={}, docId={}",
                    payload.getOwnerUserId(), payload.getDocumentId(), e);
            throw e;
        }
    }
}
