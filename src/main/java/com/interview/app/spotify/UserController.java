package com.interview.app.spotify;

import com.interview.app.spotify.UserDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * CONTROLLER: HTTP in/out only; delegates to {@link UserService}.
 * <pre>
 *   POST /api/users   create   201 | 400 | 409 | 422
 * </pre>
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateUserRequest body) {
        return service.create(body);
    }
}
