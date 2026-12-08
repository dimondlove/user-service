package ru.rudnev.userservice.dto;

import ru.rudnev.userservice.entity.UserEventType;

public record UserEvent(
        String email,
        UserEventType operation
) {
}
