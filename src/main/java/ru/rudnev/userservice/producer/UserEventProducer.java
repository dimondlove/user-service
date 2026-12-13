package ru.rudnev.userservice.producer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import ru.rudnev.userservice.dto.UserEvent;

/**
 * Отправляет события о пользователях в Kafka.
 * Ключом сообщения служит email пользователя.
 */
@Component
public class UserEventProducer {

    private static final Logger log = LoggerFactory.getLogger(UserEventProducer.class);

    private final KafkaTemplate<String, UserEvent> kafkaTemplate;

    @Value("${app.kafka.topic.user-events}")
    private String topic;

    public UserEventProducer(KafkaTemplate<String, UserEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Асинхронно отправляет событие в Kafka. Результат отправки пишется в лог.
     *
     * @param event событие, которое нужно отправить
     */
    public void sendEvent(UserEvent event) {
        kafkaTemplate.send(topic, event.email(), event)
                .whenComplete((result, exception) -> {
                    if (exception != null) {
                        log.error("Ошибка отправки события в Kafka: {}", event, exception);
                    } else {
                        log.info("Событие отправлено в Kafka: topic={}, email={}, operation={}",
                                topic, event.email(), event.operation());
                    }
                });
    }
}