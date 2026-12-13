package ru.rudnev.userservice.service;

import ru.rudnev.userservice.dto.UserRequest;
import ru.rudnev.userservice.dto.UserResponse;

import java.util.List;

/** Бизнес-операции над пользователями. */
public interface UserService {

    /**
     * Возвращает всех пользователей, отсортированных по id.
     *
     * @return список пользователей, пустой, если их нет
     */
    List<UserResponse> findAll();

    /**
     * Возвращает пользователя по идентификатору.
     *
     * @param id идентификатор пользователя
     * @return найденный пользователь
     * @throws ru.rudnev.userservice.exception.UserNotFoundException если пользователя нет
     */
    UserResponse findById(Long id);

    /**
     * Создаёт пользователя и после успешного commit публикует событие {@code CREATED}.
     *
     * @param request данные нового пользователя
     * @return созданный пользователь
     * @throws ru.rudnev.userservice.exception.EmailAlreadyExistsException если email уже занят
     */
    UserResponse create(UserRequest request);

    /**
     * Обновляет данные пользователя. Событие в Kafka при обновлении не отправляется.
     *
     * @param id      идентификатор пользователя
     * @param request новые данные пользователя
     * @return обновлённый пользователь
     * @throws ru.rudnev.userservice.exception.UserNotFoundException      если пользователя нет
     * @throws ru.rudnev.userservice.exception.EmailAlreadyExistsException если email занят другим пользователем
     */
    UserResponse update(Long id, UserRequest request);

    /**
     * Удаляет пользователя и после успешного commit публикует событие {@code DELETED}.
     *
     * @param id идентификатор пользователя
     * @throws ru.rudnev.userservice.exception.UserNotFoundException если пользователя нет
     */
    void delete(Long id);
}