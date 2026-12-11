package dev.asyncluna.zenith.discord.feature.settings;

import static org.assertj.core.api.Assertions.assertThat;

import dev.asyncluna.zenith.discord.command.Command;
import dev.asyncluna.zenith.discord.command.CommandOption;
import discord4j.core.object.command.ApplicationCommandOption;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class SettingsCommandTest {
    @Test
    void remainsAdministratorOnlyAndExposesGuildChannelAndRoleSettings() {
        Command command = SettingsCommand.class.getAnnotation(Command.class);
        CommandOption memberOfTheWeek = Arrays.stream(SettingsCommand.class.getAnnotationsByType(CommandOption.class))
                .filter(option -> option.name().equals("member_of_the_week"))
                .findFirst()
                .orElseThrow();

        assertThat(command.defaultMemberPermissions()).containsExactly(discord4j.rest.util.Permission.ADMINISTRATOR);
        assertThat(memberOfTheWeek.subCommands())
                .filteredOn(option -> option.type() == ApplicationCommandOption.Type.CHANNEL)
                .extracting(option -> option.name())
                .contains("channel", "log_channel");
        assertThat(memberOfTheWeek.subCommands())
                .filteredOn(option -> option.type() == ApplicationCommandOption.Type.ROLE)
                .extracting(option -> option.name())
                .contains("role", "voting_notification_role");
    }
}
