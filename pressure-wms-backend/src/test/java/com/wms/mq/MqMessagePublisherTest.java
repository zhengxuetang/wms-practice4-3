package com.wms.mq;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class MqMessagePublisherTest {

    @AfterEach
    void cleanupSync() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void skipsWhenDisabled() {
        MqProperties props = new MqProperties();
        props.setEnabled(false);
        RabbitTemplate template = mock(RabbitTemplate.class);
        MqMessagePublisher publisher = new MqMessagePublisher(props, template);

        publisher.publishAfterCommit("ex", "rk", "payload");

        verify(template, never()).convertAndSend(any(String.class), any(String.class), ArgumentMatchers.<Object>any(), any(CorrelationData.class));
    }

    @Test
    void sendsAfterTransactionCommitOnly() {
        MqProperties props = new MqProperties();
        props.setEnabled(true);
        RabbitTemplate template = mock(RabbitTemplate.class);
        MqMessagePublisher publisher = new MqMessagePublisher(props, template);

        TransactionSynchronizationManager.initSynchronization();
        publisher.publishAfterCommit("ex", "rk", "hello");

        verify(template, never()).convertAndSend(any(String.class), any(String.class), ArgumentMatchers.<Object>any(), any(CorrelationData.class));

        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCommit();
        }

        verify(template).convertAndSend(eq("ex"), eq("rk"), eq((Object) "hello"), any(CorrelationData.class));
    }

    @Test
    void setsDelayExpirationHeader() {
        MqProperties props = new MqProperties();
        props.setEnabled(true);
        RabbitTemplate template = mock(RabbitTemplate.class);
        MqMessagePublisher publisher = new MqMessagePublisher(props, template);

        publisher.publishDelayedAfterCommit("delay-ex", "delay-rk", "payload", 60_000L, "corr-1");

        ArgumentCaptor<MessagePostProcessor> processorCaptor = ArgumentCaptor.forClass(MessagePostProcessor.class);
        verify(template).convertAndSend(eq("delay-ex"), eq("delay-rk"), eq("payload"),
                processorCaptor.capture(), any(CorrelationData.class));

        Message msg = new Message(new byte[0], new MessageProperties());
        Message processed = processorCaptor.getValue().postProcessMessage(msg);
        assertEquals("60000", processed.getMessageProperties().getExpiration());
    }
}
