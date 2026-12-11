package dev.asyncluna.zenith.memberoftheweek;

import dev.asyncluna.zenith.memberoftheweek.model.MemberOfTheWeekVoteCount;
import discord4j.common.util.Snowflake;
import discord4j.core.GatewayDiscordClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Maintains the Member of the Week role. When the previous winner is known (recorded on the previous closed round)
 * only that member is touched; the full member scan is only a fallback for legacy rounds without a recorded
 * winner.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MemberOfTheWeekRoleUpdater {

    private final GatewayDiscordClient gatewayDiscordClient;

    public Mono<Void> updateRole(
            String guildId, String configuredRoleId, String previousWinnerId, MemberOfTheWeekVoteCount selectedWinner) {
        if (configuredRoleId == null || configuredRoleId.isBlank()) {
            return Mono.empty();
        }
        Snowflake roleId = Snowflake.of(configuredRoleId);
        String selectedWinnerId = selectedWinner != null ? selectedWinner.candidateId() : null;

        return gatewayDiscordClient
                .getGuildById(Snowflake.of(guildId))
                .flatMap(guild -> removePreviousWinnerRole(guildId, guild, roleId, previousWinnerId, selectedWinnerId)
                        .then(
                                selectedWinner == null
                                        ? Mono.empty()
                                        : guild.getMemberById(Snowflake.of(selectedWinnerId))
                                                .flatMap(member -> member.addRole(roleId))
                                                .onErrorResume(error -> {
                                                    log.warn(
                                                            "Winner {} is no longer in guild {}; skipping role assignment",
                                                            selectedWinnerId,
                                                            guildId);
                                                    return Mono.empty();
                                                }))
                        .then())
                .doOnSuccess(ignored -> log.info(
                        "Updated Member of the Week role | guildId={} | winner={}",
                        guildId,
                        selectedWinner == null ? "none" : selectedWinner.candidateId()));
    }

    private Mono<Void> removePreviousWinnerRole(
            String guildId,
            discord4j.core.object.entity.Guild guild,
            Snowflake roleId,
            String previousWinnerId,
            String selectedWinnerId) {
        boolean previousKnown =
                previousWinnerId != null && !previousWinnerId.isBlank() && !previousWinnerId.equals(selectedWinnerId);
        if (previousKnown) {
            return guild.getMemberById(Snowflake.of(previousWinnerId))
                    .flatMap(member -> member.removeRole(roleId))
                    .onErrorResume(error -> {
                        log.warn("Could not remove Member of the Week role from previous winner {}", previousWinnerId);
                        return Mono.empty();
                    })
                    .then();
        }
        if (previousWinnerId != null && previousWinnerId.equals(selectedWinnerId)) {
            // Same winner again: nothing to remove.
            return Mono.empty();
        }
        // Legacy path: no recorded previous winner, scan holders. This is the expensive fallback.
        log.debug("No previous winner recorded for guild {}; scanning role holders", guildId);
        return guild.getMembers()
                .filter(member -> member.getRoleIds().contains(roleId))
                .filter(member ->
                        selectedWinnerId == null || !member.getId().asString().equals(selectedWinnerId))
                .flatMap(member -> member.removeRole(roleId))
                .then();
    }
}
