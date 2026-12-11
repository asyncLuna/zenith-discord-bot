package dev.asyncluna.zenith.discord.feature.purge;

import dev.asyncluna.zenith.discord.command.BotCommand;
import dev.asyncluna.zenith.discord.command.Command;
import dev.asyncluna.zenith.discord.command.CommandContext;
import dev.asyncluna.zenith.discord.command.CommandException;
import dev.asyncluna.zenith.discord.command.CommandOption;
import dev.asyncluna.zenith.discord.util.DiscordUtils;
import dev.asyncluna.zenith.discord.util.NumberUtils;
import discord4j.common.util.Snowflake;
import discord4j.core.object.command.ApplicationCommandOption;
import discord4j.core.object.entity.Guild;
import discord4j.core.object.entity.Message;
import discord4j.core.object.entity.User;
import discord4j.core.object.entity.channel.GuildMessageChannel;
import discord4j.rest.util.Permission;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
@Slf4j
@Command(
        name = "purge_messages",
        description = "Delete messages from a member.",
        descriptionPl = "Usuń wiadomości od członka serwera.",
        defaultMemberPermissions = Permission.MANAGE_MESSAGES) // MANAGE_MESSAGES
@CommandOption(
        name = "author",
        description = "The user whose messages will be deleted.",
        type = ApplicationCommandOption.Type.USER,
        required = true)
@CommandOption(
        name = "limit",
        description = "The number of messages to delete (1-1000). Defaults to 1.",
        type = ApplicationCommandOption.Type.INTEGER)
public class PurgeMessagesCommand implements BotCommand {
    private static final long MIN_MESSAGES = 1;
    private static final long MAX_MESSAGES = 1000;
    private static final int BULK_DELETE_CHUNK_SIZE = 100;
    private static final Duration MAX_BULK_DELETE_AGE = Duration.ofDays(14);

    @Override
    public Mono<?> handle(CommandContext ctx) {
        Mono<Snowflake> authorIdMono = ctx.getOptionAsUser("author")
                .map(userMono -> userMono.map(User::getId))
                .orElseGet(() -> Mono.error(new CommandException(ctx.localize("error.missing_option", "author"))));

        return ctx.editReply(":hourglass: " + ctx.localize("prune.loading"))
                .then(Mono.zip(authorIdMono, getLimit(ctx)))
                .flatMap(tuple -> {
                    Snowflake authorId = tuple.getT1();
                    AtomicLong remaining = new AtomicLong(tuple.getT2());
                    Instant bulkDeleteCutoff = Instant.now().minus(MAX_BULK_DELETE_AGE);

                    return ctx.getEvent()
                            .getInteraction()
                            .getGuild()
                            .flatMapMany(Guild::getChannels)
                            .ofType(GuildMessageChannel.class)
                            .takeWhile(channel -> remaining.get() > 0)
                            .concatMap(channel -> purgeChannel(channel, authorId, remaining, bulkDeleteCutoff)
                                    .onErrorResume(exception -> {
                                        log.warn(
                                                "Skipping channel {} during purge: {}",
                                                channel.getId().asString(),
                                                exception.toString());
                                        return Mono.just(0L);
                                    }))
                            .reduce(0L, Long::sum);
                })
                .flatMap(totalMessagesDeleted -> ctx.editReply(":white_check_mark: "
                        + ctx.localize("prune.messages.deleted").formatted(totalMessagesDeleted)));
    }

    private Mono<Long> purgeChannel(
            GuildMessageChannel channel, Snowflake authorId, AtomicLong remaining, Instant bulkDeleteCutoff) {
        long allowed = remaining.get();
        if (allowed <= 0) return Mono.just(0L);

        return DiscordUtils.requirePermissions(channel, Permission.MANAGE_MESSAGES, Permission.READ_MESSAGE_HISTORY)
                .then(channel.getMessagesBefore(Snowflake.of(Long.MAX_VALUE))
                        // Bulk deletion rejects messages older than 14 days, so they are not even collected.
                        .filter(message -> !message.getTimestamp().isBefore(bulkDeleteCutoff))
                        .filter(message -> message.getAuthor()
                                .map(User::getId)
                                .map(authorId::equals)
                                .orElse(false))
                        .take(allowed)
                        .collectList())
                .flatMap(messages -> {
                    if (messages.isEmpty()) return Mono.just(0L);
                    long decrement = Math.min((long) messages.size(), remaining.get());
                    remaining.addAndGet(-decrement);
                    return deleteMessages(channel, messages);
                });
    }

    private Mono<Long> deleteMessages(GuildMessageChannel channel, List<Message> messages) {
        if (messages.size() == 1) {
            // Discord bulk deletion requires 2-100 messages; delete a lone message directly.
            return messages.getFirst().delete().thenReturn(1L).onErrorResume(exception -> {
                log.warn("Failed to delete message during purge: {}", exception.toString());
                return Mono.just(0L);
            });
        }
        return Flux.fromIterable(messages)
                .buffer(BULK_DELETE_CHUNK_SIZE)
                .concatMap(chunk -> {
                    List<Snowflake> ids = chunk.stream().map(Message::getId).toList();
                    return channel.bulkDelete(Flux.fromIterable(ids))
                            .then(Mono.just((long) ids.size()))
                            .onErrorResume(exception -> {
                                log.warn(
                                        "Bulk delete of {} messages failed in channel {}: {}",
                                        ids.size(),
                                        channel.getId().asString(),
                                        exception.toString());
                                return Mono.just(0L);
                            });
                })
                .reduce(0L, Long::sum);
    }

    private Mono<Long> getLimit(CommandContext ctx) {
        Optional<Long> limitOpt = ctx.getOptionAsLong("limit");
        long limit = limitOpt.orElse(MIN_MESSAGES);

        if (!NumberUtils.isBetween(limit, MIN_MESSAGES, MAX_MESSAGES))
            return Mono.error(new CommandException(
                    ctx.localize("prune.limit_out_of_range").formatted(MIN_MESSAGES, MAX_MESSAGES)));

        return Mono.just(Math.min(MAX_MESSAGES, limit));
    }
}
