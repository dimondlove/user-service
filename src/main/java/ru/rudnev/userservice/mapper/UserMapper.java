package ru.rudnev.userservice.mapper;

import org.springframework.stereotype.Component;
import ru.rudnev.userservice.dto.UserRequest;
import ru.rudnev.userservice.dto.UserResponse;
import ru.rudnev.userservice.entity.UserEntity;

/** Преобразует {@link UserEntity} в DTO и обратно. */
@Component
public class UserMapper {

    public UserEntity toEntity(UserRequest request) {
        return new UserEntity(request.name(), request.email(), request.age());
    }

    public void updateEntity(UserEntity userEntity, UserRequest request) {
        userEntity.setName(request.name());
        userEntity.setEmail(request.email());
        userEntity.setAge(request.age());
    }

    public UserResponse toResponse(UserEntity userEntity) {
        return new UserResponse(
                userEntity.getId(),
                userEntity.getName(),
                userEntity.getEmail(),
                userEntity.getAge(),
                userEntity.getCreatedAt());
    }
}