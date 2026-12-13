package ru.rudnev.userservice.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.rudnev.userservice.dto.UserRequest;
import ru.rudnev.userservice.dto.UserResponse;
import ru.rudnev.userservice.exception.EmailAlreadyExistsException;
import ru.rudnev.userservice.exception.UserNotFoundException;
import ru.rudnev.userservice.service.UserService;
import org.springframework.context.annotation.Import;
import ru.rudnev.userservice.assembler.UserModelAssembler;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import(UserModelAssembler.class)
class UserControllerTest {

    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 11, 29, 12, 0);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    // GET /api/users

    @Test
    @DisplayName("GET /api/users: 200, пользователи в _embedded, ссылки HATEOAS")
    void getAll_returnsHalCollection() throws Exception {
        when(userService.findAll()).thenReturn(List.of(
                new UserResponse(1L, "Ivan", "ivan@mail.ru", 25, CREATED_AT),
                new UserResponse(2L, "Anna", "anna@mail.ru", 30, CREATED_AT)));

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.users.length()").value(2))
                .andExpect(jsonPath("$._embedded.users[0].id").value(1))
                .andExpect(jsonPath("$._embedded.users[0].name").value("Ivan"))
                .andExpect(jsonPath("$._embedded.users[0].email").value("ivan@mail.ru"))
                .andExpect(jsonPath("$._embedded.users[0].age").value(25))
                .andExpect(jsonPath("$._embedded.users[0].createdAt").exists())
                .andExpect(jsonPath("$._embedded.users[0]._links.self.href").value("http://localhost/api/users/1"))
                .andExpect(jsonPath("$._embedded.users[0]._links.users.href").value("http://localhost/api/users"))
                .andExpect(jsonPath("$._embedded.users[1].name").value("Anna"))
                .andExpect(jsonPath("$._links.self.href").value("http://localhost/api/users"));
    }


    @Test
    @DisplayName("GET /api/users: пустой список -> 200, без _embedded, ссылка self есть")
    void getAll_empty_returnsCollectionWithoutEmbedded() throws Exception {
        when(userService.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded").doesNotExist())
                .andExpect(jsonPath("$._links.self.href").value("http://localhost/api/users"));
    }

    // GET /api/users/{id}

    @Test
    @DisplayName("GET /api/users/{id}: 200, DTO и ссылки self/users")
    void getById_found_returnsUserWithLinks() throws Exception {
        when(userService.findById(1L)).thenReturn(new UserResponse(1L, "Ivan", "ivan@mail.ru", 25, CREATED_AT));

        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Ivan"))
                .andExpect(jsonPath("$.email").value("ivan@mail.ru"))
                .andExpect(jsonPath("$.age").value(25))
                .andExpect(jsonPath("$._links.self.href").value("http://localhost/api/users/1"))
                .andExpect(jsonPath("$._links.users.href").value("http://localhost/api/users"));
    }

    @Test
    @DisplayName("GET /api/users/{id}: нет пользователя -> 404")
    void getById_notFound_returns404() throws Exception {
        when(userService.findById(99L)).thenThrow(new UserNotFoundException(99L));

        mockMvc.perform(get("/api/users/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    @DisplayName("GET /api/users/abc: id не число -> 400")
    void getById_invalidId_returns400() throws Exception {
        mockMvc.perform(get("/api/users/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(userService);
    }

    // POST /api/users

    @Test
    @DisplayName("POST /api/users: 201, Location совпадает со ссылкой self")
    void create_valid_returns201() throws Exception {
        when(userService.create(any(UserRequest.class)))
                .thenReturn(new UserResponse(5L, "Ivan", "ivan@mail.ru", 25, CREATED_AT));

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"name": "Ivan", "email": "ivan@mail.ru", "age": 25}
                            """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/users/5"))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.name").value("Ivan"))
                .andExpect(jsonPath("$._links.self.href").value("http://localhost/api/users/5"));
    }

    @Test
    @DisplayName("POST /api/users: имя и email нормализуются до передачи в сервис")
    void create_normalizesInput() throws Exception {
        when(userService.create(any(UserRequest.class)))
                .thenReturn(new UserResponse(1L, "Ivan", "ivan@mail.ru", 25, CREATED_AT));

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "  Ivan  ", "email": "  IVAN@Mail.RU ", "age": 25}
                                """))
                .andExpect(status().isCreated());

        ArgumentCaptor<UserRequest> captor = ArgumentCaptor.forClass(UserRequest.class);
        verify(userService).create(captor.capture());
        assertEquals("Ivan", captor.getValue().name());
        assertEquals("ivan@mail.ru", captor.getValue().email());
        assertEquals(25, captor.getValue().age());
    }

    @Test
    @DisplayName("POST /api/users: email уже существует -> 409")
    void create_duplicateEmail_returns409() throws Exception {
        when(userService.create(any(UserRequest.class)))
                .thenThrow(new EmailAlreadyExistsException("ivan@mail.ru"));

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Ivan", "email": "ivan@mail.ru", "age": 25}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidBodies")
    @DisplayName("POST /api/users: невалидное тело -> 400, сервис не вызывается")
    void create_invalidBody_returns400(String description, String json, String field) throws Exception {
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors." + field).exists());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("POST /api/users: сломанный JSON -> 400")
    void create_malformedJson_returns400() throws Exception {
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ это не json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("POST /api/users: пустое тело -> 400")
    void create_noBody_returns400() throws Exception {
        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    // PUT /api/users/{id}

    @Test
    @DisplayName("PUT /api/users/{id}: 200 и обновлённый DTO")
    void update_valid_returns200() throws Exception {
        when(userService.update(eq(1L), any(UserRequest.class)))
                .thenReturn(new UserResponse(1L, "Ivan Petrov", "ivan.petrov@mail.ru", 26, CREATED_AT));

        mockMvc.perform(put("/api/users/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Ivan Petrov", "email": "ivan.petrov@mail.ru", "age": 26}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Ivan Petrov"))
                .andExpect(jsonPath("$.age").value(26));
    }

    @Test
    @DisplayName("PUT /api/users/{id}: нет пользователя -> 404")
    void update_notFound_returns404() throws Exception {
        when(userService.update(eq(99L), any(UserRequest.class))).thenThrow(new UserNotFoundException(99L));

        mockMvc.perform(put("/api/users/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Ivan", "email": "ivan@mail.ru", "age": 25}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PUT /api/users/{id}: email занят другим пользователем -> 409")
    void update_duplicateEmail_returns409() throws Exception {
        when(userService.update(eq(1L), any(UserRequest.class)))
                .thenThrow(new EmailAlreadyExistsException("anna@mail.ru"));

        mockMvc.perform(put("/api/users/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Ivan", "email": "anna@mail.ru", "age": 25}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("PUT /api/users/{id}: невалидное тело -> 400, сервис не вызывается")
    void update_invalidBody_returns400() throws Exception {
        mockMvc.perform(put("/api/users/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "", "email": "bad", "age": 500}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.age").exists());

        verifyNoInteractions(userService);
    }

    // DELETE /api/users/{id}

    @Test
    @DisplayName("DELETE /api/users/{id}: 204 без тела")
    void delete_existing_returns204() throws Exception {
        mockMvc.perform(delete("/api/users/1"))
                .andExpect(status().isNoContent());

        verify(userService).delete(1L);
    }

    @Test
    @DisplayName("DELETE /api/users/{id}: нет пользователя -> 404")
    void delete_notFound_returns404() throws Exception {
        doThrow(new UserNotFoundException(99L)).when(userService).delete(99L);

        mockMvc.perform(delete("/api/users/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    // данные для параметризованного теста

    static Stream<Arguments> invalidBodies() {
        String longName = "a".repeat(101);
        String longEmail = "a".repeat(150) + "@b.ru";
        return Stream.of(
                Arguments.of("пустое имя",
                        "{\"name\": \"   \", \"email\": \"a@b.ru\", \"age\": 20}", "name"),
                Arguments.of("нет имени",
                        "{\"email\": \"a@b.ru\", \"age\": 20}", "name"),
                Arguments.of("имя длиннее 100 символов",
                        "{\"name\": \"" + longName + "\", \"email\": \"a@b.ru\", \"age\": 20}", "name"),
                Arguments.of("email без @",
                        "{\"name\": \"Ivan\", \"email\": \"not-an-email\", \"age\": 20}", "email"),
                Arguments.of("email без домена верхнего уровня",
                        "{\"name\": \"Ivan\", \"email\": \"ivan@mail\", \"age\": 20}", "email"),
                Arguments.of("нет email",
                        "{\"name\": \"Ivan\", \"age\": 20}", "email"),
                Arguments.of("email длиннее 150 символов",
                        "{\"name\": \"Ivan\", \"email\": \"" + longEmail + "\", \"age\": 20}", "email"),
                Arguments.of("отрицательный возраст",
                        "{\"name\": \"Ivan\", \"email\": \"a@b.ru\", \"age\": -1}", "age"),
                Arguments.of("возраст больше 150",
                        "{\"name\": \"Ivan\", \"email\": \"a@b.ru\", \"age\": 151}", "age"),
                Arguments.of("нет возраста",
                        "{\"name\": \"Ivan\", \"email\": \"a@b.ru\"}", "age")
        );
    }
}