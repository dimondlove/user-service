package ru.rudnev.userservice.dto;

import java.time.LocalDateTime;

/**
 * Данные пользователя в ответе REST API.
 * Используется вместо сущности {@code UserEntity}, которая наружу не отдаётся.
 *
 * @param id        идентификатор пользователя
 * @param name      имя пользователя
 * @param email     email пользователя
 * @param age       возраст пользователя
 * @param createdAt дата и время создания пользователя
 */
public record UserResponse(
        Long id,
        String name,
        String email,
        int age,
        LocalDateTime createdAt
) {
}