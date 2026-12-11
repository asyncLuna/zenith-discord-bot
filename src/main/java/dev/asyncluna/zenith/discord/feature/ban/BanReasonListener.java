package dev.asyncluna.zenith.discord.feature.ban;

import dev.asyncluna.zenith.core.i18n.I18nManager;
import dev.asyncluna.zenith.core.i18n.SupportedLocale;
import dev.asyncluna.zenith.discord.listener.EventListener;
import dev.asyncluna.zenith.discord.settings.GuildSettingsProvider;
import discord4j.common.util.Snowflake;
import discord4j.core.event.domain.guild.BanEvent;
import discord4j.core.object.audit.ActionType;
import discord4j.core.object.audit.AuditLogEntry;
import discord4j.core.object.entity.Guild;
import discord4j.core.object.entity.channel.TextChannel;
import discord4j.core.spec.AuditLogQuerySpec;
import discord4j.core.spec.MessageCreateSpec;
import java.time.Duration;
import java.util.NoSuchElementException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

@Component
@Slf4j
@RequiredArgsConstructor
public class BanReasonListener implements EventListener<BanEvent> {
    private static final String DEFAULT_BAN_REASON = "No reason provided";

    private final GuildSettingsProvider guildSettingsProvider;
    private final I18nManager i18nManager;

    @Override
    public Mono<Void> execute(BanEvent event) {
        log.debug(
                "BanEvent received | guild={} | user={} ({})",
                event.getGuildId().asString(),
                event.getUser().getTag(),
                event.getUser().getId().asString());

        return event.getGuild()
                .flatMap(guild ->
                        findBanAuditEntry(guild, event).flatMap(entry -> handleAuditEntry(guild, event, entry)))
                .onErrorResume(this::handleException);
    }

    /**
     * Audit entries can lag the gateway event, so an empty lookup is retried a few times instead of relying on a
     * fixed delay. All audit-log pages are inspected until the entry for this ban is found.
     */
    private Mono<AuditLogEntry> findBanAuditEntry(Guild guild, BanEvent event) {
        String bannedId = event.getUser().getId().asString();
        Mono<AuditLogEntry> fetch = guild.getAuditLog(AuditLogQuerySpec.builder()
                        .actionType(ActionType.MEMBER_BAN_ADD)
                        .build())
                .concatMap(part -> Flux.fromIterable(part.getEntries()))
                .filter(entry ->
                        entry.getTargetId().map(Snowflake::asString).orElse("").equals(bannedId))
                .next();

        return fetch.switchIfEmpty(Mono.error(new NoSuchElementException("No audit log entry for ban of " + bannedId)))
                .retryWhen(Retry.backoff(3, Duration.ofSeconds(1)))
                .onErrorResume(NoSuchElementException.class, error -> {
                    log.warn(
                            "No matching ban audit log entry found | guild={} | bannedUser={}",
                            event.getGuildId().asString(),
                            bannedId);
                    return Mono.empty();
                });
    }

    private Mono<Void> handleAuditEntry(Guild guild, BanEvent event, AuditLogEntry entry) {
        String bannedId = event.getUser().getId().asString();

        if (!isMissingReason(entry.getReason().orElse(null))) {
            log.debug("Ban reason present, no reminder needed | bannedUser={}", bannedId);
            return Mono.empty();
        }

        if (entry.getResponsibleUserId().isEmpty()) {
            log.debug("No responsible user id in ban audit entry | guild={} | bannedUser={}", guild.getId(), bannedId);
            return Mono.empty();
        }
        Snowflake responsible = entry.getResponsibleUserId().get();

        return guildSettingsProvider.get(guild.getId().asString()).flatMap(settings -> {
            String channelId = settings.getModerationLogChannelId();
            if (channelId == null || channelId.isBlank()) {
                log.warn(
                        "Moderation log channel is not configured | guildId={}",
                        guild.getId().asString());
                return Mono.empty();
            }
            return guild.getChannelById(Snowflake.of(channelId))
                    .ofType(TextChannel.class)
                    .flatMap(channel -> {
                        var locale = SupportedLocale.forLanguageTag(settings.getLocale())
                                .getLocale();
                        return channel.createMessage(MessageCreateSpec.builder()
                                        .content(i18nManager.localize(
                                                "ban.missing_reason",
                                                locale,
                                                "<@" + responsible.asString() + ">",
                                                event.getUser().getTag()))
                                        .build())
                                .then();
                    });
        });
    }

    private boolean isMissingReason(String reason) {
        return reason == null || reason.isBlank() || reason.equalsIgnoreCase(DEFAULT_BAN_REASON);
    }
}
