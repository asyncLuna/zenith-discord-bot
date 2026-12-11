package dev.asyncluna.zenith.discord.feature.overwatch.herodata;

import dev.asyncluna.zenith.core.i18n.I18nManager;
import dev.asyncluna.zenith.core.i18n.SupportedLocale;
import dev.asyncluna.zenith.core.integration.overfastapi.OverfastApiQueryParam;
import dev.asyncluna.zenith.core.integration.overfastapi.dto.Hero;
import dev.asyncluna.zenith.core.integration.overfastapi.dto.HitPoints;
import dev.asyncluna.zenith.core.model.GuildSettings;
import dev.asyncluna.zenith.core.util.TextUtils;
import dev.asyncluna.zenith.discord.feature.overwatch.OverwatchProperties;
import dev.asyncluna.zenith.discord.util.EmbedUtils;
import discord4j.core.spec.EmbedCreateSpec;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Builds the detailed hero embed shared by /hero_data and the /hero_stats details button. */
@Component
@RequiredArgsConstructor
public class HeroDataViewFactory {

    private final OverwatchProperties overwatchProperties;

    public EmbedCreateSpec createHeroDataEmbed(
            Hero heroData, OverfastApiQueryParam.Locale locale, GuildSettings guildSettings, I18nManager i18nManager) {
        Locale currentLocale =
                SupportedLocale.forLanguageTag(guildSettings.getLocale()).getLocale();
        String title = heroData != null ? heroData.name() : "";
        String thumbnail = heroData != null ? heroData.portrait() : "";

        if (title == null || title.isBlank()) {
            return EmbedCreateSpec.builder()
                    .title(i18nManager.localize("hero.unknown_hero_title", currentLocale))
                    .description(i18nManager.localize("hero.unknown_hero_description", currentLocale))
                    .color(EmbedUtils.ERROR_COLOR)
                    .build();
        }

        EmbedCreateSpec.Builder embedBuilder =
                EmbedCreateSpec.builder().title(title).color(EmbedUtils.DEFAULT_COLOR);

        if (!TextUtils.isBlank(thumbnail)) embedBuilder.thumbnail(thumbnail);
        if (!TextUtils.isBlank(heroData.description())) embedBuilder.description(heroData.description());

        if (!TextUtils.isBlank(heroData.role())) {
            String emoji = overwatchProperties
                    .getRoleEmojis()
                    .getOrDefault(heroData.role().toLowerCase(Locale.ROOT), "");
            String roleValue = TextUtils.capitalizeFully(heroData.role());
            embedBuilder.addField(
                    i18nManager.localize("hero.role", currentLocale),
                    emoji.isBlank() ? roleValue : emoji + " " + roleValue,
                    true);
        }

        if (!TextUtils.isBlank(heroData.subrole())) {
            embedBuilder.addField(
                    i18nManager.localize("hero.sub_role", currentLocale),
                    TextUtils.capitalizeFully(heroData.subrole()),
                    true);
        }

        if (heroData.hitpoints() != null) {
            embedBuilder.addField(
                    i18nManager.localize("hero.hitpoints", currentLocale),
                    formatHitPoints(heroData.hitpoints(), currentLocale, i18nManager),
                    true);
        }

        if (!TextUtils.isBlank(heroData.location())) {
            embedBuilder.addField(
                    i18nManager.localize("hero.location", currentLocale),
                    TextUtils.capitalizeFully(heroData.location()),
                    true);
        }

        if (heroData.age() != null) {
            embedBuilder.addField(
                    i18nManager.localize("hero.age", currentLocale), String.valueOf(heroData.age()), true);
        }

        if (!TextUtils.isBlank(heroData.birthday())) {
            embedBuilder.addField(
                    i18nManager.localize("hero.birthday", currentLocale),
                    TextUtils.capitalizeFully(heroData.birthday()),
                    true);
        }

        if (locale != null) {
            embedBuilder.footer(
                    i18nManager.localize("locale", currentLocale, locale) + ": " + locale.getFriendlyName(), null);
        }

        return embedBuilder.build();
    }

    public String formatHitPoints(HitPoints hitPoints, Locale currentLocale, I18nManager i18nManager) {
        StringBuilder hitPointsBuilder = new StringBuilder();

        if (hitPoints.health() > 0) {
            hitPointsBuilder
                    .append(hitPoints.health())
                    .append(" ")
                    .append(i18nManager.localize("hero.hitpoints.health", currentLocale));
        }
        if (hitPoints.armor() > 0) {
            if (!hitPointsBuilder.isEmpty()) hitPointsBuilder.append(", ");
            hitPointsBuilder
                    .append(hitPoints.armor())
                    .append(" ")
                    .append(i18nManager.localize("hero.hitpoints.armor", currentLocale));
        }
        if (hitPoints.shields() > 0) {
            if (!hitPointsBuilder.isEmpty()) hitPointsBuilder.append(", ");
            hitPointsBuilder
                    .append(hitPoints.shields())
                    .append(" ")
                    .append(i18nManager.localize("hero.hitpoints.shields", currentLocale));
        }

        if (hitPointsBuilder.isEmpty()) return String.valueOf(hitPoints.total());

        return hitPoints.total() + " (" + hitPointsBuilder + ")";
    }
}
