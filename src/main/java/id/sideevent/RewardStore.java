package id.sideevent;

import java.io.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

final class RewardStore {
  final SideEvent plugin;
  final File file;
  YamlConfiguration data;

  RewardStore(SideEvent p) throws IOException {
    plugin = p;
    file = new File(p.getDataFolder(), "pending-rewards.yml");
    data = Files.read(file);
  }

  void enqueue(UUID event, UUID player, List<String> commands) throws IOException {
    if (commands.isEmpty()) return;
    String path = player + "." + event;
    if (data.contains(path)) return;
    data.set(path, commands);
    try {
      Files.write(file, data);
    } catch (IOException e) {
      data.set(path, null);
      throw e;
    }
  }

  void deliver(Player p) {
    if (plugin.store.pending(p.getUniqueId())) return;
    String root = p.getUniqueId().toString();
    var section = data.getConfigurationSection(root);
    if (section == null) return;
    for (String event : new ArrayList<>(section.getKeys(false))) {
      String path = root + "." + event;
      List<String> commands = data.getStringList(path);
      // Mark each command consumed before dispatch: avoid replay on crash. A crash in
      // the small interval before dispatch may lose that command; inspect server logs.
      while (!commands.isEmpty()) {
        String command = commands.removeFirst();
        data.set(path, commands.isEmpty() ? null : commands);
        try {
          Files.write(file, data);
        } catch (IOException e) {
          data.set(path, new ArrayList<>(commands));
          commands.addFirst(command);
          data.set(path, commands);
          plugin.getLogger().severe("Reward write failed: " + e);
          return;
        }
        String line = command.replace("%player%", p.getName()).replace("%uuid%", root);
        if (line.startsWith("/")) line = line.substring(1);
        try {
          if (!Bukkit.dispatchCommand(Bukkit.getConsoleSender(), line))
            plugin.getLogger().warning("Reward command failed: " + line);
        } catch (Exception e) {
          plugin.getLogger().severe("Reward command error: " + e);
        }
      }
    }
  }
}
