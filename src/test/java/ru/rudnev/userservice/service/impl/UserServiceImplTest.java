package ru.rudnev.userservice.service.impl;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ru.rudnev.userservice.dto.UserEvent;
import ru.rudnev.userservice.dto.UserRequest;
import ru.rudnev.userservice.dto.UserResponse;
import ru.rudnev.userservice.entity.UserEntity;
import ru.rudnev.userservice.enums.UserEventType;
import ru.rudnev.userservice.exception.EmailAlreadyExistsException;
import ru.rudnev.userservice.exception.UserNotFoundException;
import ru.rudnev.userservice.mapper.UserMapper;
import ru.rudnev.userservice.producer.UserEventProducer;
import ru.rudnev.userservice.repository.UserRepository;
import ru.rudnev.userservice.service.UserService;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserEventProducer userEventProducer;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserServiceImpl(userRepository, new UserMapper(), userEventProducer);
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private void commitCallbacks() {
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(TransactionSynchronization::afterCommit);
    }

    private static UserEntity userWithId(Long id, String name, String email, int age) {
        UserEntity user = new UserEntity(name, email, age);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    @Test
    @DisplayName("findAll: возвращает DTO, отсортированные по id")
    void findAll_returnsDtos() {
        when(userRepository.findAll(Sort.by("id"))).thenReturn(List.of(
                userWithId(1L, "Ivan", "ivan@mail.ru", 25),
                userWithId(2L, "Anna", "anna@mail.ru", 30)));

        List<UserResponse> result = userService.findAll();

        assertEquals(2, result.size());
        assertEquals(new UserResponse(1L, "Ivan", "ivan@mail.ru", 25, null), result.get(0));
        assertEquals("Anna", result.get(1).name());
    }

    @Test
    @DisplayName("findAll: пустой список")
    void findAll_empty() {
        when(userRepository.findAll(Sort.by("id"))).thenReturn(List.of());
        assertEquals(List.of(), userService.findAll());
    }

    @Test
    @DisplayName("findById: возвращает DTO")
    void findById_found() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(userWithId(1L, "Ivan", "ivan@mail.ru", 25)));

        UserResponse result = userService.findById(1L);

        assertEquals(1L, result.id());
        assertEquals("Ivan", result.name());
        assertEquals("ivan@mail.ru", result.email());
        assertEquals(25, result.age());
    }

    @Test
    @DisplayName("findById: нет пользователя -> UserNotFoundException")
    void findById_notFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(UserNotFoundException.class, () -> userService.findById(99L));
    }

    @Test
    @DisplayName("create: сохраняет пользователя и возвращает DTO с id")
    void create_savesUser() {
        when(userRepository.existsByEmail("ivan@mail.ru")).thenReturn(false);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> {
            UserEntity toSave = invocation.getArgument(0);
            ReflectionTestUtils.setField(toSave, "id", 7L);
            return toSave;
        });

        UserResponse result = userService.create(new UserRequest("Ivan", "ivan@mail.ru", 25));

        ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(captor.capture());
        assertEquals("Ivan", captor.getValue().getName());
        assertEquals("ivan@mail.ru", captor.getValue().getEmail());
        assertEquals(25, captor.getValue().getAge());
        assertEquals(7L, result.id());
        assertEquals("Ivan", result.name());
        verifyNoInteractions(userEventProducer); // событие ожидает commit
    }

    @Test
    @DisplayName("create: CREATED публикуется только после commit")
    void create_publishesCreatedEventAfterCommit() {
        when(userRepository.existsByEmail("ivan@mail.ru")).thenReturn(false);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> {
            UserEntity user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", 7L);
            return user;
        });

        userService.create(new UserRequest("Ivan", "ivan@mail.ru", 25));
        verifyNoInteractions(userEventProducer);

        commitCallbacks();

        verify(userEventProducer).sendEvent(new UserEvent("ivan@mail.ru", UserEventType.CREATED));
    }

    @Test
    @DisplayName("create: email уже существует -> исключение, save не вызывается")
    void create_duplicateEmail_throws() {
        when(userRepository.existsByEmail("ivan@mail.ru")).thenReturn(true);

        assertThrows(EmailAlreadyExistsException.class,
                () -> userService.create(new UserRequest("Ivan", "ivan@mail.ru", 25)));

        verify(userRepository, never()).save(any(UserEntity.class));
        verifyNoInteractions(userEventProducer);
    }

    @Test
    @DisplayName("update: меняет поля существующего пользователя")
    void update_changesFields() {
        UserEntity existing = userWithId(1L, "Ivan", "ivan@mail.ru", 25);
        when(userRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(userRepository.existsByEmailAndIdNot("ivan.petrov@mail.ru", 1L)).thenReturn(false);
        when(userRepository.saveAndFlush(existing)).thenReturn(existing);

        UserResponse result = userService.update(1L, new UserRequest("Ivan Petrov", "ivan.petrov@mail.ru", 26));

        assertEquals("Ivan Petrov", existing.getName());
        assertEquals("ivan.petrov@mail.ru", existing.getEmail());
        assertEquals(26, existing.getAge());
        assertEquals(new UserResponse(1L, "Ivan Petrov", "ivan.petrov@mail.ru", 26, null), result);
        verifyNoInteractions(userEventProducer);
    }

    @Test
    @DisplayName("update: нет пользователя -> UserNotFoundException")
    void update_notFound_throws() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class,
                () -> userService.update(99L, new UserRequest("Ivan", "ivan@mail.ru", 25)));

        verify(userRepository, never()).saveAndFlush(any(UserEntity.class));
    }

    @Test
    @DisplayName("update: email занят другим пользователем -> EmailAlreadyExistsException")
    void update_emailTakenByAnother_throws() {
        UserEntity existing = userWithId(1L, "Ivan", "ivan@mail.ru", 25);
        when(userRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(userRepository.existsByEmailAndIdNot("anna@mail.ru", 1L)).thenReturn(true);

        assertThrows(EmailAlreadyExistsException.class,
                () -> userService.update(1L, new UserRequest("Ivan", "anna@mail.ru", 25)));

        assertEquals("ivan@mail.ru", existing.getEmail());
        verify(userRepository, never()).saveAndFlush(any(UserEntity.class));
    }

    @Test
    @DisplayName("delete: удаляет пользователя, DELETED публикуется после commit")
    void delete_existing_publishesDeletedEventAfterCommit() {
        when(userRepository.findById(1L))
                .thenReturn(Optional.of(userWithId(1L, "Ivan", "ivan@mail.ru", 25)));

        userService.delete(1L);

        verify(userRepository).delete(any(UserEntity.class));
        verifyNoInteractions(userEventProducer);

        commitCallbacks();

        verify(userEventProducer).sendEvent(new UserEvent("ivan@mail.ru", UserEventType.DELETED));
    }

    @Test
    @DisplayName("delete: нет пользователя -> исключение, удаление и событие не выполняются")
    void delete_notFound_throws() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> userService.delete(99L));

        verify(userRepository, never()).delete(any(UserEntity.class));
        verifyNoInteractions(userEventProducer);
    }
}