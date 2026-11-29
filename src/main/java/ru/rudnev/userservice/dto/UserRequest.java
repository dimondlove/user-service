package ru.rudnev.userservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

public record UserRequest(

        @NotBlank(message = "Имя не может быть пустым")
        @Size(max = 100, message = "Имя слишком длинное (максимум 100 символов)")
        String name,

        @NotBlank(message = "Email не может быть пустым")
        @Size(max = 150, message = "Email слишком длинный (максимум 150 символов)")
        @Pattern(regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$",
                message = "Некорректный формат email (пример: name@example.com)")
        String email,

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