package id.sideevent.game;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class BlockParty extends Minigame {
  final Map<Block, Material> pattern = new LinkedHashMap<>();
  final List<Material> colors = new ArrayList<>();
  List<Block> floor;
  Material target;
  long end, duration;
  boolean dropping, custom;
  int round = 0;

  BlockParty(MatchContext match) {
    super(match);
  }

  @Override
  public void start() throws Exception {
    floor = match.arena().special().blocks(match.floorLimit());
    custom = match.str("floor-mode", "random").equalsIgnoreCase("custom");
    for (String name : match.strings("colors")) {
      Material m = Material.matchMaterial(name);
      if (m != null
          && m.isBlock()
          && m.isSolid()
          && (m.name().endsWith("_CONCRETE")
              || m.name().endsWith("_WOOL")
              || m.name().endsWith("_TERRACOTTA"))) colors.add(m);
    }
    if (colors.size() < 2)
      throw new IllegalArgumentException("At least two safe color materials required");
    if (custom) {
      for (Block b : floor) if (colors.contains(b.getType())) pattern.put(b, b.getType());
      if (new HashSet<>(pattern.values()).size() < 2)
        throw new IllegalArgumentException("Custom floor requires two configured colors");
      floor = new ArrayList<>(pattern.keySet());
    }
    match.prepareFloor(floor);
    next();
  }

  void next() {
    round++;
    dropping = false;
    if (!custom) {
      pattern.clear();
      Map<String, Material> tiles = new HashMap<>();
      int size = Math.max(1, match.num("tile-size", 2));
      for (Block b : floor) {
        String key =
            (b.getX() - match.arena().special().x1()) / size
                + ":"
                + (b.getZ() - match.arena().special().z1()) / size;
        pattern.put(b, tiles.computeIfAbsent(key, k -> colors.get(random.nextInt(colors.size()))));
      }
    }
    for (var e : pattern.entrySet()) e.getKey().setType(e.getValue(), false);
    List<Material> available = new ArrayList<>(new LinkedHashSet<>(pattern.values()));
    target = available.get(random.nextInt(available.size()));
    for (Player p : match.players()) p.getInventory().setItemInMainHand(new ItemStack(target));
    duration =
        Math.max(
            20,
            (long)
                (20
                    * Math.max(
                        match.decimal("minimum-countdown", 2),
                        match.decimal("starting-countdown", 10)
                            - (round - 1) * match.decimal("decrease-per-round", .5))));
    end = match.currentTick() + duration;
    bar(target.name().replace('_', ' '), BarColor.GREEN, end, duration);
  }

  void drop() {
    dropping = true;
    for (Player p : match.players()) {
      Block under = p.getLocation().clone().subtract(0, .15, 0).getBlock();
      if (pattern.get(under) != target) match.eliminate(p.getUniqueId());
    }
    for (var e : pattern.entrySet())
      if (e.getValue() != target) e.getKey().setType(Material.AIR, false);
    duration = 20L * Math.max(1, match.num("round-break", 3));
    end = match.currentTick() + duration;
  }

  @Override
  public void tick() {
    if (match.currentTick() >= end) {
      if (dropping) next();
      else drop();
    }
    if (match.currentTick() % 20 == 0)
      bar(
          dropping ? "Next round" : target.name().replace('_', ' '),
          dropping ? BarColor.RED : BarColor.GREEN,
          end,
          duration);
  }
}
