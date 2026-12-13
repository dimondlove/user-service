package ru.rudnev.userservice.dto;

import ru.rudnev.userservice.enums.UserEventType;

/**
 * Событие о действии над пользователем.
 * Публикуется в Kafka (topic {@code user-events}) после успешного завершения транзакции
 * и обрабатывается сервисом notification-service.
 *
 * @param email     email пользователя; используется как ключ сообщения Kafka
 * @param operation тип операции над пользователем
 */
public record UserEvent(
        String email,
        UserEventType operation
) {
}
