package com.interview.app.spotify;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** DTOs for {@code /api/users}. Requests carry no id or timestamps (mass-assignment guard). */
public final class UserDtos {

    private UserDtos() { }

    /** Body of {@code POST /api/users}, e.g. {@code {"name":"Jane Doe","email":"jane@example.com"}}. */
    public record CreateUserRequest(
            @NotBlank @Size(max = 200) String name,
            @NotBlank @Email @Size(max = 254) String email) { }

    public record UserResponse(Long id, String name, String email, Instant createdAt) {

        public static UserResponse from(User u) {
            return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getCreatedAt());
        }
    }
}
