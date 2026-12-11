package dev.asyncluna.zenith.discord.feature.overwatch.maps;

import dev.asyncluna.zenith.core.integration.overfastapi.OverfastApiService;
import dev.asyncluna.zenith.core.integration.overfastapi.dto.Map;
import dev.asyncluna.zenith.core.util.TextUtils;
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
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
@Command(
        name = "map",
        description = "Get a list of maps for a specific gamemode.",
        descriptionPl = "Pobierz listę map dla konkretnego trybu gry.")
@CommandOption(
        name = "gamemode",
        description = "Filter by gamemode.",
        type = ApplicationCommandOption.Type.STRING,
        autocomplete = true,
        required = true)
public class MapCommand implements BotCommand {
    private final OverfastApiService overfastApiService;
    private final MapSessionManager sessionManager;
    private final MapViewFactory viewFactory;

    @Override
    public Mono<?> handle(CommandContext ctx) {
        String gamemode = ctx.requireOptionAsString("gamemode")
                .toLowerCase(Locale.ROOT)
                .replace("_", "-")
                .replace(" ", "-");

        String userId = ctx.getAuthor().getId().asString();
        MapSession session = new MapSession(userId, gamemode);
        String sessionId = UUID.randomUUID().toString();

        return overfastApiService.getMaps(gamemode).collectList().flatMap(maps -> {
            if (maps.isEmpty()) {
                return ctx.editReply(ctx.localize("map.no_results")).then();
            }

            session.setSelectedMapKey(maps.getFirst().key().toLowerCase(Locale.ROOT));
            sessionManager.put(sessionId, session);

            var view = viewFactory.createView(maps, maps.getFirst(), sessionId, ctx.getLocale());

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

        Mono<List<ApplicationCommandOptionChoiceData>> choicesMono = optionName.equals("gamemode")
                ? overfastApiService
                        .getMaps()
                        .flatMapIterable(Map::gamemodes)
                        .distinct()
                        .filter(gamemode -> gamemode.toLowerCase().contains(userInput))
                        .take(DiscordConstants.MAX_AUTO_COMPLETE_RESULTS)
                        .map(gamemode ->
                                (ApplicationCommandOptionChoiceData) ApplicationCommandOptionChoiceData.builder()
                                        .name(TextUtils.capitalizeFully(gamemode.replace("-", " ")))
                                        .value(gamemode)
                                        .build())
                        .collectList()
                : Mono.just(Collections.emptyList());

        return choicesMono.flatMap(event::respondWithSuggestions).then();
    }
}
