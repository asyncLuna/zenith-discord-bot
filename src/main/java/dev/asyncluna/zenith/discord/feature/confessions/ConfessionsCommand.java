package dev.asyncluna.zenith.discord.feature.confessions;

import dev.asyncluna.zenith.core.i18n.SupportedLocale;
import dev.asyncluna.zenith.core.model.GuildSettings;
import dev.asyncluna.zenith.discord.command.BotCommand;
import dev.asyncluna.zenith.discord.command.Command;
import dev.asyncluna.zenith.discord.command.CommandContext;
import dev.asyncluna.zenith.discord.command.CommandOption;
import discord4j.common.util.Snowflake;
import discord4j.core.object.command.ApplicationCommandOption;
import discord4j.rest.util.Permission;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
@Command(
        name = "confessions",
        description = "Enable or disable confession submissions.",
        descriptionPl = "Włącz lub wyłącz wysyłanie anonimowych wyznań.",
        defaultMemberPermissions = Permission.MANAGE_CHANNELS,
        ephemeral = true)
@CommandOption(
        name = "enabled",
        description = "Whether members can submit confessions.",
        type = ApplicationCommandOption.Type.BOOLEAN,
        required = true)
public class ConfessionsCommand implements BotCommand {

    private final ReactiveMongoTemplate mongoTemplate;

    @Override
    public Mono<?> handle(CommandContext ctx) {
        String guildId = ctx.getEvent()
                .getInteraction()
                .getGuildId()
                .map(Snowflake::asString)
                .orElse("");
        boolean enabled = ctx.getOptionAsBoolean("enabled").orElse(true);

        Update update = new Update()
                .set("confessionsEnabled", enabled)
                .setOnInsert("_id", guildId)
                .setOnInsert("locale", SupportedLocale.ENGLISH.getLocale().toLanguageTag())
                .setOnInsert("createdAt", System.currentTimeMillis())
                .setOnInsert("memberOfTheWeekPaused", false);

        return mongoTemplate
                .findAndModify(
                        Query.query(Criteria.where("_id").is(guildId)),
                        update,
                        FindAndModifyOptions.options().returnNew(true).upsert(true),
                        GuildSettings.class)
                .then(ctx.editReply(ctx.localize(enabled ? "confessions.enabled" : "confessions.disabled")))
                .onErrorResume(__ -> ctx.editReply(ctx.localize("confessions.update_failed")));
    }
}
