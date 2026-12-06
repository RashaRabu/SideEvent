package id.sideevent.game;

import java.util.*;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.*;

final class TntTag extends Minigame {
  final Set<UUID> taggers = new HashSet<>();
  final Map<UUID, Long> transfers = new HashMap<>();
  long end, duration;

  TntTag(MatchContext match) {
    super(match);
  }

  @Override
  public void start() {
    round();
  }

  void mark(UUID id, boolean value) {
    Player p = Bukkit.getPlayer(id);
    if (value) taggers.add(id);
    else taggers.remove(id);
    if (p == null) return;
    p.getInventory().setHelmet(value ? new ItemStack(Material.TNT) : null);
    p.getInventory().setItemInMainHand(value ? new ItemStack(Material.TNT) : null);
    if (value)
      p.addPotionEffect(
          new PotionEffect(
              PotionEffectType.SPEED,
              Integer.MAX_VALUE,
              Math.max(0, Math.min(5, match.num("tagger-speed-level", 2) - 1)),
              false,
              false));
    else p.removePotionEffect(PotionEffectType.SPEED);
  }

  void round() {
    for (UUID u : new ArrayList<>(taggers)) mark(u, false);
    List<UUID> ids = new ArrayList<>(match.remainingPlayers());
    Collections.shuffle(ids, random);
    int count =
        match.str("tagger-mode", "percentage").equalsIgnoreCase("fixed")
            ? match.num("fixed-taggers", 3)
            : (int) Math.ceil(ids.size() * match.decimal("tagger-percentage", 20) / 100);
    count = Math.max(1, Math.min(ids.size() - 1, count));
    for (int i = 0; i < count; i++) mark(ids.get(i), true);
    duration = 20L * Math.max(3, match.num("round-duration", 30));
    end = match.currentTick() + duration;
    transfers.clear();
  }

  @Override
  public boolean hit(Player a, Player b) {
    UUID x = a.getUniqueId(), y = b.getUniqueId();
    if (!taggers.contains(x)
        || taggers.contains(y)
        || !match.remainingPlayers().contains(y)
        || transfers.getOrDefault(x, 0L) > match.currentTick()
        || transfers.getOrDefault(y, 0L) > match.currentTick()) return false;
    mark(x, false);
    mark(y, true);
    long until =
        match.currentTick() + Math.max(1, (match.num("transfer-cooldown-ms", 500) + 49) / 50);
    transfers.put(x, until);
    transfers.put(y, until);
    return true;
  }

  @Override
  public void tick() {
    if (taggers.isEmpty() && match.remainingPlayers().size() > 1) round();
    if (match.currentTick() >= end) {
      for (UUID u : new ArrayList<>(taggers)) {
        Player p = Bukkit.getPlayer(u);
        if (p != null) {
          p.playSound(p.getLocation(), "minecraft:entity.generic.explode", 1, 1);
          p.getWorld().spawnParticle(Particle.EXPLOSION, p.getLocation(), 1);
        }
        match.eliminate(u);
      }
      if (match.remainingPlayers().size() > 1) round();
    }
    if (match.currentTick() % 20 == 0)
      bar("TNT Tag | Taggers: " + taggers.size(), BarColor.RED, end, duration);
  }

  @Override
  public void removed(UUID u) {
    if (taggers.contains(u)) mark(u, false);
  }

  @Override
  public void stop() {
    for (UUID u : new ArrayList<>(taggers)) mark(u, false);
  }
}
