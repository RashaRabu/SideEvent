package id.sideevent;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;

public record Arena(
    Game game,
    String name,
    Region bounds,
    Region special,
    Region spawnRegion,
    Location spawn,
    Location startPoint,
    Location spectator,
    int min,
    int max) {
  static String specialName(Game game) {
    return switch (game) {
      case RED_LIGHT_GREEN_LIGHT -> "finish";
      case MUSICAL_CHAIRS -> "minecart";
      case TNT_RUN, BLOCK_PARTY -> "floor";
      case TNT_TAG -> "special";
    };
  }

  private static Region requiredRegion(ConfigurationSection s, String key, String label) {
    Location first = s.getLocation(key + ".pos1");
    Location second = s.getLocation(key + ".pos2");
    if (first == null)
      throw new IllegalArgumentException(
          "Missing " + label + " pos1: /event region " + label + " then /event setpos1");
    if (second == null)
      throw new IllegalArgumentException(
          "Missing " + label + " pos2: /event region " + label + " then /event setpos2");
    try {
      return Region.of(first, second);
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException(label + ": " + e.getMessage());
    }
  }

  static Arena read(SideEvent plugin, Game game, String name, ConfigurationSection s) {
    if (s == null || !s.getBoolean("enabled", true))
      throw new IllegalArgumentException("Arena missing or disabled");
    Region bounds = requiredRegion(s, "bounds", "bounds");
    String eventWorld = plugin.getConfig().getString("world", "events");
    if (!bounds.world().equals(eventWorld))
      throw new IllegalArgumentException(
          "Bounds world is "
              + bounds.world()
              + ", expected "
              + eventWorld
              + " (config.yml: world)");
    Location spawn = s.getLocation("spawn"),
        spectator = s.getLocation("spectator"),
        start = s.getLocation("start-point");
    if (spawn == null) throw new IllegalArgumentException("Missing spawn point: /event setspawn");
    if (!bounds.contains(spawn))
      throw new IllegalArgumentException("Spawn point is outside arena bounds");
    if (spectator == null)
      throw new IllegalArgumentException("Missing spectator point: /event setspectator");
    if (!bounds.contains(spectator))
      throw new IllegalArgumentException("Spectator point is outside arena bounds");
    Region waiting = s.contains("spawn-region") ? requiredRegion(s, "spawn-region", "spawn") : null;
    if (waiting != null && !bounds.containsRegion(waiting))
      throw new IllegalArgumentException("Spawn region must be inside arena bounds");
    if (waiting != null && !waiting.contains(spawn))
      throw new IllegalArgumentException(
          "Spawn point must be inside spawn region: /event setspawn");
    if (s.contains("start-point") && start == null)
      throw new IllegalArgumentException("Invalid start point: /event setstart");
    if (start != null && !bounds.contains(start))
      throw new IllegalArgumentException("Start point must be inside arena bounds");
    Region special = game == Game.TNT_TAG ? null : requiredRegion(s, "special", specialName(game));
    if (special != null && !bounds.containsRegion(special))
      throw new IllegalArgumentException(specialName(game) + " region must be inside arena bounds");
    if (special != null
        && game != Game.RED_LIGHT_GREEN_LIGHT
        && special.volume() > plugin.floorLimit()) {
      throw new IllegalArgumentException("Special region exceeds max-floor-blocks");
    }
    if (game == Game.RED_LIGHT_GREEN_LIGHT) {
      if (special.contains(spawn) || waiting != null && special.intersects(waiting))
        throw new IllegalArgumentException("Finish must not overlap spawn point or spawn region");
      if (start != null && (special.contains(start) || waiting != null && !waiting.contains(start)))
        throw new IllegalArgumentException(
            "Red Light Green Light start point must be in spawn region (if set), outside finish");
    }
    if (game == Game.TNT_RUN && special.y1() <= bounds.y1())
      throw new IllegalArgumentException("TNT Run needs room below lowest floor inside bounds");
    if (game == Game.BLOCK_PARTY && special.y1() != special.y2())
      throw new IllegalArgumentException("Block Party floor must be one block high");
    if (game == Game.MUSICAL_CHAIRS && special.y1() != special.y2())
      throw new IllegalArgumentException(
          "Minecart region must be one block high (air above floor)");
    // Floor games must begin on the actual playing floor, not a safe waiting platform.
    // Keep legacy behavior for arenas with neither a waiting region nor a start point.
    if ((game == Game.TNT_RUN || game == Game.BLOCK_PARTY) && (waiting != null || start != null)) {
      if (start == null) start = spawn;
      Block under = start.clone().subtract(0, .15, 0).getBlock();
      if (!special.contains(under.getLocation()))
        throw new IllegalArgumentException(
            "Set a start point standing on the playing floor: /event setstart");
      String prefix = "games." + game.key + ".";
      if (game == Game.TNT_RUN) {
        if (!plugin.getConfig().getStringList(prefix + "blocks").stream()
            .anyMatch(n -> Material.matchMaterial(n) == under.getType()))
          throw new IllegalArgumentException(
              "TNT Run start point must stand on a configured floor block");
        if (plugin.getConfig().getString(prefix + "mode", "classic").equalsIgnoreCase("classic")
            && under.getRelative(0, -1, 0).getType() != Material.TNT)
          throw new IllegalArgumentException(
              "Classic TNT Run start point needs TNT below the floor block");
      } else if (plugin
              .getConfig()
              .getString(prefix + "floor-mode", "random")
              .equalsIgnoreCase("custom")
          && !plugin.getConfig().getStringList(prefix + "colors").stream()
              .anyMatch(n -> Material.matchMaterial(n) == under.getType())) {
        throw new IllegalArgumentException(
            "Custom Block Party start point must stand on a configured color block");
      }
    }
    int min = s.getInt("min-players", plugin.number(game, "min-players", 4)),
        max = s.getInt("max-players", plugin.number(game, "max-players", 32));
    if (min < 2 || max < min || max > 500)
      throw new IllegalArgumentException("Invalid min/max players (2..500, min <= max)");
    return new Arena(game, name, bounds, special, waiting, spawn, start, spectator, min, max);
  }
}
