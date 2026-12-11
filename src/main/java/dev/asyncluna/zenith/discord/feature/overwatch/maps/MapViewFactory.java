package dev.asyncluna.zenith.discord.feature.overwatch.maps;

import dev.asyncluna.zenith.core.i18n.I18nManager;
import dev.asyncluna.zenith.core.integration.overfastapi.dto.Map;
import dev.asyncluna.zenith.core.util.TextUtils;
import dev.asyncluna.zenith.discord.util.DiscordConstants;
import dev.asyncluna.zenith.discord.util.EmbedUtils;
import discord4j.core.object.component.ActionRow;
import discord4j.core.object.component.SelectMenu;
import discord4j.core.spec.EmbedCreateSpec;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Single builder for the /map message (embed plus select menus), shared by the command and its select listener. */
@Component
@RequiredArgsConstructor
public class MapViewFactory {

    private final I18nManager i18nManager;

    public record MapView(EmbedCreateSpec embed, List<ActionRow> components) {}

    public MapView createView(List<Map> maps, Map displayedMap, String sessionId, Locale locale) {
        List<ActionRow> components;
        if (maps.size() <= DiscordConstants.MAX_COMPONENT_ENTRIES) {
            components = List.of(ActionRow.of(createMenu("map-1:" + sessionId, maps, locale)));
        } else {
            List<Map> firstHalf =
                    maps.stream().limit(DiscordConstants.MAX_COMPONENT_ENTRIES).toList();
            List<Map> secondHalf = maps.stream()
                    .skip(DiscordConstants.MAX_COMPONENT_ENTRIES)
                    .limit(DiscordConstants.MAX_COMPONENT_ENTRIES)
                    .toList();
            components = List.of(
                    ActionRow.of(createMenu("map-1:" + sessionId, firstHalf, locale)),
                    ActionRow.of(createMenu("map-2:" + sessionId, secondHalf, locale)));
        }
        return new MapView(createMapEmbed(displayedMap, locale), components);
    }

    public EmbedCreateSpec createMapEmbed(Map map, Locale locale) {
        EmbedCreateSpec.Builder embedBuilder =
                EmbedCreateSpec.builder().title(map.name()).color(EmbedUtils.DEFAULT_COLOR);

        if (!TextUtils.isBlank(map.location())) {
            embedBuilder.addField(i18nManager.localize("map.location", locale), map.location(), true);
        }

        if (!TextUtils.isBlank(map.countryCode())) {
            embedBuilder.addField(
                    i18nManager.localize("map.country_code", locale),
                    map.countryCode().toUpperCase(Locale.ROOT),
                    true);
        }

        if (map.gamemodes() != null && !map.gamemodes().isEmpty()) {
            String modesList = map.gamemodes().stream()
                    .map(mode -> TextUtils.capitalizeFully(mode.replace("-", " ")))
                    .collect(Collectors.joining(", "));
            embedBuilder.addField(i18nManager.localize("map.gamemodes", locale), modesList, false);
        }

        if (!TextUtils.isBlank(map.screenshot())) embedBuilder.image(map.screenshot());

        return embedBuilder.build();
    }

    private SelectMenu createMenu(String customId, List<Map> subset, Locale locale) {
        String placeholder = String.format(
                i18nManager.localize("map.select_a_map", locale),
                subset.getFirst().name(),
                subset.getLast().name());
        return SelectMenu.of(
                        customId,
                        subset.stream()
                                .map(map -> SelectMenu.Option.of(map.name(), map.key()))
                                .toList())
                .withPlaceholder(placeholder);
    }
}
