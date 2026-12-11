package dev.asyncluna.zenith.discord.feature.overwatch.herostats;

import dev.asyncluna.zenith.core.i18n.I18nManager;
import dev.asyncluna.zenith.core.integration.overfastapi.dto.HeroShort;
import dev.asyncluna.zenith.core.integration.overfastapi.dto.HeroStatsSummary;
import discord4j.core.object.component.ActionRow;
import discord4j.core.object.component.Button;
import discord4j.core.object.entity.Message;
import discord4j.core.spec.EmbedCreateSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Builds the message view shown after a hero is selected. */
@Component
@RequiredArgsConstructor
public class HeroStatsSelectionRenderer {
    private final I18nManager i18nManager;
    private final HeroStatsViewFactory viewFactory;

    public EmbedCreateSpec renderEmbed(
            HeroStatsSession session, HeroStatsSummary stats, HeroShort hero, Locale locale) {
        return viewFactory.createStatsEmbed(session, stats, hero, session.map(), locale);
    }

    public List<ActionRow> replaceDetailsButton(Message message, String sessionId, Locale locale) {
        Button detailsButton = Button.primary("hs-btn:" + sessionId, i18nManager.localize("hero.view_details", locale));
        List<ActionRow> components = new ArrayList<>();

        message.getComponents().forEach(component -> {
            if (component instanceof ActionRow actionRow) {
                boolean containsButton = actionRow.getChildren().stream().anyMatch(child -> child instanceof Button);
                components.add(containsButton ? ActionRow.of(detailsButton) : actionRow);
            }
        });
        return components;
    }
}
