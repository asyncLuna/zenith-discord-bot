package dev.asyncluna.zenith.discord.feature.overwatch.herostats;

import dev.asyncluna.zenith.core.i18n.I18nManager;
import dev.asyncluna.zenith.core.i18n.SupportedLocale;
import dev.asyncluna.zenith.core.integration.overfastapi.OverfastApiService;
import dev.asyncluna.zenith.core.integration.overfastapi.dto.HeroShort;
import dev.asyncluna.zenith.core.integration.overfastapi.dto.HeroStatsSummary;
import dev.asyncluna.zenith.discord.listener.EventListener;
import dev.asyncluna.zenith.discord.settings.GuildSettingsProvider;
import discord4j.common.util.Snowflake;
import discord4j.core.event.domain.interaction.ButtonInteractionEvent;
import discord4j.core.object.component.ActionRow;
import discord4j.core.object.component.Button;
import discord4j.core.spec.EmbedCreateSpec;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
@Slf4j
public class HeroStatsButtonListener implements EventListener<ButtonInteractionEvent> {
    private final OverfastApiService overfastApiService;
    private final GuildSettingsProvider guildSettingsProvider;
    private final I18nManager i18nManager;
    private final HeroStatsSessionManager sessionManager;
    private final HeroStatsViewFactory viewFactory;
    private final dev.asyncluna.zenith.discord.feature.overwatch.herodata.HeroDataViewFactory heroDataViewFactory;

    @Override
    public Mono<Void> execute(ButtonInteractionEvent event) {
        String fullCustomId = event.getCustomId();

        String[] parts = fullCustomId.split(":", 2);
        String btnPrefix = parts[0];

        if (!"hs-btn".equals(btnPrefix) && !"hs-back".equals(btnPrefix)) return Mono.empty();
        if (parts.length < 2) return Mono.empty();

        String sessionId = parts[1];
        HeroStatsSession session = sessionManager.get(sessionId);
        String guildIdStr =
                event.getInteraction().getGuildId().map(Snowflake::asString).orElse("");

        return guildSettingsProvider
                .get(guildIdStr)
                .flatMap(settings -> {
                    Locale currentLocale =
                            SupportedLocale.forLanguageTag(settings.getLocale()).getLocale();

                    if (session == null) {
                        return event.reply()
                                .withEphemeral(true)
                                .withContent(i18nManager.localize(
                                        "error.menu_interaction_expired", currentLocale, "hero_stats"));
                    }

                    String interactionUserId =
                            event.getInteraction().getUser().getId().asString();
                    if (!session.userId().equals(interactionUserId)) {
                        String localizedError = i18nManager.localize("error.menu_not_owned", currentLocale);
                        return event.reply().withEphemeral(true).withContent(localizedError);
                    }

                    if ("hs-back".equals(btnPrefix)) {
                        return handleGoBack(event, session, sessionId, currentLocale);
                    }

                    String heroKey = session.getSelectedHeroKey();
                    if (heroKey == null) return Mono.empty();

                    return overfastApiService.getHeroData(heroKey, null).flatMap(heroData -> {
                        EmbedCreateSpec detailedEmbed =
                                heroDataViewFactory.createHeroDataEmbed(heroData, null, settings, i18nManager);

                        String goBackLabel = i18nManager.localize("hero.go_back", currentLocale);
                        Button backButton = Button.danger("hs-back:" + sessionId, goBackLabel);

                        return event.edit().withEmbeds(detailedEmbed).withComponents(ActionRow.of(backButton));
                    });
                })
                .then();
    }

    private Mono<Void> handleGoBack(
            ButtonInteractionEvent event, HeroStatsSession session, String sessionId, Locale currentLocale) {
        Mono<Map<String, HeroShort>> heroesMapMono = overfastApiService
                .getHeroes()
                .collect(Collectors.toMap(hero -> hero.key().toLowerCase(Locale.ROOT), hero -> hero));

        Mono<Map<String, String>> mapsNameMapMono = overfastApiService
                .getMaps()
                .collect(Collectors.toMap(
                        map -> map.key().toLowerCase(),
                        dev.asyncluna.zenith.core.integration.overfastapi.dto.Map::name));

        Mono<List<HeroStatsSummary>> statsMono = overfastApiService
                .getHeroStats(
                        session.platform(),
                        session.gamemode(),
                        session.region(),
                        session.role(),
                        session.map(),
                        session.competitiveDivision(),
                        session.orderBy())
                .collectList();

        return Mono.zip(statsMono, heroesMapMono, mapsNameMapMono).flatMap(tuple -> {
            List<HeroStatsSummary> heroStatsList = tuple.getT1();
            Map<String, HeroShort> heroesMap = tuple.getT2();
            Map<String, String> mapsNameMap = tuple.getT3();

            String currentHeroKey = session.getSelectedHeroKey();
            String friendlyMapName = session.map() != null
                    ? mapsNameMap.getOrDefault(session.map().toLowerCase(Locale.ROOT), session.map())
                    : null;

            var view = viewFactory.createView(
                    heroStatsList, heroesMap, session, sessionId, friendlyMapName, currentLocale);

            return event.edit()
                    .withEmbeds(view.embed())
                    .withComponents(view.components().toArray(ActionRow[]::new));
        });
    }
}
