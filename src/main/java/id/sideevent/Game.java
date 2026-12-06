package id.sideevent;

enum Game {
    RED_LIGHT_GREEN_LIGHT("red-light-green-light", "Red Light Green Light"),
    MUSICAL_CHAIRS("musical-chairs", "Musical Chairs"),
    TNT_RUN("tnt-run", "TNT Run"), TNT_TAG("tnt-tag", "TNT Tag"),
    BLOCK_PARTY("block-party", "Block Party");
    final String key, title;
    Game(String key, String title) { this.key = key; this.title = title; }
    static Game parse(String name) {
        String normalized = name.toLowerCase(java.util.Locale.ROOT).replace("-", "").replace("_", "");
        for (Game game : values()) if (game.key.replace("-", "").equals(normalized)) return game;
        throw new IllegalArgumentException("Unknown game: " + name);
    }
}
