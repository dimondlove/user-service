package ru.rudnev.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.hateoas.server.core.Relation;

import java.time.LocalDateTime;

/**
 * Данные пользователя в ответе REST API.
 * Используется вместо сущности {@code UserEntity}, которая наружу не отдаётся.
 * Аннотация {@link Relation} задаёт имена элементов в HAL: {@code user} для одного
 * пользователя и {@code users} для списка в {@code _embedded}.
 *
 * @param id        идентификатор пользователя
 * @param name      имя пользователя
 * @param email     email пользователя
 * @param age       возраст пользователя
 * @param createdAt дата и время создания пользователя
 */
@Relation(collectionRelation = "users", itemRelation = "user")
@Schema(description = "Данные пользователя")
public record UserResponse(

        @Schema(description = "Идентификатор пользователя", example = "1")
        Long id,

        @Schema(description = "Имя пользователя", example = "Иван")
        String name,

        @Schema(description = "Email пользователя", example = "ivan@mail.ru")
        String email,

        @Schema(description = "Возраст пользователя", example = "25")
        int age,

        @Schema(description = "Дата и время создания", example = "2026-12-12T12:00:00.123456")
        LocalDateTime createdAt
) {
}