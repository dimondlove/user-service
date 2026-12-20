package ru.rudnev.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "Описание ошибки")
public record ApiError(

        @Schema(description = "HTTP-статус", example = "404")
        int status,

        @Schema(description = "Описание HTTP-статуса", example = "Not Found")
        String error,

        @Schema(description = "Сообщение об ошибке", example = "Пользователь с id=99 не найден")
        String message,

        @Schema(description = "Ошибки валидации по полям (имя поля -> сообщение)")
        Map<String, String> fieldErrors,

        @Schema(description = "Время формирования ответа", example = "2026-12-12T12:00:00.123456")
        LocalDateTime timestamp
) {
}