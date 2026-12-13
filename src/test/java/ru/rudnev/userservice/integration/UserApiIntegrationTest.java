package ru.rudnev.userservice.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.rudnev.userservice.dto.UserEvent;
import ru.rudnev.userservice.entity.UserEntity;
import ru.rudnev.userservice.enums.UserEventType;
import ru.rudnev.userservice.producer.UserEventProducer;
import ru.rudnev.userservice.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class UserApiIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:16-alpine").withInitScript("init.sql");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @MockitoBean
    private UserEventProducer userEventProducer;

    @BeforeEach
    void cleanDatabase() {
        userRepository.deleteAll();
    }

    private static String json(String name, String email, int age) {
        return "{\"name\": \"" + name + "\", \"email\": \"" + email + "\", \"age\": " + age + "}";
    }

    private long createViaApi(String name, String email, int age) throws Exception {
        String location = mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(name, email, age)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }

    @Test
    @DisplayName("POST: пользователь создаётся и сохраняется в БД")
    void create_persistsUser() throws Exception {
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Ivan", "ivan@mail.ru", 25)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Ivan"))
                .andExpect(jsonPath("$.email").value("ivan@mail.ru"))
                .andExpect(jsonPath("$.age").value(25))
                .andExpect(jsonPath("$.createdAt").exists());

        UserEntity saved = userRepository.findByEmail("ivan@mail.ru").orElseThrow();
        assertEquals("Ivan", saved.getName());
        assertEquals(1, userRepository.count());
        verify(userEventProducer).sendEvent(new UserEvent("ivan@mail.ru", UserEventType.CREATED));
    }

    @Test
    @DisplayName("POST: email приводится к нижнему регистру")
    void create_normalizesEmail() throws Exception {
        createViaApi("Ivan", "IVAN@Mail.RU", 25);

        assertTrue(userRepository.findByEmail("ivan@mail.ru").isPresent());
    }

    @Test
    @DisplayName("POST: дубликат email -> 409, в БД остаётся одна запись")
    void create_duplicateEmail_returns409() throws Exception {
        createViaApi("Ivan", "same@mail.ru", 25);

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Petr", "same@mail.ru", 30)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        assertEquals(1, userRepository.count());
    }

    @Test
    @DisplayName("POST: невалидные данные -> 400, в БД ничего не сохраняется")
    void create_invalid_returns400() throws Exception {
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("", "bad-email", 500)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.age").exists());

        assertEquals(0, userRepository.count());
    }

    @Test
    @DisplayName("GET /{id}: возвращает созданного пользователя")
    void getById_returnsUser() throws Exception {
        long id = createViaApi("Ivan", "ivan@mail.ru", 25);

        mockMvc.perform(get("/api/users/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Ivan"));
    }

    @Test
    @DisplayName("GET /{id}: нет пользователя -> 404")
    void getById_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/users/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("GET: список отсортирован по id")
    void getAll_returnsUsersOrderedById() throws Exception {
        createViaApi("First", "first@mail.ru", 20);
        createViaApi("Second", "second@mail.ru", 30);

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.users.length()").value(2))
                .andExpect(jsonPath("$._embedded.users[0].name").value("First"))
                .andExpect(jsonPath("$._embedded.users[1].name").value("Second"));
    }

    @Test
    @DisplayName("GET: пустая БД -> без _embedded")
    void getAll_empty_returnsNoEmbedded() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded").doesNotExist())
                .andExpect(jsonPath("$._links.self.href").exists());
    }

    @Test
    @DisplayName("PUT: изменения сохраняются в БД")
    void update_persistsChanges() throws Exception {
        long id = createViaApi("Ivan", "ivan@mail.ru", 25);

        mockMvc.perform(put("/api/users/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Ivan Petrov", "ivan.petrov@mail.ru", 26)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ivan Petrov"))
                .andExpect(jsonPath("$.email").value("ivan.petrov@mail.ru"))
                .andExpect(jsonPath("$.age").value(26));

        UserEntity updated = userRepository.findById(id).orElseThrow();
        assertEquals("Ivan Petrov", updated.getName());
        assertEquals("ivan.petrov@mail.ru", updated.getEmail());
        assertEquals(26, updated.getAge());
    }

    @Test
    @DisplayName("PUT: можно сохранить свой же email")
    void update_keepingOwnEmail_isAllowed() throws Exception {
        long id = createViaApi("Ivan", "ivan@mail.ru", 25);

        mockMvc.perform(put("/api/users/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Ivan New", "ivan@mail.ru", 25)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("PUT: email другого пользователя -> 409, данные не меняются")
    void update_emailOfAnotherUser_returns409() throws Exception {
        createViaApi("First", "first@mail.ru", 20);
        long secondId = createViaApi("Second", "second@mail.ru", 30);

        mockMvc.perform(put("/api/users/" + secondId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Second", "first@mail.ru", 30)))
                .andExpect(status().isConflict());

        assertEquals("second@mail.ru", userRepository.findById(secondId).orElseThrow().getEmail());
    }

    @Test
    @DisplayName("PUT: нет пользователя -> 404")
    void update_notFound_returns404() throws Exception {
        mockMvc.perform(put("/api/users/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Ivan", "ivan@mail.ru", 25)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE: пользователь удаляется, повторный GET -> 404")
    void delete_removesUser() throws Exception {
        long id = createViaApi("Ivan", "ivan@mail.ru", 25);

        mockMvc.perform(delete("/api/users/" + id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/users/" + id))
                .andExpect(status().isNotFound());
        assertEquals(0, userRepository.count());
        verify(userEventProducer).sendEvent(new UserEvent("ivan@mail.ru", UserEventType.DELETED));
    }

    @Test
    @DisplayName("DELETE: удаляет только указанного пользователя")
    void delete_removesOnlyGivenUser() throws Exception {
        long firstId = createViaApi("First", "first@mail.ru", 20);
        createViaApi("Second", "second@mail.ru", 30);

        mockMvc.perform(delete("/api/users/" + firstId)).andExpect(status().isNoContent());

        assertEquals(1, userRepository.count());
        assertEquals("Second", userRepository.findAll().get(0).getName());
    }

    @Test
    @DisplayName("DELETE: нет пользователя -> 404")
    void delete_notFound_returns404() throws Exception {
        mockMvc.perform(delete("/api/users/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("HATEOAS: по ссылке self из списка можно получить пользователя")
    void followSelfLinkFromCollection() throws Exception {
        long id = createViaApi("Ivan", "ivan@mail.ru", 25);

        String body = mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String href = JsonPath.read(body, "$._embedded.users[0]._links.self.href");

        mockMvc.perform(get(URI.create(href)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Ivan"));
    }

    @Test
    @DisplayName("HATEOAS: корневой ресурс ведёт на коллекцию пользователей")
    void rootLinksToUsers() throws Exception {
        mockMvc.perform(get("/api"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.users.href").value("http://localhost/api/users"));
    }

    @Test
    @DisplayName("Swagger: /v3/api-docs возвращает спецификацию с описанием эндпоинтов")
    void openApiDocs_areAvailable() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.info.title").value("User Service API"))
                .andExpect(jsonPath("$.paths['/api/users']").exists())
                .andExpect(jsonPath("$.paths['/api/users/{id}']").exists())
                .andExpect(jsonPath("$.paths['/api']").exists());
    }
}