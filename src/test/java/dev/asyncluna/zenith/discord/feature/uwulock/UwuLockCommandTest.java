package dev.asyncluna.zenith.discord.feature.uwulock;

import static org.assertj.core.api.Assertions.assertThat;

import dev.asyncluna.zenith.core.model.UwuLock;
import dev.asyncluna.zenith.discord.command.CommandOption;
import discord4j.core.object.command.ApplicationCommandOption;
import java.time.Instant;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class UwuLockCommandTest {
    @Test
    void formatsRelativeDiscordTimestamp() {
        UwuLock lock = new UwuLock("123", Instant.ofEpochSecond(1700000000));

        assertThat(UwuLockCommand.formatLock(lock, 1, "unknown")).isEqualTo("`#1.` - <@123> - <t:1700000000:R>");
    }

    @Test
    void declaresClearSubCommand() {
        var clear = Arrays.stream(UwuLockCommand.class.getAnnotationsByType(CommandOption.class))
                .filter(option -> option.name().equals("clear"))
                .findFirst();

        assertThat(clear).isPresent();
        assertThat(clear.get().type()).isEqualTo(ApplicationCommandOption.Type.SUB_COMMAND);
    }

    @Test
    void formatsLegacyLockWithoutTimestamp() {
        assertThat(UwuLockCommand.formatLock(new UwuLock("123", null), 2, "unknown"))
                .isEqualTo("`#2.` - <@123> - unknown");
    }
}
