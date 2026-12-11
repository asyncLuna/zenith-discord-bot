package dev.asyncluna.zenith.discord.feature.overwatch.maps;

/** Interactive state for a /map message. Mutable selection is safely published across Reactor threads. */
public class MapSession {

    private final String userId;
    private final String gamemode;

    private volatile String selectedMapKey;

    public MapSession(String userId, String gamemode) {
        this.userId = userId;
        this.gamemode = gamemode;
    }

    public String userId() {
        return userId;
    }

    public String gamemode() {
        return gamemode;
    }

    public String getSelectedMapKey() {
        return selectedMapKey;
    }

    public void setSelectedMapKey(String selectedMapKey) {
        this.selectedMapKey = selectedMapKey;
    }
}
