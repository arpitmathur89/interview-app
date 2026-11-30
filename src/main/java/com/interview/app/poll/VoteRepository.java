package com.interview.app.poll;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/** REPOSITORY: the only code that talks to the {@code votes} table. */
public interface VoteRepository extends JpaRepository<Vote, Long> {

    /** True once a vote has been cast with this token (the vote row is the record of voting). */
    boolean existsByToken(UUID token);

    /** One row of {@link #countByOption}: an option and how many votes it has. */
    interface OptionVoteCount {
        Long getOptionId();
        String getText();
        long getVotes();
    }

    /**
     * Vote count for every option of a poll, in option creation order. LEFT JOIN so options with no votes are
     * included with 0. Counting is done by the database in one query.
     */
    @Query("""
            select o.id as optionId, o.text as text, count(v.id) as votes
            from Option o left join Vote v on v.option = o
            where o.poll.id = :pollId
            group by o.id, o.text
            order by o.id""")
    List<OptionVoteCount> countByOption(@Param("pollId") Long pollId);
}
