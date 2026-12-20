package ru.rudnev.userservice.assembler;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import ru.rudnev.userservice.dto.UserResponse;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserModelAssemblerTest {

    private final UserModelAssembler assembler = new UserModelAssembler();

    @BeforeEach
    void setUp() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("toModel: содержимое сохраняется, добавлены ссылки self и users")
    void toModel_addsLinks() {
        UserResponse user = new UserResponse(1L, "Ivan", "ivan@mail.ru", 25, null);

        EntityModel<UserResponse> model = assembler.toModel(user);

        assertEquals(user, model.getContent());
        assertTrue(model.getRequiredLink("self").getHref().endsWith("/api/users/1"));
        assertTrue(model.getRequiredLink("users").getHref().endsWith("/api/users"));
    }

    @Test
    @DisplayName("toCollectionModel: каждый элемент со ссылками, у коллекции есть self")
    void toCollectionModel_addsLinks() {
        List<UserResponse> users = List.of(
                new UserResponse(1L, "Ivan", "ivan@mail.ru", 25, null),
                new UserResponse(2L, "Anna", "anna@mail.ru", 30, null));

        CollectionModel<EntityModel<UserResponse>> model = assembler.toCollectionModel(users);

        assertEquals(2, model.getContent().size());
        assertTrue(model.getRequiredLink("self").getHref().endsWith("/api/users"));
        model.getContent().forEach(item -> assertTrue(item.hasLink("self")));
    }
}