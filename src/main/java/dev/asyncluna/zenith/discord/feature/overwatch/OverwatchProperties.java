package dev.asyncluna.zenith.discord.feature.overwatch;

import java.util.HashMap;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Guild-agnostic Overwatch presentation settings; custom-emoji markup is environment specific. */
@ConfigurationProperties(prefix = "zenith.overwatch")
@Getter
@Setter
public class OverwatchProperties {

    private Map<String, String> roleEmojis = new HashMap<>(Map.of(
            "tank", "<:tank:1516490952926298212>",
            "damage", "<:damage:1516490951789645955>",
            "support", "<:support:1516490950719963326>"));
}
