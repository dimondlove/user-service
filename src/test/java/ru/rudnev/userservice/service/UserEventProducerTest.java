package ru.rudnev.userservice.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.util.ReflectionTestUtils;
import ru.rudnev.userservice.dto.UserEvent;
import ru.rudnev.userservice.entity.UserEventType;

import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserEventProducerTest {

    private static final String TOPIC = "user-events";

    private KafkaTemplate<String, UserEvent> kafkaTemplate;
    private UserEventProducer producer;

    @BeforeEach
    void setUp() {
        kafkaTemplate = mock(KafkaTemplate.class);
        producer = new UserEventProducer(kafkaTemplate);
        ReflectionTestUtils.setField(producer, "topic", TOPIC);
    }

    @Test
    @DisplayName("sendEvent: отправляет событие в настроенный topic с email в качестве key")
    @SuppressWarnings("unchecked")
    void sendEvent_sendsToKafka() {
        UserEvent event = new UserEvent("ivan@mail.ru", UserEventType.CREATED);
        CompletableFuture<SendResult<String, UserEvent>> future =
                CompletableFuture.completedFuture(null);

        when(kafkaTemplate.send(eq(TOPIC), eq("ivan@mail.ru"), eq(event))).thenReturn(future);

        producer.sendEvent(event);

        verify(kafkaTemplate).send(TOPIC, "ivan@mail.ru", event);
    }
}
