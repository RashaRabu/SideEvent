package id.sideevent;

import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.configuration.file.YamlConfiguration;

final class Wins {
  private final File file;
  private YamlConfiguration data;
  private final Map<UUID, Integer> cache = new ConcurrentHashMap<>();

  Wins(File folder) throws IOException {
    file = new File(folder, "wins.yml");
    data = Files.read(file);
    var s = data.getConfigurationSection("wins");
    if (s != null) for (String id : s.getKeys(false)) cache.put(UUID.fromString(id), s.getInt(id));
  }

  int get(UUID id) {
    return cache.getOrDefault(id, 0);
  }

  // One atomic write for the entire result, with a persistent event ID.
  void award(UUID event, Collection<UUID> players) throws IOException {
    if (event.toString().equals(data.getString("last-event"))) return;
    YamlConfiguration next = new YamlConfiguration();
    try {
      next.loadFromString(data.saveToString());
    } catch (org.bukkit.configuration.InvalidConfigurationException e) {
      throw new IOException(e);
    }
    for (UUID id : new HashSet<>(players)) next.set("wins." + id, get(id) + 1);
    next.set("last-event", event.toString());
    Files.write(file, next);
    data = next;
    for (UUID id : new HashSet<>(players)) cache.put(id, data.getInt("wins." + id));
  }
}
