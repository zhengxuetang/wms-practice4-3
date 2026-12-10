package com.wms.mq.consumer;

import com.rabbitmq.client.Channel;
import com.wms.mq.MqIdempotentService;
import com.wms.mq.message.RagIndexMessage;
import com.wms.service.RagService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RagIndexConsumerTest {

    @Test
    void processesIndexTaskAndAcks() throws Exception {
        RagService ragService = mock(RagService.class);
        MqIdempotentService idempotent = mock(MqIdempotentService.class);
        Channel channel = mock(Channel.class);
        when(idempotent.tryAcquire("rag-index", "rag-1")).thenReturn(true);
        when(ragService.processAsyncIndex(10L, 20L, 1L)).thenReturn(true);

        RagIndexConsumer consumer = new RagIndexConsumer(ragService, idempotent);
        MessageProperties props = new MessageProperties();
        props.setDeliveryTag(3L);
        consumer.onRagIndex(new RagIndexMessage("rag-1", 10L, 20L, 1L, false),
                channel, new Message(new byte[0], props));

        verify(ragService).processAsyncIndex(10L, 20L, 1L);
        verify(channel).basicAck(3L, false);
    }

    @Test
    void skipsDuplicateIndexTaskAndAcks() throws Exception {
        RagService ragService = mock(RagService.class);
        MqIdempotentService idempotent = mock(MqIdempotentService.class);
        Channel channel = mock(Channel.class);
        when(idempotent.tryAcquire("rag-index", "rag-dup")).thenReturn(false);

        RagIndexConsumer consumer = new RagIndexConsumer(ragService, idempotent);
        MessageProperties props = new MessageProperties();
        props.setDeliveryTag(4L);
        consumer.onRagIndex(new RagIndexMessage("rag-dup", 10L, 20L, 1L, false),
                channel, new Message(new byte[0], props));

        verify(ragService, never()).processAsyncIndex(10L, 20L, 1L);
        verify(channel).basicAck(4L, false);
    }
}
