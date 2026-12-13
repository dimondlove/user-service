package ru.rudnev.userservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/** Корневой ресурс API: отдаёт ссылки на остальные ресурсы, чтобы клиент мог по ним ориентироваться. */
@RestController
@RequestMapping("/api")
@Tag(name = "Корневой ресурс", description = "Точка входа в API со ссылками на ресурсы")
public class ApiRootController {

    @Operation(summary = "Точка входа в API",
            description = "Возвращает ссылки на доступные ресурсы (HATEOAS).")
    @ApiResponse(responseCode = "200", description = "Ссылки на ресурсы")
    @GetMapping
    public RepresentationModel<?> root() {
        RepresentationModel<?> model = new RepresentationModel<>();
        model.add(linkTo(methodOn(ApiRootController.class).root()).withSelfRel());
        model.add(linkTo(methodOn(UserController.class).getAll()).withRel("users"));
        return model;
    }
}