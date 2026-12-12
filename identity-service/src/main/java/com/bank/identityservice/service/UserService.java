package com.bank.identityservice.service;

import com.bank.identityservice.dto.CreateUserRequest;
import com.bank.identityservice.dto.UserResponse;
import com.bank.identityservice.exception.DuplicateEmailException;
import com.bank.identityservice.exception.UserNotFoundException;
import com.bank.identityservice.model.User;
import com.bank.identityservice.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class UserService {

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository repository,
            PasswordEncoder passwordEncoder
    ) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserResponse createUser(
            CreateUserRequest request
    ) {
        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setCreatedAt(Instant.now());

        try {
            User saved = repository.saveAndFlush(user);
            return new UserResponse(
                    saved.getId(),
                    saved.getName(),
                    saved.getEmail()
            );
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateEmailException(request.getEmail());
        }
    }

    @Transactional(readOnly = true)
    public UserResponse getUser(
            Long id
    ) {
        User user = repository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail()
        );
    }

    @Transactional(readOnly = true)
    public UserResponse getByEmail(
            String email
    ) {
        User user = repository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException(email));

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail()
        );
    }

    @Transactional(readOnly = true)
    public boolean exists(
            Long id
    ) {
        return repository.existsById(id);
    }
}