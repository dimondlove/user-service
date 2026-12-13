package ru.rudnev.userservice.dto;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Единый формат ответа REST API при ошибке.
 *
 * @param status      HTTP-статус ответа
 * @param error       текстовое описание HTTP-статуса
 * @param message     описание ошибки для клиента
 * @param fieldErrors ошибки валидации по полям (имя поля -> сообщение);
 *                    пустая карта, если ошибка не связана с валидацией
 * @param timestamp   время формирования ответа
 */
public record ApiError(
        int status,
        String error,
        String message,
        Map<String, String> fieldErrors,
        LocalDateTime timestamp
) {
}