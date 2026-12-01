package com.interview.app.poll;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** REPOSITORY: the only code that talks to the {@code vote_links} table. */
public interface VoteLinkRepository extends JpaRepository<VoteLink, Long> {

    /** Uses the unique index on {@code token}. */
    Optional<VoteLink> findByToken(String token);
}
