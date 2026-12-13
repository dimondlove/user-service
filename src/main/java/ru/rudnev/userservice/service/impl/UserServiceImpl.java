package ru.rudnev.userservice.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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

@Service
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private static final Logger log = LoggerFactory.getLogger(UserServiceImpl.class);

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final UserEventProducer userEventProducer;

    public UserServiceImpl(
            UserRepository userRepository,
            UserMapper userMapper,
            UserEventProducer userEventProducer
    ) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
        this.userEventProducer = userEventProducer;
    }

    @Override
    public List<UserResponse> findAll() {
        log.debug("Получение списка пользователей");

        return userRepository.findAll(Sort.by("id"))
                .stream()
                .map(userMapper::toResponse)
                .toList();
    }

    @Override
    public UserResponse findById(Long id) {
        log.debug("Поиск пользователя id={}", id);

        return userRepository.findById(id)
                .map(userMapper::toResponse)
                .orElseThrow(() -> new UserNotFoundException(id));
    }

    @Override
    @Transactional
    public UserResponse create(UserRequest request) {
        log.debug("Создание пользователя: email={}", request.email());

        if (userRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyExistsException(request.email());
        }

        UserEntity saved = userRepository.save(userMapper.toEntity(request));

        log.info("Пользователь создан: id={}, email={}", saved.getId(), saved.getEmail());

        publishEventAfterCommit(new UserEvent(saved.getEmail(), UserEventType.CREATED));

        return userMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public UserResponse update(Long id, UserRequest request) {
        log.debug("Обновление пользователя id={}", id);

        UserEntity user = userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));

        if (userRepository.existsByEmailAndIdNot(request.email(), id)) {
            throw new EmailAlreadyExistsException(request.email());
        }

        userMapper.updateEntity(user, request);

        UserEntity saved = userRepository.saveAndFlush(user);

        log.info("Пользователь обновлён: id={}", saved.getId());

        return userMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        log.debug("Удаление пользователя id={}", id);

        UserEntity user = userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));

        String email = user.getEmail();

        userRepository.delete(user);

        log.info("Пользователь удалён: id={}", id);

        publishEventAfterCommit(new UserEvent(email, UserEventType.DELETED));
    }

    /** Откладывает отправку события до успешного commit транзакции БД. */
    private void publishEventAfterCommit(UserEvent event) {
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {
                        log.info("Отправка события в Kafka: {}", event);
                        userEventProducer.sendEvent(event);
                    }
                }
        );
    }
}