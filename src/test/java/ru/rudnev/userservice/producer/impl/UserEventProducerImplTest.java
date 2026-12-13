package ru.rudnev.userservice.producer.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.util.ReflectionTestUtils;
import ru.rudnev.userservice.dto.UserEvent;
import ru.rudnev.userservice.enums.UserEventType;

import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserEventProducerImplTest {

    private static final String TOPIC = "user-events";

    private KafkaTemplate<String, UserEvent> kafkaTemplate;
    private UserEventProducerImpl producer;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        kafkaTemplate = mock(KafkaTemplate.class);
        producer = new UserEventProducerImpl(kafkaTemplate);
        ReflectionTestUtils.setField(producer, "topic", TOPIC);
    }

    @Test
    @DisplayName("sendEvent: отправляет событие в настроенный topic с email в качестве key")
    void sendEvent_sendsToKafka() {
        UserEvent event = new UserEvent("ivan@mail.ru", UserEventType.CREATED);
        CompletableFuture<SendResult<String, UserEvent>> future =
                CompletableFuture.completedFuture(null);

        when(kafkaTemplate.send(eq(TOPIC), eq("ivan@mail.ru"), eq(event))).thenReturn(future);

        producer.sendEvent(event);

        verify(kafkaTemplate).send(TOPIC, "ivan@mail.ru", event);
    }
}