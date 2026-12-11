package ru.university.jewelry.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import ru.university.jewelry.model.Token;
import ru.university.jewelry.model.User;

public interface TokenRepository extends JpaRepository<Token, Long> {

    Optional<Token> findByTokenHash(String tokenHash);

    List<Token> findByUser(User user);

    void deleteByUser(User user);
}
