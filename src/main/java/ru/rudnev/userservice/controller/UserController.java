package ru.rudnev.userservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.rudnev.userservice.assembler.UserModelAssembler;
import ru.rudnev.userservice.dto.ApiError;
import ru.rudnev.userservice.dto.UserRequest;
import ru.rudnev.userservice.dto.UserResponse;
import ru.rudnev.userservice.service.UserService;

/** REST API для управления пользователями. Ответы содержат ссылки HATEOAS. */
@RestController
@RequestMapping("/api/users")
@Tag(name = "Пользователи", description = "Создание, чтение, обновление и удаление пользователей")
public class UserController {

    private final UserService userService;
    private final UserModelAssembler userModelAssembler;

    public UserController(UserService userService, UserModelAssembler userModelAssembler) {
        this.userService = userService;
        this.userModelAssembler = userModelAssembler;
    }

    @Operation(summary = "Получить всех пользователей",
            description = "Возвращает пользователей, отсортированных по id. "
                    + "Пользователи лежат в поле `_embedded.users`; если их нет, поле `_embedded` отсутствует.")
    @ApiResponse(responseCode = "200", description = "Список пользователей со ссылками")
    @GetMapping
    public CollectionModel<EntityModel<UserResponse>> getAll() {
        return userModelAssembler.toCollectionModel(userService.findAll());
    }

    @Operation(summary = "Получить пользователя по id")
    @ApiResponse(responseCode = "200", description = "Пользователь найден")
    @ApiResponse(responseCode = "400", description = "Идентификатор не является числом",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Пользователь не найден",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @GetMapping("/{id}")
    public EntityModel<UserResponse> getById(
            @Parameter(description = "Идентификатор пользователя", example = "1")
            @PathVariable Long id
    ) {
        return userModelAssembler.toModel(userService.findById(id));
    }

    @Operation(summary = "Создать пользователя",
            description = "После создания в заголовке `Location` возвращается ссылка на нового пользователя.")
    @ApiResponse(responseCode = "201", description = "Пользователь создан")
    @ApiResponse(responseCode = "400", description = "Невалидные данные или некорректный JSON",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Email уже занят",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PostMapping
    public ResponseEntity<EntityModel<UserResponse>> create(@Valid @RequestBody UserRequest request) {
        EntityModel<UserResponse> created = userModelAssembler.toModel(userService.create(request));
        return ResponseEntity
                .created(created.getRequiredLink(IanaLinkRelations.SELF).toUri())
                .body(created);
    }

    @Operation(summary = "Обновить пользователя",
            description = "Полная замена данных пользователя (имя, email, возраст).")
    @ApiResponse(responseCode = "200", description = "Пользователь обновлён")
    @ApiResponse(responseCode = "400", description = "Невалидные данные или некорректный JSON",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Пользователь не найден",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Email занят другим пользователем",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PutMapping("/{id}")
    public EntityModel<UserResponse> update(
            @Parameter(description = "Идентификатор пользователя", example = "1")
            @PathVariable Long id,
            @Valid @RequestBody UserRequest request
    ) {
        return userModelAssembler.toModel(userService.update(id, request));
    }

    @Operation(summary = "Удалить пользователя")
    @ApiResponse(responseCode = "204", description = "Пользователь удалён")
    @ApiResponse(responseCode = "404", description = "Пользователь не найден",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @Parameter(description = "Идентификатор пользователя", example = "1")
            @PathVariable Long id
    ) {
        userService.delete(id);
    }
}