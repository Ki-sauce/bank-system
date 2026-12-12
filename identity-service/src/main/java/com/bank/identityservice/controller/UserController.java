package com.bank.identityservice.controller;

import com.bank.identityservice.dto.CreateUserRequest;
import com.bank.identityservice.dto.UserResponse;
import com.bank.identityservice.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService service;

    public UserController(
            UserService service
    ) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<UserResponse>
    createUser(
            @Valid
            @RequestBody
            CreateUserRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(service.createUser(request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse>
    getUser(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                service.getUser(id)
        );
    }

    @GetMapping("/email/{email}")
    public ResponseEntity<UserResponse>
    getByEmail(
            @PathVariable String email
    ) {
        return ResponseEntity.ok(
                service.getByEmail(email)
        );
    }

    @GetMapping("/{id}/exists")
    public ResponseEntity<Boolean>
    exists(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                service.exists(id)
        );
    }
}