package com.bank.identityservice.service;

import com.bank.identityservice.dto.CreateUserRequest;
import com.bank.identityservice.dto.UserResponse;
import com.bank.identityservice.model.User;
import com.bank.identityservice.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class UserService {

    private final UserRepository repository;

    public UserService(
            UserRepository repository
    ) {
        this.repository = repository;
    }

    @Transactional
    public UserResponse createUser(
            CreateUserRequest request
    ) {

        User user = new User();

        user.setName(
                request.getName()
        );

        user.setEmail(
                request.getEmail()
        );

        user.setPasswordHash(
                request.getPassword()
        );

        user.setCreatedAt(
                Instant.now()
        );

        User saved =
                repository.save(user);

        return new UserResponse(
                saved.getId(),
                saved.getName(),
                saved.getEmail()
        );
    }

    public UserResponse getUser(
            Long id
    ) {

        User user =
                repository.findById(id)
                        .orElseThrow();

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail()
        );
    }

    public UserResponse getByEmail(
            String email
    ) {

        User user =
                repository.findByEmail(email)
                        .orElseThrow();

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail()
        );
    }

    public boolean exists(
            Long id
    ) {

        return repository.existsById(id);
    }
}