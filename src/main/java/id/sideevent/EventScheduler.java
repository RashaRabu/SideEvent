package id.sideevent;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

final class EventScheduler {
  private static final String PREFIX = "scheduler.";
  private static final DateTimeFormatter HOURS_AND_MINUTES = DateTimeFormatter.ofPattern("HH:mm");

  private final SideEvent plugin;
  private BukkitTask task;
  private Instant nextInterval;
  private LocalDateTime lastMinute;

  EventScheduler(SideEvent plugin) {
    this.plugin = plugin;
  }

  void start() {
    var config = plugin.getConfig();
    if (!config.getBoolean(PREFIX + "enabled")) {
      stop();
      return;
    }

    ZoneId zone = ZoneId.of(config.getString(PREFIX + "timezone", "Asia/Jakarta"));
    stop();
    nextInterval = nextIntervalAfter(Instant.now());
    task = Bukkit.getScheduler().runTaskTimer(plugin, () -> check(zone), 20, 20);
  }

  void stop() {
    if (task != null) {
      task.cancel();
      task = null;
    }
  }

  private Instant nextIntervalAfter(Instant time) {
    return time.plus(
        Math.max(1, plugin.getConfig().getInt(PREFIX + "interval.minutes", 60)),
        ChronoUnit.MINUTES);
  }

  private boolean intervalDue(Instant now) {
    if (!plugin.getConfig().getBoolean(PREFIX + "interval.enabled") || now.isBefore(nextInterval)) {
      return false;
    }
    nextInterval = nextIntervalAfter(now);
    return true;
  }

  private boolean scheduledTimeDue(Instant now, ZoneId zone) {
    if (!plugin.getConfig().getBoolean(PREFIX + "scheduled.enabled")) {
      return false;
    }
    LocalDateTime minute = LocalDateTime.ofInstant(now, zone).truncatedTo(ChronoUnit.MINUTES);
    if (minute.equals(lastMinute)
        || !plugin
            .getConfig()
            .getStringList(PREFIX + "scheduled.times")
            .contains(HOURS_AND_MINUTES.format(minute))) {
      return false;
    }
    lastMinute = minute;
    return true;
  }

  private void check(ZoneId zone) {
    Instant now = Instant.now();
    boolean intervalDue = intervalDue(now);
    boolean scheduledTimeDue = scheduledTimeDue(now, zone);
    var config = plugin.getConfig();
    if ((!intervalDue && !scheduledTimeDue)
        || plugin.active != null
        || Bukkit.getOnlinePlayers().size()
            < config.getInt(PREFIX + "minimum-online-players", 10)) {
      return;
    }

    List<Game> games = new ArrayList<>();
    for (Game game : Game.values()) {
      if (config.getBoolean("games." + game.key + ".enabled", true)
          && !plugin.candidates(game).isEmpty()) {
        games.add(game);
      }
    }
    if (games.size() > 1 && config.getBoolean(PREFIX + "prevent-repeat", true)) {
      games.remove(plugin.lastGame);
    }
    if (!games.isEmpty()) {
      try {
        Game game = plugin.choose(games, "games", config.getString(PREFIX + "selection", "random"));
        plugin.start(game, null);
      } catch (Exception ex) {
        plugin.getLogger().warning("Scheduled event skipped: " + ex);
      }
    }
  }
}
