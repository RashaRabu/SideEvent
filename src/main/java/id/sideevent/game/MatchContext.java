package id.sideevent.game;

import id.sideevent.Arena;
import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.block.Block;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Player;

/** The session operations available to a minigame on the server thread. */
public interface MatchContext {
  Arena arena();

  long currentTick();

  long startTick();

  long deadline();

  int seconds(long end);

  Set<UUID> remainingPlayers();

  List<Player> players();

  int num(String key, int fallback);

  double decimal(String key, double fallback);

  String str(String key, String fallback);

  List<String> strings(String key);

  int floorLimit();

  void prepareFloor(Collection<Block> blocks) throws IOException;

  void setBar(String text, BarColor color, double progress);

  void sound(String key);

  void eliminate(UUID playerId);

  void finishCourse(Player player);
}
