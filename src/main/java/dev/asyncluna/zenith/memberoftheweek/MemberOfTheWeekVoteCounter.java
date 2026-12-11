package dev.asyncluna.zenith.memberoftheweek;

import static org.springframework.data.mongodb.core.aggregation.Aggregation.group;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.match;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.newAggregation;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.sort;

import dev.asyncluna.zenith.memberoftheweek.model.MemberOfTheWeekVoteCount;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Vote tallies for Member of the Week, extracted from {@link MemberOfTheWeekRoundService}. */
@Component
@RequiredArgsConstructor
public class MemberOfTheWeekVoteCounter {

    private static final String VOTES_COLLECTION = "member_of_the_week_votes";

    private final ReactiveMongoTemplate mongoTemplate;

    public Mono<List<MemberOfTheWeekVoteCount>> getVoteCounts(String guildId, String roundId) {
        Aggregation aggregation = newAggregation(
                match(Criteria.where("guildId").is(guildId).and("roundId").is(roundId)),
                group("candidateId").count().as("votes"),
                sort(Sort.Direction.DESC, "votes"));

        return aggregateVoteCounts(aggregation).collectList();
    }

    public Mono<List<MemberOfTheWeekVoteCount>> getAllVoteCounts(String guildId) {
        Aggregation aggregation = newAggregation(
                match(Criteria.where("guildId").is(guildId)),
                group("candidateId").count().as("votes"),
                sort(Sort.Direction.DESC, "votes"));

        return aggregateVoteCounts(aggregation).collectList();
    }

    public Mono<Long> getVoteCount(String guildId, String roundId, String candidateId) {
        return mongoTemplate.count(
                Query.query(Criteria.where("guildId")
                        .is(guildId)
                        .and("roundId")
                        .is(roundId)
                        .and("candidateId")
                        .is(candidateId)),
                VOTES_COLLECTION);
    }

    public Mono<Long> getAllVoteCount(String guildId, String candidateId) {
        return mongoTemplate.count(
                Query.query(
                        Criteria.where("guildId").is(guildId).and("candidateId").is(candidateId)),
                VOTES_COLLECTION);
    }

    public Mono<Long> countVotes(String guildId, String roundId) {
        return mongoTemplate.count(
                Query.query(Criteria.where("guildId").is(guildId).and("roundId").is(roundId)), VOTES_COLLECTION);
    }

    public Mono<List<MemberOfTheWeekVoteCount>> findWinners(String guildId, String roundId) {
        Aggregation aggregation = newAggregation(
                match(Criteria.where("guildId").is(guildId).and("roundId").is(roundId)),
                group("candidateId").count().as("votes"),
                sort(Sort.Direction.DESC, "votes"));

        return mongoTemplate
                .aggregate(aggregation, VOTES_COLLECTION, Document.class)
                .map(document -> {
                    String candidateId = document.getString("_id");
                    Number votes = document.get("votes", Number.class);
                    return new MemberOfTheWeekVoteCount(candidateId, votes.longValue());
                })
                .collectList()
                .map(this::onlyHighestVoteCounts);
    }

    private Flux<MemberOfTheWeekVoteCount> aggregateVoteCounts(Aggregation aggregation) {
        return mongoTemplate
                .aggregate(aggregation, VOTES_COLLECTION, Document.class)
                .map(document -> {
                    Number votes = document.get("votes", Number.class);
                    return new MemberOfTheWeekVoteCount(document.getString("_id"), votes.longValue());
                });
    }

    private List<MemberOfTheWeekVoteCount> onlyHighestVoteCounts(List<MemberOfTheWeekVoteCount> results) {
        if (results.isEmpty()) {
            return List.of();
        }

        long highestVoteCount = results.getFirst().votes();

        return results.stream()
                .filter(result -> result.votes() == highestVoteCount)
                .toList();
    }
}
