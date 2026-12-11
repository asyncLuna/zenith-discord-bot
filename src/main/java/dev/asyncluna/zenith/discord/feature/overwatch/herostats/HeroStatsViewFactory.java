package dev.asyncluna.zenith.discord.feature.overwatch.herostats;

import dev.asyncluna.zenith.core.i18n.I18nManager;
import dev.asyncluna.zenith.core.integration.overfastapi.dto.HeroShort;
import dev.asyncluna.zenith.core.integration.overfastapi.dto.HeroStatsSummary;
import dev.asyncluna.zenith.core.util.TextUtils;
import dev.asyncluna.zenith.discord.feature.overwatch.OverwatchProperties;
import dev.asyncluna.zenith.discord.util.DiscordConstants;
import dev.asyncluna.zenith.discord.util.EmbedUtils;
import discord4j.core.object.component.ActionRow;
import discord4j.core.object.component.Button;
import discord4j.core.object.component.SelectMenu;
import discord4j.core.spec.EmbedCreateSpec;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Single builder for the /hero_stats message (embed plus select menus). Used by the initial command reply, the
 * details "go back" button, and replaced by the selection renderer for the embed after a menu choice.
 */
@Component
@RequiredArgsConstructor
public class HeroStatsViewFactory {

    private final I18nManager i18nManager;
    private final OverwatchProperties overwatchProperties;

    public record StatsView(EmbedCreateSpec embed, List<ActionRow> components) {}

    public StatsView createView(
            List<HeroStatsSummary> stats,
            Map<String, HeroShort> heroesByKey,
            HeroStatsSession session,
            String sessionId,
            String friendlyMapName,
            Locale locale) {
        HeroStatsSummary displayed = stats.stream()
                .filter(stat -> stat.hero().equalsIgnoreCase(session.getSelectedHeroKey()))
                .findFirst()
                .orElseGet(stats::getFirst);
        HeroShort displayedDetails = heroesByKey.get(displayed.hero().toLowerCase(Locale.ROOT));

        Button detailsButton = Button.primary("hs-btn:" + sessionId, i18nManager.localize("hero.view_details", locale));

        List<ActionRow> components;
        if (stats.size() <= DiscordConstants.MAX_COMPONENT_ENTRIES) {
            SelectMenu menu = createMenu("hs-1:" + sessionId, stats, heroesByKey, locale);
            components = List.of(ActionRow.of(detailsButton), ActionRow.of(menu));
        } else {
            List<HeroStatsSummary> firstHalf =
                    stats.stream().limit(DiscordConstants.MAX_COMPONENT_ENTRIES).toList();
            List<HeroStatsSummary> secondHalf = stats.stream()
                    .skip(DiscordConstants.MAX_COMPONENT_ENTRIES)
                    .limit(DiscordConstants.MAX_COMPONENT_ENTRIES)
                    .toList();
            components = List.of(
                    ActionRow.of(createMenu("hs-1:" + sessionId, firstHalf, heroesByKey, locale)),
                    ActionRow.of(createMenu("hs-2:" + sessionId, secondHalf, heroesByKey, locale)),
                    ActionRow.of(detailsButton));
        }

        return new StatsView(
                createStatsEmbed(session, displayed, displayedDetails, friendlyMapName, locale), components);
    }

    public EmbedCreateSpec createStatsEmbed(
            HeroStatsSession session,
            HeroStatsSummary stats,
            HeroShort heroDetails,
            String friendlyMapName,
            Locale locale) {
        String title = heroDetails != null ? heroDetails.name() : TextUtils.capitalizeFully(stats.hero());

        if (title == null || title.isBlank()) {
            return EmbedCreateSpec.builder()
                    .title(i18nManager.localize("hero.unknown_hero_title", locale))
                    .description(i18nManager.localize("hero.unknown_hero_description", locale))
                    .color(EmbedUtils.ERROR_COLOR)
                    .build();
        }

        EmbedCreateSpec.Builder embedBuilder =
                EmbedCreateSpec.builder().title(title).color(EmbedUtils.DEFAULT_COLOR);

        String roleName = null;
        String roleKey = null;
        if (session.role() != null) {
            roleName = session.role().getFriendlyName();
            roleKey = session.role().toString();
        } else if (heroDetails != null && !TextUtils.isBlank(heroDetails.role())) {
            roleName = TextUtils.capitalizeFully(heroDetails.role());
            roleKey = heroDetails.role();
        }
        if (roleName != null && !roleName.isBlank()) {
            String emoji = roleEmoji(roleKey);
            embedBuilder.addField(
                    i18nManager.localize("hero.role", locale),
                    emoji.isBlank() ? roleName : emoji + " " + roleName,
                    true);
        }

        embedBuilder
                .addField(
                        i18nManager.localize("hero.platform", locale),
                        session.platform().getFriendlyName(),
                        true)
                .addField(
                        i18nManager.localize("hero.gamemode", locale),
                        TextUtils.capitalizeFully(session.gamemode()),
                        true)
                .addField(
                        i18nManager.localize("hero.region", locale),
                        session.region().getFriendlyName(),
                        true);

        if (friendlyMapName != null) {
            embedBuilder.addField(i18nManager.localize("hero.map", locale), friendlyMapName, true);
        }
        if (session.competitiveDivision() != null) {
            embedBuilder.addField(
                    i18nManager.localize("hero.competitive_division", locale),
                    session.competitiveDivision().getFriendlyName(),
                    true);
        }
        if (session.orderBy() != null) {
            embedBuilder.addField(
                    i18nManager.localize("hero.order_by", locale),
                    session.orderBy().getFriendlyName(),
                    true);
        }

        embedBuilder
                .addField(i18nManager.localize("hero.pickrate", locale), percentage(stats.pickrate()), true)
                .addField(i18nManager.localize("hero.winrate", locale), percentage(stats.winrate()), true)
                .addField(i18nManager.localize("hero.banrate", locale), percentage(stats.banrate()), true);

        if (heroDetails != null && !TextUtils.isBlank(heroDetails.portrait())) {
            embedBuilder.thumbnail(heroDetails.portrait());
        }

        return embedBuilder.build();
    }

    /** Configured custom emoji for a role key (tank/damage/support); empty when unconfigured or unknown. */
    public String roleEmoji(String role) {
        if (role == null) return "";
        return overwatchProperties.getRoleEmojis().getOrDefault(role.toLowerCase(Locale.ROOT), "");
    }

    private SelectMenu createMenu(
            String customId, List<HeroStatsSummary> subset, Map<String, HeroShort> heroesByKey, Locale locale) {
        List<SelectMenu.Option> options = subset.stream()
                .map(stat -> SelectMenu.Option.of(displayName(heroesByKey, stat.hero()), stat.hero()))
                .toList();
        String placeholder = String.format(
                i18nManager.localize("hero.select_a_hero", locale),
                displayName(heroesByKey, subset.getFirst().hero()),
                displayName(heroesByKey, subset.getLast().hero()));
        return SelectMenu.of(customId, options).withPlaceholder(placeholder);
    }

    private String displayName(Map<String, HeroShort> heroesByKey, String heroKey) {
        HeroShort details = heroesByKey.get(heroKey.toLowerCase(Locale.ROOT));
        return details != null ? details.name() : heroKey;
    }

    private String percentage(Double value) {
        return value != null ? value + "%" : "N/A";
    }
}
