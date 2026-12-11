package dev.asyncluna.zenith.discord.feature.overwatch.herostats;

import dev.asyncluna.zenith.core.integration.overfastapi.OverfastApiQueryParam;

/** Interactive state for a /hero_stats message. Mutable selection is safely published across Reactor threads. */
public class HeroStatsSession {

    private final String userId;
    private final OverfastApiQueryParam.Platform platform;
    private final String gamemode;
    private final OverfastApiQueryParam.Region region;
    private final OverfastApiQueryParam.Role role;
    private final String map;
    private final OverfastApiQueryParam.CompetitiveDivision competitiveDivision;
    private final OverfastApiQueryParam.OrderBy orderBy;

    private volatile String selectedHeroKey;

    public HeroStatsSession(
            String userId,
            OverfastApiQueryParam.Platform platform,
            String gamemode,
            OverfastApiQueryParam.Region region,
            OverfastApiQueryParam.Role role,
            String map,
            OverfastApiQueryParam.CompetitiveDivision competitiveDivision,
            OverfastApiQueryParam.OrderBy orderBy) {
        this.userId = userId;
        this.platform = platform;
        this.gamemode = gamemode;
        this.region = region;
        this.role = role;
        this.map = map;
        this.competitiveDivision = competitiveDivision;
        this.orderBy = orderBy;
    }

    public String userId() {
        return userId;
    }

    public OverfastApiQueryParam.Platform platform() {
        return platform;
    }

    public String gamemode() {
        return gamemode;
    }

    public OverfastApiQueryParam.Region region() {
        return region;
    }

    public OverfastApiQueryParam.Role role() {
        return role;
    }

    public String map() {
        return map;
    }

    public OverfastApiQueryParam.CompetitiveDivision competitiveDivision() {
        return competitiveDivision;
    }

    public OverfastApiQueryParam.OrderBy orderBy() {
        return orderBy;
    }

    public String getSelectedHeroKey() {
        return selectedHeroKey;
    }

    public void setSelectedHeroKey(String selectedHeroKey) {
        this.selectedHeroKey = selectedHeroKey;
    }
}
