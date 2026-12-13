package ru.rudnev.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

/**
 * Тело запроса на создание и обновление пользователя.
 * Имя и email нормализуются до валидации: убираются пробелы по краям,
 * email приводится к нижнему регистру.
 *
 * @param name  имя пользователя, обязательное, до 100 символов
 * @param email email пользователя, обязательный, корректного формата, до 150 символов, уникальный
 * @param age   возраст пользователя, обязательный, от 0 до 150
 */
@Schema(description = "Данные для создания или обновления пользователя")
public record UserRequest(

        @Schema(description = "Имя пользователя", example = "Иван", maxLength = 100)
        @NotBlank(message = "Имя не может быть пустым")
        @Size(max = 100, message = "Имя слишком длинное (максимум 100 символов)")
        String name,

        @Schema(description = "Email пользователя, должен быть уникальным", example = "ivan@mail.ru", maxLength = 150)
        @NotBlank(message = "Email не может быть пустым")
        @Size(max = 150, message = "Email слишком длинный (максимум 150 символов)")
        @Pattern(regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$",
                message = "Некорректный формат email (пример: name@example.com)")
        String email,

        @Schema(description = "Возраст пользователя", example = "25", minimum = "0", maximum = "150")
        @NotNull(message = "Возраст обязателен")
        @Min(value = 0, message = "Возраст не может быть меньше 0")
        @Max(value = 150, message = "Возраст не может быть больше 150")
        Integer age
) {

    public UserRequest {
        name = name == null ? null : name.trim();
        email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}