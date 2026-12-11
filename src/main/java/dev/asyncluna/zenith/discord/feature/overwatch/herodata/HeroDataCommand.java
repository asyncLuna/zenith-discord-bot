package dev.asyncluna.zenith.discord.feature.overwatch.herodata;

import dev.asyncluna.zenith.core.integration.overfastapi.OverfastApiQueryParam;
import dev.asyncluna.zenith.core.integration.overfastapi.OverfastApiService;
import dev.asyncluna.zenith.discord.command.BotCommand;
import dev.asyncluna.zenith.discord.command.Command;
import dev.asyncluna.zenith.discord.command.CommandContext;
import dev.asyncluna.zenith.discord.command.CommandOption;
import discord4j.core.event.domain.interaction.ChatInputAutoCompleteEvent;
import discord4j.core.object.command.ApplicationCommandInteractionOption;
import discord4j.core.object.command.ApplicationCommandInteractionOptionValue;
import discord4j.core.object.command.ApplicationCommandOption;
import discord4j.core.object.component.ActionRow;
import discord4j.core.object.component.Button;
import discord4j.core.spec.EmbedCreateSpec;
import discord4j.discordjson.json.ApplicationCommandOptionChoiceData;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
@Command(
        name = "hero_data",
        description = "Get stats for a specific hero.",
        descriptionPl = "Pobierz statystyki konkretnej postaci.")
@CommandOption(
        name = "hero",
        description = "Filter by hero.",
        type = ApplicationCommandOption.Type.STRING,
        autocomplete = true,
        required = true)
@CommandOption(
        name = "locale",
        description = "Translation locale.",
        type = ApplicationCommandOption.Type.STRING,
        autocomplete = true)
public class HeroDataCommand implements BotCommand {
    private final OverfastApiService overfastApiService;
    private final HeroDataSessionManager sessionManager;
    private final HeroDataViewFactory viewFactory;

    @Override
    public Mono<?> handle(CommandContext ctx) {
        String heroKey = ctx.requireOptionAsString("hero").toLowerCase(Locale.ROOT);
        OverfastApiQueryParam.Locale locale = ctx.getOptionAsEnum("locale", OverfastApiQueryParam.Locale::fromApiName);

        String userId = ctx.getAuthor().getId().asString();

        HeroDataSession session = new HeroDataSession(userId, heroKey, locale);
        String sessionId = UUID.randomUUID().toString();
        sessionManager.put(sessionId, session);

        return overfastApiService.getHeroData(heroKey, locale).flatMap(heroData -> {
            EmbedCreateSpec embed =
                    viewFactory.createHeroDataEmbed(heroData, locale, ctx.getGuildSettings(), ctx.getI18nManager());

            String viewAbilitiesLabel = ctx.localize("hero.view_abilities");
            Button abilitiesButton = Button.primary("hd-abilities:" + sessionId, viewAbilitiesLabel);

            String viewPerksLabel = ctx.localize("hero.view_perks");
            Button perksButton = Button.secondary("hd-perks:" + sessionId, viewPerksLabel);

            return ctx.editReply().withEmbeds(embed).withComponents(ActionRow.of(abilitiesButton, perksButton));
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
                    case "hero" -> overfastApiService
                            .getHeroes()
                            .filter(hero -> hero.name().toLowerCase().contains(userInput))
                            .map(hero ->
                                    (ApplicationCommandOptionChoiceData) ApplicationCommandOptionChoiceData.builder()
                                            .name(hero.name())
                                            .value(hero.key())
                                            .build())
                            .take(25)
                            .collectList();
                    case "locale" -> Mono.just(OverfastApiQueryParam.Locale.values())
                            .flatMapMany(Flux::fromArray)
                            .filter(locale ->
                                    locale.getFriendlyName().toLowerCase().contains(userInput))
                            .map(locale ->
                                    (ApplicationCommandOptionChoiceData) ApplicationCommandOptionChoiceData.builder()
                                            .name(locale.getFriendlyName())
                                            .value(locale.toString())
                                            .build())
                            .take(25)
                            .collectList();
                    default -> Mono.just(Collections.emptyList());
                };

        return choicesMono.flatMap(event::respondWithSuggestions).then();
    }
}
