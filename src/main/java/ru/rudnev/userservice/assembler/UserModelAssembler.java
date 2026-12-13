package ru.rudnev.userservice.assembler;

import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;
import ru.rudnev.userservice.controller.UserController;
import ru.rudnev.userservice.dto.UserResponse;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/**
 * Добавляет к DTO пользователя ссылки HATEOAS.
 * Пользователь получает ссылки {@code self} и {@code users}, коллекция получает {@code self}.
 */
@Component
public class UserModelAssembler
        implements RepresentationModelAssembler<UserResponse, EntityModel<UserResponse>> {

    /** Название связи со списком всех пользователей. */
    public static final String USERS_REL = "users";

    @Override
    public EntityModel<UserResponse> toModel(UserResponse user) {
        return EntityModel.of(user,
                linkTo(methodOn(UserController.class).getById(user.id())).withSelfRel(),
                linkTo(methodOn(UserController.class).getAll()).withRel(USERS_REL));
    }

    @Override
    public CollectionModel<EntityModel<UserResponse>> toCollectionModel(
            Iterable<? extends UserResponse> users
    ) {
        CollectionModel<EntityModel<UserResponse>> model =
                RepresentationModelAssembler.super.toCollectionModel(users);
        model.add(linkTo(methodOn(UserController.class).getAll()).withSelfRel());
        return model;
    }
}