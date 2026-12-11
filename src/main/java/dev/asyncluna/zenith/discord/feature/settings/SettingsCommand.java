package dev.asyncluna.zenith.discord.feature.settings;

import dev.asyncluna.zenith.core.i18n.SupportedLocale;
import dev.asyncluna.zenith.core.model.GuildSettings;
import dev.asyncluna.zenith.core.repository.GuildSettingsRepository;
import dev.asyncluna.zenith.discord.command.BotCommand;
import dev.asyncluna.zenith.discord.command.Command;
import dev.asyncluna.zenith.discord.command.CommandContext;
import dev.asyncluna.zenith.discord.command.CommandException;
import dev.asyncluna.zenith.discord.command.CommandOption;
import dev.asyncluna.zenith.discord.command.SubCommand;
import discord4j.common.util.Snowflake;
import discord4j.core.object.command.ApplicationCommandOption;
import discord4j.core.spec.EmbedCreateSpec;
import discord4j.rest.util.Color;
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
        name = "settings",
        description = "Configure Zenith for this server.",
        descriptionPl = "Skonfiguruj Zenith dla tego serwera.",
        defaultMemberPermissions = Permission.ADMINISTRATOR,
        ephemeral = true)
@CommandOption(
        name = "view",
        description = "View the current Zenith settings.",
        type = ApplicationCommandOption.Type.SUB_COMMAND)
@CommandOption(
        name = "confessions",
        description = "Configure confession submissions and channels.",
        type = ApplicationCommandOption.Type.SUB_COMMAND,
        subCommands = {
            @SubCommand(
                    name = "enabled",
                    description = "Whether members can submit confessions.",
                    type = ApplicationCommandOption.Type.BOOLEAN),
            @SubCommand(
                    name = "channel",
                    description = "Channel where confessions are published.",
                    type = ApplicationCommandOption.Type.CHANNEL),
            @SubCommand(
                    name = "log_channel",
                    description = "Channel where confession authors are logged.",
                    type = ApplicationCommandOption.Type.CHANNEL)
        })
@CommandOption(
        name = "member_of_the_week",
        description = "Configure Member of the Week voting, channels, and roles.",
        type = ApplicationCommandOption.Type.SUB_COMMAND,
        subCommands = {
            @SubCommand(
                    name = "paused",
                    description = "Whether automatic voting should be paused.",
                    type = ApplicationCommandOption.Type.BOOLEAN),
            @SubCommand(
                    name = "channel",
                    description = "Channel where Member of the Week voting is published.",
                    type = ApplicationCommandOption.Type.CHANNEL),
            @SubCommand(
                    name = "log_channel",
                    description = "Channel where Member of the Week votes are logged.",
                    type = ApplicationCommandOption.Type.CHANNEL),
            @SubCommand(
                    name = "role",
                    description = "Role assigned to the Member of the Week winner.",
                    type = ApplicationCommandOption.Type.ROLE),
            @SubCommand(
                    name = "voting_notification_role",
                    description = "Role pinged when a voting round opens.",
                    type = ApplicationCommandOption.Type.ROLE)
        })
@CommandOption(
        name = "moderation",
        description = "Configure the moderation log channel.",
        type = ApplicationCommandOption.Type.SUB_COMMAND,
        subCommands = {
            @SubCommand(
                    name = "log_channel",
                    description = "Channel for moderation reminders.",
                    type = ApplicationCommandOption.Type.CHANNEL,
                    required = true)
        })
public class SettingsCommand implements BotCommand {
    private static final Color SETTINGS_COLOR = Color.of(0x5865F2);

    private final GuildSettingsRepository guildSettingsRepository;
    private final ReactiveMongoTemplate mongoTemplate;

    @Override
    public Mono<?> handle(CommandContext ctx) {
        String guildId = ctx.getEvent()
                .getInteraction()
                .getGuildId()
                .map(Snowflake::asString)
                .orElse("");
        if (guildId.isBlank()) {
            return Mono.error(new CommandException(ctx.localize("settings.error.guild_only")));
        }

        if (hasSubcommand(ctx, "view")) return view(ctx, guildId);
        if (hasSubcommand(ctx, "confessions")) return updateConfessions(ctx, guildId);
        if (hasSubcommand(ctx, "member_of_the_week")) return updateMemberOfTheWeek(ctx, guildId);
        if (hasSubcommand(ctx, "moderation")) return updateModeration(ctx, guildId);

        return Mono.error(new CommandException(ctx.localize("settings.error.action")));
    }

    private Mono<?> view(CommandContext ctx, String guildId) {
        return getSettings(guildId)
                .flatMap(settings -> ctx.editReply()
                        .withEmbeds(EmbedCreateSpec.builder()
                                .color(SETTINGS_COLOR)
                                .title(ctx.localize("settings.view.title"))
                                .addField(
                                        ctx.localize("settings.view.confessions"),
                                        ctx.localize(
                                                settings.isConfessionsEnabled()
                                                        ? "settings.enabled"
                                                        : "settings.disabled"),
                                        true)
                                .addField(
                                        ctx.localize("settings.view.member_of_the_week"),
                                        ctx.localize(
                                                settings.isMemberOfTheWeekPaused()
                                                        ? "settings.paused"
                                                        : "settings.active"),
                                        true)
                                .addField(
                                        ctx.localize("settings.view.confessions_channel"),
                                        formatChannel(settings.getConfessionsChannelId()),
                                        true)
                                .addField(
                                        ctx.localize("settings.view.confessions_log_channel"),
                                        formatChannel(settings.getConfessionsLogChannelId()),
                                        true)
                                .addField(
                                        ctx.localize("settings.view.member_of_the_week_channel"),
                                        formatChannel(settings.getMemberOfTheWeekChannelId()),
                                        true)
                                .addField(
                                        ctx.localize("settings.view.member_of_the_week_log_channel"),
                                        formatChannel(settings.getMemberOfTheWeekLogChannelId()),
                                        true)
                                .addField(
                                        ctx.localize("settings.view.member_of_the_week_role"),
                                        formatRole(settings.getMemberOfTheWeekRoleId()),
                                        true)
                                .addField(
                                        ctx.localize("settings.view.member_of_the_week_voting_notification_role"),
                                        formatRole(settings.getMemberOfTheWeekVotingNotificationRoleId()),
                                        true)
                                .addField(
                                        ctx.localize("settings.view.moderation_log_channel"),
                                        formatChannel(settings.getModerationLogChannelId()),
                                        true)
                                .build()));
    }

    private Mono<?> updateConfessions(CommandContext ctx, String guildId) {
        boolean hasEnabled = ctx.getOption("enabled").isPresent();
        boolean enabled = ctx.getOptionAsBoolean("enabled").orElse(false);
        String channelId = getChannelId(ctx, "channel");
        String logChannelId = getChannelId(ctx, "log_channel");

        Update update = new Update();
        if (hasEnabled) update.set("confessionsEnabled", enabled);
        if (channelId != null) update.set("confessionsChannelId", channelId);
        if (logChannelId != null) update.set("confessionsLogChannelId", logChannelId);

        return update(guildId, update)
                .then(ctx.editReply(
                        channelId != null || logChannelId != null
                                ? ctx.localize("settings.channels.updated")
                                : ctx.localize(
                                        enabled ? "settings.confessions.enabled" : "settings.confessions.disabled")));
    }

    private Mono<?> updateMemberOfTheWeek(CommandContext ctx, String guildId) {
        boolean hasPaused = ctx.getOption("paused").isPresent();
        boolean paused = ctx.getOptionAsBoolean("paused").orElse(false);
        String channelId = getChannelId(ctx, "channel");
        String logChannelId = getChannelId(ctx, "log_channel");
        String roleId = getRoleId(ctx, "role");
        String votingNotificationRoleId = getRoleId(ctx, "voting_notification_role");

        Update update = new Update();
        if (hasPaused) update.set("memberOfTheWeekPaused", paused);
        if (channelId != null) update.set("memberOfTheWeekChannelId", channelId);
        if (logChannelId != null) update.set("memberOfTheWeekLogChannelId", logChannelId);
        if (roleId != null) update.set("memberOfTheWeekRoleId", roleId);
        if (votingNotificationRoleId != null) {
            update.set("memberOfTheWeekVotingNotificationRoleId", votingNotificationRoleId);
        }

        return update(guildId, update)
                .then(ctx.editReply(
                        channelId != null || logChannelId != null || roleId != null || votingNotificationRoleId != null
                                ? ctx.localize("settings.member_of_the_week.updated")
                                : ctx.localize(
                                        paused
                                                ? "settings.member_of_the_week.paused"
                                                : "settings.member_of_the_week.resumed")));
    }

    private Mono<?> updateModeration(CommandContext ctx, String guildId) {
        String channelId = getChannelId(ctx, "log_channel");
        return update(guildId, new Update().set("moderationLogChannelId", channelId))
                .then(ctx.editReply(ctx.localize("settings.channels.updated")));
    }

    // Atomic partial update: only the supplied fields are $set, so concurrent /settings calls
    // (or MOTW pause toggles) cannot clobber each other's changes. Defaults are $setOnInsert-only.
    private Mono<Void> update(String guildId, Update update) {
        Update effective = update;
        effective.setOnInsert("_id", guildId);
        effective.setOnInsert("locale", SupportedLocale.ENGLISH.getLocale().toLanguageTag());
        effective.setOnInsert("createdAt", System.currentTimeMillis());
        effective.setOnInsert("confessionsEnabled", true);
        effective.setOnInsert("memberOfTheWeekPaused", false);

        return mongoTemplate
                .findAndModify(
                        Query.query(Criteria.where("_id").is(guildId)),
                        effective,
                        FindAndModifyOptions.options().returnNew(true).upsert(true),
                        GuildSettings.class)
                .then();
    }

    private Mono<GuildSettings> getSettings(String guildId) {
        return guildSettingsRepository
                .findById(guildId)
                .defaultIfEmpty(GuildSettings.builder().id(guildId).build());
    }

    private boolean hasSubcommand(CommandContext ctx, String name) {
        return ctx.getEvent().getOption(name).isPresent();
    }

    private String getChannelId(CommandContext ctx, String optionName) {
        return ctx.getOptionAsSnowflake(optionName).map(Snowflake::asString).orElse(null);
    }

    private String getRoleId(CommandContext ctx, String optionName) {
        return ctx.getOptionAsSnowflake(optionName).map(Snowflake::asString).orElse(null);
    }

    private String formatChannel(String channelId) {
        return channelId == null || channelId.isBlank() ? "-" : "<#" + channelId + ">";
    }

    private String formatRole(String roleId) {
        return roleId == null || roleId.isBlank() ? "-" : "<@&" + roleId + ">";
    }
}
