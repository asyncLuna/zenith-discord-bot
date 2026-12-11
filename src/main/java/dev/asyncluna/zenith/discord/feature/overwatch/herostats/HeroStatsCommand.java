package dev.asyncluna.zenith.discord.feature.overwatch.herostats;

import dev.asyncluna.zenith.core.integration.overfastapi.OverfastApiQueryParam;
import dev.asyncluna.zenith.core.integration.overfastapi.OverfastApiService;
import dev.asyncluna.zenith.core.integration.overfastapi.dto.HeroShort;
import dev.asyncluna.zenith.core.integration.overfastapi.dto.HeroStatsSummary;
import dev.asyncluna.zenith.discord.command.BotCommand;
import dev.asyncluna.zenith.discord.command.Command;
import dev.asyncluna.zenith.discord.command.CommandContext;
import dev.asyncluna.zenith.discord.command.CommandOption;
import dev.asyncluna.zenith.discord.util.DiscordConstants;
import discord4j.core.event.domain.interaction.ChatInputAutoCompleteEvent;
import discord4j.core.object.command.ApplicationCommandInteractionOption;
import discord4j.core.object.command.ApplicationCommandInteractionOptionValue;
import discord4j.core.object.command.ApplicationCommandOption;
import discord4j.core.object.component.ActionRow;
import discord4j.discordjson.json.ApplicationCommandOptionChoiceData;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
@Command(
        name = "hero_stats",
        description = "Get stats for a specific hero.",
        descriptionPl = "Pobierz statystyki konkretnej postaci.")
@CommandOption(
        name = "platform",
        description = "Filter by platform.",
        type = ApplicationCommandOption.Type.STRING,
        autocomplete = true,
        required = true)
@CommandOption(
        name = "gamemode",
        description = "Filter by gamemode.",
        type = ApplicationCommandOption.Type.STRING,
        autocomplete = true,
        required = true)
@CommandOption(
        name = "region",
        description = "Filter by region.",
        type = ApplicationCommandOption.Type.STRING,
        autocomplete = true,
        required = true)
@CommandOption(
        name = "role",
        description = "Filter by role.",
        type = ApplicationCommandOption.Type.STRING,
        autocomplete = true)
@CommandOption(
        name = "map",
        description = "Filter by map.",
        type = ApplicationCommandOption.Type.STRING,
        autocomplete = true)
@CommandOption(
        name = "competitive_division",
        description = "Filter by competitive division.",
        type = ApplicationCommandOption.Type.STRING,
        autocomplete = true)
@CommandOption(
        name = "order_by",
        description = "Order by a specific stat.",
        type = ApplicationCommandOption.Type.STRING,
        autocomplete = true)
public class HeroStatsCommand implements BotCommand {
    private final OverfastApiService overfastApiService;
    private final HeroStatsSessionManager sessionManager;
    private final HeroStatsViewFactory viewFactory;

    @Override
    public Mono<?> handle(CommandContext ctx) {
        OverfastApiQueryParam.Platform platform =
                ctx.requireOptionAsEnum("platform", OverfastApiQueryParam.Platform::fromApiName);
        String gamemode = ctx.requireOptionAsString("gamemode");
        OverfastApiQueryParam.Region region =
                ctx.requireOptionAsEnum("region", OverfastApiQueryParam.Region::fromApiName);
        OverfastApiQueryParam.Role role = ctx.getOptionAsEnum("role", OverfastApiQueryParam.Role::fromApiName);
        String mapKey = ctx.getOptionAsString("map").orElse(null);
        OverfastApiQueryParam.CompetitiveDivision competitiveDivision =
                ctx.getOptionAsEnum("competitive_division", OverfastApiQueryParam.CompetitiveDivision::fromApiName);
        OverfastApiQueryParam.OrderBy orderBy =
                ctx.getOptionAsEnum("order_by", OverfastApiQueryParam.OrderBy::fromApiName);

        String userId = ctx.getAuthor().getId().asString();

        HeroStatsSession session =
                new HeroStatsSession(userId, platform, gamemode, region, role, mapKey, competitiveDivision, orderBy);

        String sessionId = UUID.randomUUID().toString();

        Mono<Map<String, HeroShort>> heroesMapMono = overfastApiService
                .getHeroes()
                .collect(Collectors.toMap(hero -> hero.key().toLowerCase(Locale.ROOT), hero -> hero));

        Mono<Map<String, String>> mapsNameMapMono = overfastApiService
                .getMaps()
                .collect(Collectors.toMap(
                        map -> map.key().toLowerCase(Locale.ROOT),
                        dev.asyncluna.zenith.core.integration.overfastapi.dto.Map::name));

        Mono<List<HeroStatsSummary>> statsMono = overfastApiService
                .getHeroStats(platform, gamemode, region, role, mapKey, competitiveDivision, orderBy)
                .collectList();

        return Mono.zip(statsMono, heroesMapMono, mapsNameMapMono).flatMap(tuple -> {
            List<HeroStatsSummary> heroStats = tuple.getT1();
            Map<String, HeroShort> heroesMap = tuple.getT2();
            Map<String, String> mapsNameMap = tuple.getT3();

            if (heroStats.isEmpty())
                return ctx.editReply(ctx.localize("hero.no_results")).then();

            session.setSelectedHeroKey(heroStats.getFirst().hero().toLowerCase(Locale.ROOT));
            sessionManager.put(sessionId, session);

            String friendlyMapName =
                    mapKey != null ? mapsNameMap.getOrDefault(mapKey.toLowerCase(Locale.ROOT), mapKey) : null;

            var view =
                    viewFactory.createView(heroStats, heroesMap, session, sessionId, friendlyMapName, ctx.getLocale());

            return ctx.editReply()
                    .withEmbeds(view.embed())
                    .withComponents(view.components().toArray(ActionRow[]::new));
        });
    }

    @Override
    public Mono<Void> autocomplete(ChatInputAutoCompleteEvent event) {
        ApplicationCommandInteractionOption focusedOption = event.getFocusedOption();
        String optionName = focusedOption.getName();
        String userInput = focusedOption
                .getValue()
                .map(ApplicationCommandInteractionOptionValue::asString)
                .map(String::toLowerCase)
                .orElse("");

        Mono<List<ApplicationCommandOptionChoiceData>> choicesMono =
                switch (optionName) {
                    case "platform" -> Mono.just(Arrays.stream(OverfastApiQueryParam.Platform.values())
                            .filter(platform -> platform.name().contains(userInput))
                            .map(platform ->
                                    (ApplicationCommandOptionChoiceData) ApplicationCommandOptionChoiceData.builder()
                                            .name(platform.getFriendlyName())
                                            .value(platform.name())
                                            .build())
                            .toList());
                    case "gamemode" -> Mono.just(List.of(
                            ApplicationCommandOptionChoiceData.builder()
                                    .name("Quick Play")
                                    .value("quickplay")
                                    .build(),
                            ApplicationCommandOptionChoiceData.builder()
                                    .name("Competitive")
                                    .value("competitive")
                                    .build()));
                    case "region" -> Mono.just(Arrays.stream(OverfastApiQueryParam.Region.values())
                            .filter(region -> region.name().contains(userInput))
                            .map(region ->
                                    (ApplicationCommandOptionChoiceData) ApplicationCommandOptionChoiceData.builder()
                                            .name(region.getFriendlyName())
                                            .value(region.name())
                                            .build())
                            .toList());
                    case "role" -> Mono.just(Arrays.stream(OverfastApiQueryParam.Role.values())
                            .filter(role -> role.name().contains(userInput))
                            .map(role ->
                                    (ApplicationCommandOptionChoiceData) ApplicationCommandOptionChoiceData.builder()
                                            .name(role.getFriendlyName())
                                            .value(role.name())
                                            .build())
                            .toList());
                    case "map" -> overfastApiService
                            .getMaps()
                            .filter(map -> map.name().toLowerCase().contains(userInput))
                            .take(DiscordConstants.MAX_AUTO_COMPLETE_RESULTS)
                            .map(map ->
                                    (ApplicationCommandOptionChoiceData) ApplicationCommandOptionChoiceData.builder()
                                            .name(map.name())
                                            .value(map.key())
                                            .build())
                            .collectList();
                    case "competitive_division" -> Mono.just(Arrays.stream(
                                    OverfastApiQueryParam.CompetitiveDivision.values())
                            .filter(competitiveDivision ->
                                    competitiveDivision.name().toLowerCase().contains(userInput))
                            .map(competitiveDivision ->
                                    (ApplicationCommandOptionChoiceData) ApplicationCommandOptionChoiceData.builder()
                                            .name(competitiveDivision.getFriendlyName())
                                            .value(competitiveDivision.name())
                                            .build())
                            .toList());
                    case "order_by" -> Mono.just(Arrays.stream(OverfastApiQueryParam.OrderBy.values())
                            .filter(orderBy -> orderBy.name().toLowerCase().contains(userInput))
                            .map(orderBy ->
                                    (ApplicationCommandOptionChoiceData) ApplicationCommandOptionChoiceData.builder()
                                            .name(orderBy.getFriendlyName())
                                            .value(orderBy.toString())
                                            .build())
                            .toList());
                    default -> Mono.just(Collections.emptyList());
                };

        return choicesMono.flatMap(event::respondWithSuggestions).then();
    }
}
