package id.sideevent.game;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.*;

final class MusicalChairs extends Minigame {
  enum Phase {
    MUSIC,
    SEATING,
    BREAK
  }

  Phase phase;
  long end, duration;
  String music;
  final List<Location> spots = new ArrayList<>();
  final Map<UUID, Minecart> carts = new LinkedHashMap<>();
  private final Map<UUID, Long> currentSeatOrder = new HashMap<>();
  private List<Location> fallbackSpots;
  boolean removing;
  private final Map<UUID, Long> seatOrder = new HashMap<>();

  MusicalChairs(MatchContext match) {
    super(match);
  }

  @Override
  public void start() {
    for (Block b : match.arena().special().blocks(match.floorLimit())) {
      Location l = b.getLocation().add(.5, 0, .5);
      if (b.isPassable()
          && b.getRelative(0, 1, 0).isPassable()
          && b.getRelative(0, -1, 0).getType().isSolid()) spots.add(l);
    }
    int count = chairCount();
    fallbackSpots = spacedSpots(spots, count);
    if (fallbackSpots.size() < count) {
      fallbackSpots = selectSpots(count);
    }
    if (fallbackSpots.size() < count) {
      throw new IllegalArgumentException("Chair region has too few safe positions");
    }
    music = match.str("music", "minecraft:music_disc.cat");
    music();
  }

  int chairCount() {
    int n = match.remainingPlayers().size();
    double survive =
        1 - Math.max(1, Math.min(99, match.decimal("elimination-percentage", 50))) / 100;
    return Math.max(1, Math.min(n - 1, (int) Math.floor(n * survive)));
  }

  List<Location> selectSpots(int count) {
    List<Location> pool = new ArrayList<>(spots);
    Collections.shuffle(pool, random);
    return spacedSpots(pool, count);
  }

  private List<Location> spacedSpots(List<Location> pool, int count) {
    List<Location> out = new ArrayList<>();
    double d = Math.max(1, match.decimal("chair-distance", 2));
    for (Location loc : pool) {
      if (out.stream().allMatch(other -> other.distanceSquared(loc) >= d * d)) out.add(loc);
      if (out.size() == count) break;
    }
    return out;
  }

  void music() {
    clear();
    phase = Phase.MUSIC;
    duration = 20L * range("music-min", "music-max", 5, 15);
    end = match.currentTick() + duration;
    match.sound(music);
    bar("Music playing", BarColor.GREEN, end, duration);
  }

  void seat() {
    for (Player p : match.players()) p.stopSound(music);
    phase = Phase.SEATING;
    duration = 20L * Math.max(1, match.num("seating-time", 5));
    end = match.currentTick() + duration;
    int count = chairCount();
    List<Location> selected = selectSpots(count);
    if (selected.size() < count) {
      selected = fallbackSpots.subList(0, count);
    }
    for (Location l : selected) {
      Minecart cart = l.getWorld().spawn(l, Minecart.class);
      cart.setGravity(false);
      cart.setPersistent(false);
      cart.setInvulnerable(true);
      cart.setMaxSpeed(0);
      cart.addScoreboardTag("sideevent-cart");
      carts.put(cart.getUniqueId(), cart);
    }
    bar("Find a minecart!", BarColor.RED, end, duration);
  }

  void resolve() {
    Set<UUID> safe = new HashSet<>();
    for (Player player : match.players()) {
      Vehicle vehicle = player.getVehicle() instanceof Vehicle current ? current : null;
      if (vehicle != null && ownsVehicle(vehicle.getUniqueId())) {
        UUID id = player.getUniqueId();
        safe.add(id);
        seatOrder.put(id, currentSeatOrder.getOrDefault(id, Long.MAX_VALUE));
      }
    }
    clear();
    List<UUID> losers = new ArrayList<>(match.remainingPlayers());
    losers.removeAll(safe);
    losers.sort(
        Comparator.comparingLong((UUID u) -> seatOrder.getOrDefault(u, Long.MAX_VALUE)).reversed());
    for (UUID id : losers) match.eliminate(id);
    phase = Phase.BREAK;
    duration = 20L * Math.max(1, match.num("round-break", 3));
    end = match.currentTick() + duration;
  }

  @Override
  public void tick() {
    if (match.currentTick() >= end) {
      switch (phase) {
        case MUSIC -> seat();
        case SEATING -> resolve();
        case BREAK -> music();
      }
    }
    if (match.currentTick() % 20 == 0)
      bar(
          switch (phase) {
            case MUSIC -> "Music playing";
            case SEATING -> "Find a minecart!";
            case BREAK -> "Next round";
          },
          phase == Phase.SEATING ? BarColor.RED : BarColor.GREEN,
          end,
          duration);
  }

  @Override
  public boolean enter(Player p, Vehicle v) {
    if (phase != Phase.SEATING || !ownsVehicle(v.getUniqueId()) || !v.getPassengers().isEmpty()) {
      return false;
    }
    currentSeatOrder.put(p.getUniqueId(), System.nanoTime());
    return true;
  }

  @Override
  public boolean exit(Player p, Vehicle v) {
    return removing || phase != Phase.SEATING || !ownsVehicle(v.getUniqueId());
  }

  @Override
  public void removed(UUID playerId) {
    currentSeatOrder.remove(playerId);
    Player player = Bukkit.getPlayer(playerId);
    if (player != null && phase == Phase.MUSIC) {
      player.stopSound(music);
    }
  }

  private void clear() {
    removing = true;
    try {
      for (Minecart cart : carts.values()) {
        cart.eject();
        cart.remove();
      }
    } finally {
      carts.clear();
      currentSeatOrder.clear();
      removing = false;
    }
  }

  @Override
  public void stop() {
    for (Player p : match.players()) if (music != null) p.stopSound(music);
    clear();
  }

  @Override
  public boolean ownsVehicle(UUID id) {
    return carts.containsKey(id);
  }
}
