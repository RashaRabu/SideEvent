package id.sideevent;

import java.io.*;
import java.time.*;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.plugin.java.JavaPlugin;

public final class SideEvent extends JavaPlugin {
  YamlConfiguration arenas, rewardConfig, messages;
  PlayerStore store;
  ArenaJournal journal;
  Wins wins;
  RewardStore rewards;
  EventSession active;
  final Set<UUID> internalTeleport = new HashSet<>();
  final Map<String, Integer> rotations = new HashMap<>();
  Game lastGame;
  private final EventScheduler scheduler = new EventScheduler(this);

  @Override
  public void onEnable() {
    try {
      saveDefaultConfig();
      for (String f : List.of("arenas.yml", "rewards.yml", "messages.yml"))
        if (!new File(getDataFolder(), f).exists()) saveResource(f, false);
      loadFiles();
      store = new PlayerStore(this);
      journal = new ArenaJournal(this);
      wins = new Wins(getDataFolder());
      rewards = new RewardStore(this);
      ArenaSetup setup = new ArenaSetup(this);
      EventCommand eventCommand = new EventCommand(this, setup);
      var command = Objects.requireNonNull(getCommand("event"));
      command.setExecutor(eventCommand);
      command.setTabCompleter(eventCommand);
      getServer().getPluginManager().registerEvents(new Protection(this), this);
      getServer().getPluginManager().registerEvents(setup, this);
      getServer().getPluginManager().registerEvents(setup.menus, this);
      if (!journal.recover())
        getLogger().severe("Arena recovery pending. Load world and run /event recover.");
      if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
        try {
          if (!new WinExpansion(this).register())
            getLogger().warning("Placeholder identifier event already registered");
        } catch (LinkageError e) {
          getLogger().warning("PlaceholderAPI incompatible: " + e);
        }
      }
      for (Player p : Bukkit.getOnlinePlayers()) recover(p);
      startScheduler();
    } catch (Exception e) {
      getLogger().severe("Initialization failed: " + e);
      getServer().getPluginManager().disablePlugin(this);
    }
  }

  @Override
  public void onDisable() {
    scheduler.stop();
    if (active != null) active.end(false);
  }

  void loadFiles() throws IOException {
    arenas = Files.read(new File(getDataFolder(), "arenas.yml"));
    rewardConfig = Files.read(new File(getDataFolder(), "rewards.yml"));
    messages = Files.read(new File(getDataFolder(), "messages.yml"));
  }

  void saveArenas() throws IOException {
    Files.write(new File(getDataFolder(), "arenas.yml"), arenas);
  }

  void saveRewards() throws IOException {
    Files.write(new File(getDataFolder(), "rewards.yml"), rewardConfig);
  }

  int number(Game g, String key, int fallback) {
    return getConfig().getInt("games." + g.key + "." + key, fallback);
  }

  int floorLimit() {
    return Math.max(1, Math.min(32768, getConfig().getInt("max-floor-blocks", 8192)));
  }

  boolean protectedPlayer(Player p) {
    return store != null
        && (store.pending(p.getUniqueId()) || active != null && active.contains(p.getUniqueId()));
  }

  boolean playing(Player p) {
    return active != null && active.isPlaying(p);
  }

  boolean teleport(Player p, Location loc) {
    UUID u = p.getUniqueId();
    internalTeleport.add(u);
    try {
      return p.teleport(loc, PlayerTeleportEvent.TeleportCause.PLUGIN);
    } finally {
      internalTeleport.remove(u);
    }
  }

  void lock(Player p) {
    p.kickPlayer("SideEvent recovery pending. Contact admin before playing.");
  }

  void recover(Player p) {
    if (active != null && active.contains(p.getUniqueId())) return;
    if (!store.restore(p)) {
      lock(p);
      return;
    }
    rewards.deliver(p);
  }

  void announce(EventSession e, int seconds) {
    for (String line : messages.getStringList("announcement")) {
      String rendered =
          line.replace("{game}", e.game.title)
              .replace("{players}", String.valueOf(e.joined.size()))
              .replace("{max}", String.valueOf(e.arena.max()))
              .replace("{seconds}", String.valueOf(seconds));
      Component c = MiniMessage.miniMessage().deserialize(rendered);
      if (line.contains("/event join")) c = c.clickEvent(ClickEvent.runCommand("/event join"));
      for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage(c);
      Bukkit.getConsoleSender().sendMessage(c);
    }
  }

  List<Arena> candidates(Game g) {
    List<Arena> out = new ArrayList<>();
    var s = arenas.getConfigurationSection("arenas." + g.key);
    if (s != null)
      for (String name : s.getKeys(false))
        try {
          out.add(Arena.read(this, g, name, s.getConfigurationSection(name)));
        } catch (IllegalArgumentException ignored) {
        }
    return out;
  }

  void start(Game g, String name) {
    if (active != null) throw new IllegalArgumentException("An event is already active");
    if (journal.pending())
      throw new IllegalArgumentException("Arena recovery pending: /event recover");
    if (!getConfig().getBoolean("games." + g.key + ".enabled", true))
      throw new IllegalArgumentException("Game disabled");
    Arena arena;
    if (name != null)
      arena =
          Arena.read(this, g, name, arenas.getConfigurationSection("arenas." + g.key + "." + name));
    else {
      List<Arena> list = candidates(g);
      if (list.isEmpty()) throw new IllegalArgumentException("No valid arena for " + g.title);
      arena =
          choose(
              list,
              "arena-" + g.key,
              getConfig().getString("games." + g.key + ".arena-selection", "random"));
    }
    active = new EventSession(this, arena);
    lastGame = g;
    try {
      active.open();
    } catch (RuntimeException e) {
      active.end(false);
      throw e;
    }
  }

  <T> T choose(List<T> options, String key, String mode) {
    if (!mode.equalsIgnoreCase("rotation"))
      return options.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(options.size()));
    int index = rotations.getOrDefault(key, 0);
    rotations.put(key, index + 1);
    return options.get(Math.floorMod(index, options.size()));
  }

  void startScheduler() {
    scheduler.start();
  }
}
