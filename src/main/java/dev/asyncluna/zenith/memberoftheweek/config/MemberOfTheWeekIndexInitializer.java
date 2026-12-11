package dev.asyncluna.zenith.memberoftheweek.config;

import dev.asyncluna.zenith.memberoftheweek.model.MemberOfTheWeekRoundStatus;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Ensures the Member of the Week indexes explicitly, so production does not rely on auto-index creation. */
@Component
@RequiredArgsConstructor
@Slf4j
public class MemberOfTheWeekIndexInitializer {

    private final ReactiveMongoTemplate mongoTemplate;

    private record IndexSpec(String collection, Index index) {}

    @EventListener(ApplicationReadyEvent.class)
    public void ensureIndexes() {
        Flux.fromIterable(indexSpecs())
                .concatMap(spec -> mongoTemplate
                        .indexOps(spec.collection())
                        .createIndex(spec.index())
                        .onErrorResume(error -> {
                            // e.g. pre-existing duplicate open rounds prevent the partial unique index;
                            // log loudly but keep the bot running on the previous behaviour.
                            log.error(
                                    "Failed to create index {} on {}: {}",
                                    spec.index().getIndexOptions().toJson(),
                                    spec.collection(),
                                    error.toString());
                            return Mono.empty();
                        }))
                .subscribe();
    }

    private List<IndexSpec> indexSpecs() {
        return List.of(
                new IndexSpec(
                        "member_of_the_week_votes",
                        new Index()
                                .on("roundId", Sort.Direction.ASC)
                                .on("voterId", Sort.Direction.ASC)
                                .unique()
                                .named("one_vote_per_member_per_round")),
                new IndexSpec(
                        "member_of_the_week_votes",
                        new Index()
                                .on("guildId", Sort.Direction.ASC)
                                .on("roundId", Sort.Direction.ASC)
                                .on("candidateId", Sort.Direction.ASC)
                                .named("guild_round_candidate_lookup")),
                new IndexSpec(
                        "member_of_the_week_rounds",
                        new Index()
                                .on("guildId", Sort.Direction.ASC)
                                .on("status", Sort.Direction.ASC)
                                .named("one_open_round_per_guild_lookup")),
                new IndexSpec(
                        "member_of_the_week_rounds",
                        new Index()
                                .on("guildId", Sort.Direction.ASC)
                                .on("status", Sort.Direction.ASC)
                                .on("startsAt", Sort.Direction.DESC)
                                .named("guild_status_starts_at_lookup")),
                new IndexSpec(
                        "member_of_the_week_rounds",
                        new Index()
                                .on("status", Sort.Direction.ASC)
                                .on("endsAt", Sort.Direction.ASC)
                                .named("status_ends_at_lookup")),
                new IndexSpec(
                        "member_of_the_week_rounds",
                        new Index()
                                .on("guildId", Sort.Direction.ASC)
                                .on("status", Sort.Direction.ASC)
                                .unique()
                                .named("one_open_round_per_guild_unique")
                                .partial(PartialIndexFilter.of(
                                        Criteria.where("status").is(MemberOfTheWeekRoundStatus.OPEN.name())))));
    }
}
