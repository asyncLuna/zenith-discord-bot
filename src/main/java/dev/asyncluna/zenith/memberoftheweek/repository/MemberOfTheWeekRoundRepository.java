package dev.asyncluna.zenith.memberoftheweek.repository;

import dev.asyncluna.zenith.memberoftheweek.model.MemberOfTheWeekRound;
import dev.asyncluna.zenith.memberoftheweek.model.MemberOfTheWeekRoundStatus;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface MemberOfTheWeekRoundRepository extends ReactiveMongoRepository<MemberOfTheWeekRound, String> {

    Mono<MemberOfTheWeekRound> findFirstByGuildIdAndStatusOrderByStartsAtDesc(
            String guildId, MemberOfTheWeekRoundStatus status);

    Mono<MemberOfTheWeekRound> findByIdAndGuildId(String id, String guildId);

    Flux<MemberOfTheWeekRound> findByStatus(MemberOfTheWeekRoundStatus status);

    Flux<MemberOfTheWeekRound> findByGuildIdOrderByStartsAtDesc(String guildId);

    Flux<MemberOfTheWeekRound> findByGuildIdAndStatusAndClosedAtNotNullOrderByClosedAtDesc(
            String guildId, MemberOfTheWeekRoundStatus status);

    /**
     * Rounds whose claim succeeded but whose announcement and/or role update never completed. The closedAt
     * existence check excludes legacy closed rounds created before these fields existed.
     */
    @Query("{'status': 'CLOSED', 'closedAt': {'$exists': true, '$ne': null}, "
            + "'$or': [{'resultsAnnounced': false}, {'winnerRoleApplied': false}]}")
    Flux<MemberOfTheWeekRound> findClosedRoundsNeedingRecovery();
}
