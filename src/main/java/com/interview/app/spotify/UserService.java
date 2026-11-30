package com.interview.app.spotify;

import com.interview.app.spotify.UserDtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/** SERVICE: business rules and transaction boundaries for users. */
@Service
public class UserService {

    private final UserRepository users;

    public UserService(UserRepository users) {
        this.users = users;
    }

    /**
     * Creates a user. Email is lower-cased so "A@x.com" and "a@x.com" collide on the unique constraint;
     * {@code saveAndFlush} surfaces the violation here so it maps to 409.
     */
    @Transactional
    public UserResponse create(CreateUserRequest req) {
        User saved = users.saveAndFlush(new User(req.name().trim(), req.email().trim().toLowerCase(Locale.ROOT)));
        return UserResponse.from(saved);
    }
}
