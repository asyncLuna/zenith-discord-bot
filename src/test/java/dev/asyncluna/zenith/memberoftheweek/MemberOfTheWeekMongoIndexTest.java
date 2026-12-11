package dev.asyncluna.zenith.memberoftheweek;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.asyncluna.zenith.memberoftheweek.model.MemberOfTheWeekRound;
import dev.asyncluna.zenith.memberoftheweek.model.MemberOfTheWeekRoundStatus;
import dev.asyncluna.zenith.memberoftheweek.model.MemberOfTheWeekVote;
import dev.asyncluna.zenith.memberoftheweek.repository.MemberOfTheWeekRoundRepository;
import dev.asyncluna.zenith.memberoftheweek.repository.MemberOfTheWeekVoteRepository;
import discord4j.core.GatewayDiscordClient;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(properties = {"spring.quartz.auto-startup=false", "spring.data.mongodb.auto-index-creation=false"})
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@Import(MemberOfTheWeekMongoIndexTest.TestDependencies.class)
class MemberOfTheWeekMongoIndexTest {

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer(DockerImageName.parse("mongo:7.0.41"));

    @DynamicPropertySource
    static void mongoProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.mongodb.uri", () -> {
            String connectionString = MONGO.getConnectionString();
            String separator = connectionString.endsWith("/") ? "" : "/";
            return connectionString + separator + "zenith-test";
        });
    }

    @Autowired
    private MemberOfTheWeekRoundRepository roundRepository;

    @Autowired
    private MemberOfTheWeekVoteRepository voteRepository;

    @Autowired
    private ReactiveMongoTemplate mongoTemplate;

    @Test
    void indexesEnforceOneOpenRoundAndOneVotePerMember() throws Exception {
        awaitIndex("member_of_the_week_rounds", "one_open_round_per_guild_unique");
        awaitIndex("member_of_the_week_votes", "one_vote_per_member_per_round");

        var firstRound = roundRepository
                .save(MemberOfTheWeekRound.builder()
                        .guildId("guild-1")
                        .channelId("10")
                        .startsAt(Instant.now())
                        .status(MemberOfTheWeekRoundStatus.OPEN)
                        .build())
                .block();
        assertThat(firstRound).isNotNull();

        assertThatThrownBy(() -> roundRepository
                        .save(MemberOfTheWeekRound.builder()
                                .guildId("guild-1")
                                .channelId("10")
                                .startsAt(Instant.now())
                                .status(MemberOfTheWeekRoundStatus.OPEN)
                                .build())
                        .block())
                .isInstanceOf(DuplicateKeyException.class);

        // A fresh instance per save: re-saving the same instance would take the update path instead of inserting.
        java.util.function.Supplier<MemberOfTheWeekVote> vote = () -> MemberOfTheWeekVote.builder()
                .roundId(firstRound.getId())
                .guildId("guild-1")
                .voterId("voter-1")
                .candidateId("candidate-1")
                .createdAt(Instant.now())
                .build();
        voteRepository.save(vote.get()).block();
        assertThatThrownBy(() -> voteRepository.save(vote.get()).block()).isInstanceOf(DuplicateKeyException.class);

        var legacyClosed = roundRepository
                .save(MemberOfTheWeekRound.builder()
                        .guildId("guild-1")
                        .channelId("10")
                        .status(MemberOfTheWeekRoundStatus.CLOSED)
                        .build())
                .block();
        var incompleteClosed = roundRepository
                .save(MemberOfTheWeekRound.builder()
                        .guildId("guild-1")
                        .channelId("10")
                        .status(MemberOfTheWeekRoundStatus.CLOSED)
                        .closedAt(Instant.now())
                        .resultsAnnounced(false)
                        .build())
                .block();

        assertThat(roundRepository
                        .findClosedRoundsNeedingRecovery()
                        .collectList()
                        .block())
                .extracting(MemberOfTheWeekRound::getId)
                .containsExactly(incompleteClosed.getId())
                .doesNotContain(legacyClosed.getId());
    }

    private void awaitIndex(String collection, String indexName) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 15_000;
        while (System.currentTimeMillis() < deadline) {
            var indexes = mongoTemplate
                    .indexOps(collection)
                    .getIndexInfo()
                    .map(info -> info.getName())
                    .collectList()
                    .block(java.time.Duration.ofSeconds(5));
            if (indexes != null && indexes.contains(indexName)) {
                return;
            }
            Thread.sleep(250);
        }
        throw new AssertionError("Index " + indexName + " was not created on " + collection);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TestDependencies {
        @Bean
        GatewayDiscordClient gatewayDiscordClient() {
            return Mockito.mock(GatewayDiscordClient.class);
        }
    }
}
