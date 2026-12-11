package dev.asyncluna.zenith.memberoftheweek;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.mongodb.client.result.UpdateResult;
import dev.asyncluna.zenith.core.i18n.I18nManager;
import dev.asyncluna.zenith.core.model.GuildSettings;
import dev.asyncluna.zenith.core.repository.GuildSettingsRepository;
import dev.asyncluna.zenith.memberoftheweek.config.MemberOfTheWeekProperties;
import dev.asyncluna.zenith.memberoftheweek.model.MemberOfTheWeekRound;
import dev.asyncluna.zenith.memberoftheweek.model.MemberOfTheWeekRoundStatus;
import dev.asyncluna.zenith.memberoftheweek.repository.MemberOfTheWeekRoundRepository;
import discord4j.common.util.Snowflake;
import discord4j.core.GatewayDiscordClient;
import discord4j.core.object.entity.Message;
import discord4j.core.object.entity.channel.MessageChannel;
import discord4j.core.spec.MessageCreateSpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

class MemberOfTheWeekRoundServiceTest {
    @Test
    void doesNotAnnounceAgainWhenRoleUpdateFailsAfterAnnouncement() {
        var gateway = mock(GatewayDiscordClient.class);
        var repository = mock(MemberOfTheWeekRoundRepository.class);
        var settings = mock(GuildSettingsRepository.class);
        var factory = mock(MemberOfTheWeekMessageFactory.class);
        var mongo = mock(ReactiveMongoTemplate.class);
        var channel = mock(MessageChannel.class);
        var message = mock(Message.class);
        var round = MemberOfTheWeekRound.builder()
                .id("round")
                .guildId("1")
                .channelId("2")
                .endsAt(Instant.EPOCH)
                .status(MemberOfTheWeekRoundStatus.OPEN)
                .build();
        var closed = MemberOfTheWeekRound.builder()
                .id("round")
                .status(MemberOfTheWeekRoundStatus.CLOSED)
                .build();
        var properties = new MemberOfTheWeekProperties("UTC", "", Duration.ofDays(7));
        var service = new MemberOfTheWeekRoundService(
                gateway,
                properties,
                repository,
                settings,
                mock(I18nManager.class),
                factory,
                mongo,
                Clock.systemUTC(),
                new MemberOfTheWeekVoteCounter(mongo),
                new MemberOfTheWeekRoleUpdater(gateway));

        when(repository.findFirstByGuildIdAndStatusOrderByStartsAtDesc("1", MemberOfTheWeekRoundStatus.OPEN))
                .thenReturn(Mono.just(round));
        when(repository.findByGuildIdAndStatusAndClosedAtNotNullOrderByClosedAtDesc(
                        anyString(), eq(MemberOfTheWeekRoundStatus.CLOSED)))
                .thenReturn(Flux.empty());
        when(mongo.updateFirst(any(Query.class), any(Update.class), eq(MemberOfTheWeekRound.class)))
                .thenReturn(Mono.just(mock(UpdateResult.class)));
        when(mongo.aggregate(any(Aggregation.class), eq("member_of_the_week_votes"), eq(Document.class)))
                .thenReturn(Flux.empty());
        when(mongo.count(any(Query.class), eq("member_of_the_week_votes"))).thenReturn(Mono.just(0L));
        AtomicBoolean claimed = new AtomicBoolean();
        when(mongo.findAndModify(
                        any(Query.class),
                        any(Update.class),
                        any(FindAndModifyOptions.class),
                        eq(MemberOfTheWeekRound.class)))
                .thenAnswer(invocation ->
                        Mono.defer(() -> claimed.compareAndSet(false, true) ? Mono.just(closed) : Mono.empty()));
        var guildSettings = GuildSettings.builder()
                .id("1")
                .memberOfTheWeekChannelId("different-channel")
                .memberOfTheWeekRoleId("3")
                .build();
        when(settings.findById("1")).thenReturn(Mono.just(guildSettings));
        when(gateway.getChannelById(Snowflake.of("2"))).thenReturn(Mono.just(channel));
        when(factory.createResultsMessage(any(), any(), anyLong(), any()))
                .thenReturn(MessageCreateSpec.builder().build());
        when(channel.createMessage(any(MessageCreateSpec.class))).thenReturn(Mono.just(message));
        when(message.getId()).thenReturn(Snowflake.of("4"));
        when(gateway.getGuildById(Snowflake.of("1"))).thenReturn(Mono.error(new IllegalStateException("role failure")));

        assertThatThrownBy(() -> service.closeExpiredRound("1").block()).hasMessageContaining("role failure");
        assertThat(service.closeExpiredRound("1").block()).isNull();
        verify(channel, times(1)).createMessage(any(MessageCreateSpec.class));
        verify(gateway, times(1)).getChannelById(Snowflake.of("2"));
        var query = ArgumentCaptor.forClass(Query.class);
        var update = ArgumentCaptor.forClass(Update.class);
        verify(mongo, times(2))
                .findAndModify(
                        query.capture(),
                        update.capture(),
                        any(FindAndModifyOptions.class),
                        eq(MemberOfTheWeekRound.class));
        assertThat(query.getValue().getQueryObject())
                .containsEntry("id", "round")
                .containsEntry("status", MemberOfTheWeekRoundStatus.OPEN);
        assertThat(update.getValue().getUpdateObject().get("$set", Document.class))
                .containsEntry("status", MemberOfTheWeekRoundStatus.CLOSED);
    }

    @Test
    void rotatesEachGuildIntoItsConfiguredChannel() {
        var gateway = mock(GatewayDiscordClient.class);
        var repository = mock(MemberOfTheWeekRoundRepository.class);
        var settingsRepository = mock(GuildSettingsRepository.class);
        var factory = mock(MemberOfTheWeekMessageFactory.class);
        var mongo = mock(ReactiveMongoTemplate.class);
        var firstChannel = mock(MessageChannel.class);
        var secondChannel = mock(MessageChannel.class);
        var firstMessage = mock(Message.class);
        var secondMessage = mock(Message.class);
        var firstSettings = GuildSettings.builder()
                .id("guild-1")
                .memberOfTheWeekChannelId("20001")
                .memberOfTheWeekVotingNotificationRoleId("40001")
                .build();
        var secondSettings = GuildSettings.builder()
                .id("guild-2")
                .memberOfTheWeekChannelId("20002")
                .memberOfTheWeekVotingNotificationRoleId("40002")
                .build();
        var savedRounds = new ArrayList<MemberOfTheWeekRound>();
        var service = new MemberOfTheWeekRoundService(
                gateway,
                new MemberOfTheWeekProperties("UTC", "", Duration.ofDays(7)),
                repository,
                settingsRepository,
                mock(I18nManager.class),
                factory,
                mongo,
                Clock.systemUTC(),
                new MemberOfTheWeekVoteCounter(mongo),
                new MemberOfTheWeekRoleUpdater(gateway));

        when(settingsRepository.findAll()).thenReturn(Flux.just(firstSettings, secondSettings));
        when(settingsRepository.findById("guild-1")).thenReturn(Mono.just(firstSettings));
        when(settingsRepository.findById("guild-2")).thenReturn(Mono.just(secondSettings));
        when(repository.findFirstByGuildIdAndStatusOrderByStartsAtDesc(any(), eq(MemberOfTheWeekRoundStatus.OPEN)))
                .thenReturn(Mono.empty());
        when(repository.findByStatus(MemberOfTheWeekRoundStatus.OPEN)).thenReturn(Flux.empty());
        when(repository.save(any(MemberOfTheWeekRound.class))).thenAnswer(invocation -> {
            MemberOfTheWeekRound round = invocation.getArgument(0);
            savedRounds.add(round);
            return Mono.just(round);
        });
        when(gateway.getChannelById(Snowflake.of("20001"))).thenReturn(Mono.just(firstChannel));
        when(gateway.getChannelById(Snowflake.of("20002"))).thenReturn(Mono.just(secondChannel));
        when(factory.createVotingMessage(any(), any(), any()))
                .thenReturn(MessageCreateSpec.builder().build());
        when(firstChannel.createMessage(any(MessageCreateSpec.class))).thenReturn(Mono.just(firstMessage));
        when(secondChannel.createMessage(any(MessageCreateSpec.class))).thenReturn(Mono.just(secondMessage));
        when(firstMessage.getId()).thenReturn(Snowflake.of("30001"));
        when(secondMessage.getId()).thenReturn(Snowflake.of("30002"));

        service.rotateRounds().block();

        assertThat(savedRounds)
                .extracting(MemberOfTheWeekRound::getGuildId, MemberOfTheWeekRound::getChannelId)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("guild-1", "20001"),
                        org.assertj.core.groups.Tuple.tuple("guild-2", "20002"));
        verify(firstChannel).createMessage(any(MessageCreateSpec.class));
        verify(secondChannel).createMessage(any(MessageCreateSpec.class));
        verify(factory).createVotingMessage(any(), any(), eq("40001"));
        verify(factory).createVotingMessage(any(), any(), eq("40002"));
    }

    @Test
    void doesNotOpenRoundWithoutConfiguredChannel() {
        var gateway = mock(GatewayDiscordClient.class);
        var repository = mock(MemberOfTheWeekRoundRepository.class);
        var settingsRepository = mock(GuildSettingsRepository.class);
        var settings = GuildSettings.builder().id("guild-1").build();
        var mongo = mock(ReactiveMongoTemplate.class);
        var service = new MemberOfTheWeekRoundService(
                gateway,
                new MemberOfTheWeekProperties("UTC", "", Duration.ofDays(7)),
                repository,
                settingsRepository,
                mock(I18nManager.class),
                mock(MemberOfTheWeekMessageFactory.class),
                mongo,
                Clock.systemUTC(),
                new MemberOfTheWeekVoteCounter(mongo),
                new MemberOfTheWeekRoleUpdater(gateway));
        when(settingsRepository.findById("guild-1")).thenReturn(Mono.just(settings));

        assertThat(service.openRound("guild-1").block()).isNull();

        verifyNoInteractions(repository, gateway);
    }
}
