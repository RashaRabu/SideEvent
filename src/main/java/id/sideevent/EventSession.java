package id.sideevent;

import id.sideevent.game.MatchContext;
import id.sideevent.game.Minigame;
import java.io.IOException;
import java.util.*;
import java.util.logging.Level;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.boss.*;
import org.bukkit.entity.*;
import org.bukkit.scheduler.BukkitTask;

final class EventSession implements MatchContext {
  enum State {
    JOINING,
    PLAYING,
    FINISHING
  }

  final SideEvent plugin;
  final Arena arena;
  final Game game;
  final UUID id = UUID.randomUUID();
  final Set<UUID> joined = new LinkedHashSet<>(),
      alive = new LinkedHashSet<>(),
      watchers = new LinkedHashSet<>(),
      forfeited = new HashSet<>(),
      entered = new HashSet<>();
  final List<UUID> eliminated = new ArrayList<>(), finished = new ArrayList<>();
  final BossBar bar = Bukkit.createBossBar("SideEvent", BarColor.YELLOW, BarStyle.SOLID),
      spectatorBar = Bukkit.createBossBar("Spectating", BarColor.WHITE, BarStyle.SOLID);
  State state = State.JOINING;
  BukkitTask task;
  long tick = 0, startTick, deadline;
  int lastAnnounce = -1;
  Minigame mode;

  EventSession(SideEvent p, Arena a) {
    plugin = p;
    arena = a;
    game = a.game();
    deadline = 20L * Math.max(5, p.getConfig().getInt("join-seconds", 60));
  }

  @Override
  public Arena arena() {
    return arena;
  }

  @Override
  public long currentTick() {
    return tick;
  }

  @Override
  public long startTick() {
    return startTick;
  }

  @Override
  public long deadline() {
    return deadline;
  }

  @Override
  public Set<UUID> remainingPlayers() {
    return Collections.unmodifiableSet(alive);
  }

  @Override
  public int floorLimit() {
    return plugin.floorLimit();
  }

  @Override
  public void prepareFloor(Collection<Block> blocks) throws IOException {
    plugin.journal.prepare(blocks);
  }

  @Override
  public int num(String k, int d) {
    return plugin.number(game, k, d);
  }

  @Override
  public double decimal(String k, double d) {
    return plugin.getConfig().getDouble("games." + game.key + "." + k, d);
  }

  @Override
  public String str(String k, String d) {
    return plugin.getConfig().getString("games." + game.key + "." + k, d);
  }

  @Override
  public List<String> strings(String k) {
    return plugin.getConfig().getStringList("games." + game.key + "." + k);
  }

  void open() {
    task =
        Bukkit.getScheduler()
            .runTaskTimer(
                plugin,
                () -> {
                  try {
                    step();
                  } catch (Exception e) {
                    plugin.getLogger().log(Level.SEVERE, "Event aborted", e);
                    end(false);
                  }
                },
                1,
                1);
    announce(seconds(deadline));
  }

  @Override
  public int seconds(long end) {
    return (int) Math.max(0, (end - tick + 19) / 20);
  }

  @Override
  public List<Player> players() {
    List<Player> out = new ArrayList<>();
    for (UUID id : alive) {
      Player p = Bukkit.getPlayer(id);
      if (p != null) out.add(p);
    }
    return out;
  }

  boolean contains(UUID u) {
    return joined.contains(u) || watchers.contains(u);
  }

  boolean isPlaying(Player p) {
    return state == State.PLAYING && alive.contains(p.getUniqueId());
  }

  void announce(int seconds) {
    lastAnnounce = seconds;
    plugin.announce(this, seconds);
  }

  void join(Player p) {
    UUID u = p.getUniqueId();
    if (state != State.JOINING || joined.size() >= arena.max() || entered.contains(u)) {
      p.sendMessage("Event full, closed, or already joined.");
      return;
    }
    if (plugin.store.pending(u) || p.isDead() || p.isInsideVehicle()) {
      p.sendMessage("Cannot join in current state.");
      return;
    }
    try {
      p.closeInventory();
      plugin.store.backup(p);
      joined.add(u);
      entered.add(u);
      PlayerStore.clear(p);
      if (!plugin.teleport(p, arena.spawn())) throw new IllegalStateException("Teleport blocked");
      bar.addPlayer(p);
      p.sendMessage(
          "Joined "
              + game.title
              + ". "
              + (arena.spawnRegion() != null ? "Move freely inside the spawn region. " : "")
              + "/event leave to exit.");
      if (joined.size() >= arena.max()) deadline = tick + 1;
    } catch (Exception e) {
      joined.remove(u);
      entered.remove(u);
      bar.removePlayer(p);
      if (plugin.store.pending(u) && !plugin.store.restore(p)) plugin.lock(p);
      plugin.getLogger().warning("Join failed: " + e);
      p.sendMessage("Join failed. Contact admin if recovery is pending.");
    }
  }

  void step() {
    tick++;
    if (state == State.JOINING) {
      int s = seconds(deadline);
      if (s != lastAnnounce && plugin.getConfig().getIntegerList("reminders").contains(s))
        announce(s);
      if (tick % 20 == 1 || tick >= deadline)
        setBar(
            game.title + " | Starting in " + s + "s | " + joined.size() + "/" + arena.max(),
            BarColor.YELLOW,
            (double) s / Math.max(5, plugin.getConfig().getInt("join-seconds", 60)));
      if (tick >= deadline) begin();
      return;
    }
    if (state != State.PLAYING) return;
    if (alive.isEmpty() || (alive.size() == 1 && game != Game.RED_LIGHT_GREEN_LIGHT)) {
      finish();
      return;
    }
    if (tick >= deadline) {
      alive.clear();
      finish();
      return;
    }
    mode.tick();
    if (state == State.PLAYING
        && (alive.isEmpty() || (alive.size() == 1 && game != Game.RED_LIGHT_GREEN_LIGHT))) finish();
    if (state == State.PLAYING && tick % 20 == 0)
      spectatorBar.setTitle("Spectating | Alive: " + alive.size() + " | /event leave");
  }

  void begin() {
    if (joined.size() < arena.min()) {
      Bukkit.broadcastMessage("[SideEvent] Not enough players; event cancelled.");
      end(false);
      return;
    }
    // Move to the optional gameplay start before enabling game mechanics.
    if (arena.startPoint() != null) {
      for (UUID u : new ArrayList<>(joined)) {
        Player player = Bukkit.getPlayer(u);
        if (player == null || !plugin.teleport(player, arena.startPoint())) {
          Bukkit.broadcastMessage(
              "[SideEvent] Unable to move players to the start point; event cancelled.");
          end(false);
          return;
        }
        player.setFallDistance(0);
      }
    }
    state = State.PLAYING;
    alive.addAll(joined);
    startTick = tick;
    deadline = tick + 20L * Math.max(10, num("duration", 180));
    mode = Minigame.create(game, this);
    try {
      mode.start();
    } catch (Exception ex) {
      plugin.getLogger().severe("Cannot initialize arena: " + ex);
      end(false);
    }
  }

  @Override
  public void setBar(String text, BarColor color, double progress) {
    bar.setTitle(text);
    bar.setColor(color);
    bar.setProgress(Math.max(0, Math.min(1, progress)));
  }

  @Override
  public void sound(String key) {
    for (Player p : players()) p.playSound(p.getLocation(), key, 1, 1);
  }

  void spectate(Player p) {
    if (p == null) return;
    UUID u = p.getUniqueId();
    watchers.add(u);
    p.leaveVehicle();
    p.getInventory().clear();
    p.setGameMode(GameMode.SPECTATOR);
    bar.removePlayer(p);
    spectatorBar.addPlayer(p);
    Bukkit.getScheduler()
        .runTask(
            plugin,
            () -> {
              if (plugin.active == this
                  && watchers.contains(u)
                  && p.isOnline()
                  && !plugin.teleport(p, arena.spectator())) leave(p, false);
            });
  }

  @Override
  public void eliminate(UUID u) {
    if (!alive.remove(u)) return;
    eliminated.add(u);
    if (mode != null) mode.removed(u);
    Player p = Bukkit.getPlayer(u);
    if (p != null) spectate(p);
  }

  @Override
  public void finishCourse(Player p) {
    UUID u = p.getUniqueId();
    if (!alive.remove(u)) return;
    finished.add(u);
    spectate(p);
  }

  void leave(Player p, boolean disconnect) {
    UUID u = p.getUniqueId();
    if (!contains(u)) return;
    if (alive.remove(u)) {
      forfeited.add(u);
      if (mode != null) mode.removed(u);
    }
    joined.remove(u);
    watchers.remove(u);
    bar.removePlayer(p);
    spectatorBar.removePlayer(p);
    p.leaveVehicle();
    if (!disconnect) {
      if (plugin.store.restore(p)) plugin.rewards.deliver(p);
      else plugin.lock(p);
      p.sendMessage("Left event.");
    }
  }

  void finish() {
    if (state != State.PLAYING) return;
    if (finished.isEmpty() && alive.isEmpty()) {
      end(false);
      return;
    }
    List<UUID> ranking = new ArrayList<>(finished);
    ranking.addAll(alive);
    List<UUID> reverse = new ArrayList<>(eliminated);
    Collections.reverse(reverse);
    if (game != Game.RED_LIGHT_GREEN_LIGHT) ranking.addAll(reverse);
    ranking.removeIf(forfeited::contains);
    end(true, ranking);
  }

  void end(boolean success) {
    end(success, List.of());
  }

  void end(boolean success, List<UUID> ranking) {
    if (state == State.FINISHING) return;
    state = State.FINISHING;
    if (task != null) task.cancel();
    try {
      if (mode != null) mode.stop();
    } catch (Exception e) {
      plugin.getLogger().warning("Minigame cleanup failed: " + e);
    }
    bar.removeAll();
    spectatorBar.removeAll();
    if (!plugin.journal.recover())
      plugin.getLogger().severe("Arena recovery pending; next event blocked");
    Set<UUID> participants = new LinkedHashSet<>(joined);
    participants.addAll(watchers);
    joined.clear();
    watchers.clear();
    alive.clear();
    for (UUID u : participants) {
      Player p = Bukkit.getPlayer(u);
      if (p != null) {
        if (!plugin.store.restore(p)) plugin.lock(p);
      }
    }
    if (success) {
      try {
        Set<UUID> qualified = new HashSet<>();
        int rank = 0;
        for (UUID u : ranking) {
          rank++;
          String path = game.key + "." + rank;
          if (!plugin.rewardConfig.contains(path)) continue;
          qualified.add(u);
          plugin.rewards.enqueue(id, u, plugin.rewardConfig.getStringList(path));
          OfflinePlayer op = Bukkit.getOfflinePlayer(u);
          Bukkit.broadcastMessage(
              "[SideEvent] #" + rank + " " + (op.getName() == null ? u : op.getName()));
        }
        plugin.wins.award(id, qualified);
        for (UUID u : qualified) {
          Player p = Bukkit.getPlayer(u);
          if (p != null) plugin.rewards.deliver(p);
        }
      } catch (Exception e) {
        plugin.getLogger().severe("Result persistence failed: " + e);
      }
    }
    plugin.active = null;
  }
}
