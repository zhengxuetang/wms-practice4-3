package com.wms.mq.consumer;

import com.rabbitmq.client.Channel;
import com.wms.mq.MqIdempotentService;
import com.wms.mq.message.PickLockTimeoutMessage;
import com.wms.service.PickService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PickTimeoutConsumerTest {

    @Test
    void releasesLockAndAcksOnValidMessage() throws Exception {
        PickService pickService = mock(PickService.class);
        MqIdempotentService idempotent = mock(MqIdempotentService.class);
        Channel channel = mock(Channel.class);
        when(idempotent.tryAcquire("pick-timeout", "m-1")).thenReturn(true);
        when(pickService.releaseTimeoutLock(101L)).thenReturn(true);

        PickTimeoutConsumer consumer = new PickTimeoutConsumer(pickService, idempotent);
        MessageProperties props = new MessageProperties();
        props.setDeliveryTag(7L);
        consumer.onPickTimeout(new PickLockTimeoutMessage("m-1", 101L, "PK001", 1L, 0L),
                channel, new Message(new byte[0], props));

        verify(pickService).releaseTimeoutLock(101L);
        verify(channel).basicAck(7L, false);
    }

    @Test
    void skipsDuplicateMessageAndAcks() throws Exception {
        PickService pickService = mock(PickService.class);
        MqIdempotentService idempotent = mock(MqIdempotentService.class);
        Channel channel = mock(Channel.class);
        when(idempotent.tryAcquire("pick-timeout", "m-dup")).thenReturn(false);

        PickTimeoutConsumer consumer = new PickTimeoutConsumer(pickService, idempotent);
        MessageProperties props = new MessageProperties();
        props.setDeliveryTag(9L);
        consumer.onPickTimeout(new PickLockTimeoutMessage("m-dup", 101L, "PK001", 1L, 0L),
                channel, new Message(new byte[0], props));

        verify(pickService, never()).releaseTimeoutLock(101L);
        verify(channel).basicAck(9L, false);
    }

    @Test
    void propagatesExceptionWithoutAckOnFailure() throws Exception {
        PickService pickService = mock(PickService.class);
        MqIdempotentService idempotent = mock(MqIdempotentService.class);
        Channel channel = mock(Channel.class);
        when(idempotent.tryAcquire("pick-timeout", "m-err")).thenReturn(true);
        when(pickService.releaseTimeoutLock(101L)).thenThrow(new RuntimeException("db error"));

        PickTimeoutConsumer consumer = new PickTimeoutConsumer(pickService, idempotent);
        MessageProperties props = new MessageProperties();
        props.setDeliveryTag(11L);

        assertThrows(RuntimeException.class, () -> consumer.onPickTimeout(
                new PickLockTimeoutMessage("m-err", 101L, "PK001", 1L, 0L),
                channel, new Message(new byte[0], props)));

        verify(channel, never()).basicAck(11L, false);
    }
}
