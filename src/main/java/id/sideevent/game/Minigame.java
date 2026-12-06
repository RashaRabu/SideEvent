package id.sideevent.game;

import id.sideevent.Game;
import java.util.Random;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Player;
import org.bukkit.entity.Vehicle;

public abstract class Minigame {
  final MatchContext match;
  final Random random = new Random();

  Minigame(MatchContext match) {
    this.match = match;
  }

  public static Minigame create(Game game, MatchContext match) {
    return switch (game) {
      case RED_LIGHT_GREEN_LIGHT -> new RedLight(match);
      case MUSICAL_CHAIRS -> new MusicalChairs(match);
      case TNT_RUN -> new TntRun(match);
      case TNT_TAG -> new TntTag(match);
      case BLOCK_PARTY -> new BlockParty(match);
    };
  }

  public boolean ownsVehicle(UUID id) {
    return false;
  }

  public abstract void start() throws Exception;

  public abstract void tick();

  public void move(Player p, Location from, Location to) {}

  public void removed(UUID id) {}

  public void stop() {}

  public boolean hit(Player a, Player b) {
    return false;
  }

  public boolean enter(Player p, Vehicle v) {
    return false;
  }

  public boolean exit(Player p, Vehicle v) {
    return true;
  }

  int range(String min, String max, int a, int b) {
    int lo = Math.max(1, match.num(min, a)), hi = Math.max(lo, match.num(max, b));
    return lo + random.nextInt(hi - lo + 1);
  }

  void bar(String msg, BarColor c, long end, long duration) {
    match.setBar(
        msg + " | " + match.seconds(end) + "s | Alive: " + match.remainingPlayers().size(),
        c,
        (double) (end - match.currentTick()) / Math.max(1, duration));
  }
}
