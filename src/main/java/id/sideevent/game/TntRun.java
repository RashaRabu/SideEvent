package id.sideevent.game;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Player;

final class TntRun extends Minigame {
  final Set<Block> floors = new HashSet<>();
  final Map<Block, Long> pending = new HashMap<>();
  boolean classic;

  TntRun(MatchContext match) {
    super(match);
  }

  @Override
  public void start() throws Exception {
    classic = match.str("mode", "classic").equalsIgnoreCase("classic");
    Set<Material> types = new HashSet<>();
    for (String m : match.strings("blocks")) {
      Material t = Material.matchMaterial(m);
      if (t != null) types.add(t);
    }
    List<Block> journal = new ArrayList<>();
    for (Block b : match.arena().special().blocks(match.floorLimit()))
      if (types.contains(b.getType())
          && (!classic || b.getRelative(0, -1, 0).getType() == Material.TNT)) {
        floors.add(b);
        journal.add(b);
        if (classic) {
          if (!match.arena().bounds().contains(b.getRelative(0, -1, 0).getLocation()))
            throw new IllegalArgumentException("TNT layer outside arena bounds");
          journal.add(b.getRelative(0, -1, 0));
        }
      }
    if (floors.isEmpty()) throw new IllegalArgumentException("No configured TNT Run floors");
    match.prepareFloor(journal.stream().distinct().toList());
  }

  @Override
  public void tick() {
    for (Player p : match.players()) {
      Block b = p.getLocation().clone().subtract(0, .15, 0).getBlock();
      if (floors.contains(b) && !b.getType().isAir())
        pending.putIfAbsent(b, match.currentTick() + Math.max(1, match.num("delay-ticks", 8)));
      if (p.getLocation().getY() < match.arena().special().y1() - 2)
        match.eliminate(p.getUniqueId());
    }
    Iterator<Map.Entry<Block, Long>> it = pending.entrySet().iterator();
    while (it.hasNext()) {
      var e = it.next();
      if (match.currentTick() < e.getValue()) continue;
      Block b = e.getKey();
      b.setType(Material.AIR, false);
      if (classic && b.getRelative(0, -1, 0).getType() == Material.TNT)
        b.getRelative(0, -1, 0).setType(Material.AIR, false);
      it.remove();
    }
    if (match.currentTick() % 20 == 0)
      bar("TNT Run", BarColor.RED, match.deadline(), match.deadline() - match.startTick());
  }
}
