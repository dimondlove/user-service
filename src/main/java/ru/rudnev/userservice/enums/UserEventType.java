package ru.rudnev.userservice.enums;

/**
 * Тип события, связанного с пользователем.
 * Передаётся в Kafka в поле {@code operation} и определяет, какое уведомление получит пользователь.
 */
public enum UserEventType {
    /** Пользователь создан. */
    CREATED,
    /** Пользователь удалён. */
    DELETED
}
