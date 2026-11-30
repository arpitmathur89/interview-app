package com.interview.app.poll;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/** REPOSITORY: the only code that talks to the {@code vote_links} table. */
public interface VoteLinkRepository extends JpaRepository<VoteLink, Long> {

    Optional<VoteLink> findByToken(UUID token);
}
