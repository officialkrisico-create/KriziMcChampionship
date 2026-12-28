package nl.kmc.kmccore.teams;

/** Where a player stands right now, for the menus and lists. The text is {@code teams.status.<name>} in the language files. */
public enum PlayerStatus {
    PLAYING("&a"), OUT("&c"), LOBBY("&e"), OFFLINE("&8"), REGISTERED("&b"), NO_TEAM("&7");

    private final String color;

    PlayerStatus(String color) { this.color = color; }

    public String color() { return color; }

    public String key() { return "teams.status." + name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'); }

    /**
     * @param inGame a game is being played
     * @param out    he is a ghost: out of that game
     */
    public static PlayerStatus of(boolean online, boolean hasTeam, boolean registered, boolean inGame, boolean out) {
        if (!hasTeam) return registered ? REGISTERED : online ? NO_TEAM : OFFLINE;
        if (!online) return OFFLINE;
        if (!inGame) return LOBBY;
        return out ? OUT : PLAYING;
    }
}
