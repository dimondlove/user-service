package ru.rudnev.userservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.rudnev.userservice.entity.UserEntity;

import java.util.Optional;

public interface UserRepository extends JpaRepository<UserEntity, Long> {
    Optional<UserEntity> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Long id);
}
