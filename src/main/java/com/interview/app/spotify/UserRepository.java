package com.interview.app.spotify;

import org.springframework.data.jpa.repository.JpaRepository;

/** REPOSITORY: the only code that talks to the {@code users} table. */
public interface UserRepository extends JpaRepository<User, Long> {
}
