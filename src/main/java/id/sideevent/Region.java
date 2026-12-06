package id.sideevent;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;

public record Region(String world, int x1, int y1, int z1, int x2, int y2, int z2) {
  static Region of(Location a, Location b) {
    if (a.getWorld() == null || !Objects.equals(a.getWorld(), b.getWorld()))
      throw new IllegalArgumentException("Positions must share a world");
    return new Region(
        a.getWorld().getName(),
        Math.min(a.getBlockX(), b.getBlockX()),
        Math.min(a.getBlockY(), b.getBlockY()),
        Math.min(a.getBlockZ(), b.getBlockZ()),
        Math.max(a.getBlockX(), b.getBlockX()),
        Math.max(a.getBlockY(), b.getBlockY()),
        Math.max(a.getBlockZ(), b.getBlockZ()));
  }

  public boolean contains(Location l) {
    return l != null
        && l.getWorld() != null
        && world.equals(l.getWorld().getName())
        && l.getBlockX() >= x1
        && l.getBlockX() <= x2
        && l.getBlockY() >= y1
        && l.getBlockY() <= y2
        && l.getBlockZ() >= z1
        && l.getBlockZ() <= z2;
  }

  boolean containsRegion(Region r) {
    return r != null
        && world.equals(r.world)
        && r.x1 >= x1
        && r.y1 >= y1
        && r.z1 >= z1
        && r.x2 <= x2
        && r.y2 <= y2
        && r.z2 <= z2;
  }

  boolean intersects(Region r) {
    return r != null
        && world.equals(r.world)
        && x1 <= r.x2
        && x2 >= r.x1
        && y1 <= r.y2
        && y2 >= r.y1
        && z1 <= r.z2
        && z2 >= r.z1;
  }

  long volume() {
    return ((long) x2 - x1 + 1) * ((long) y2 - y1 + 1) * ((long) z2 - z1 + 1);
  }

  public List<Block> blocks(int limit) {
    World w = Bukkit.getWorld(world);
    if (w == null || volume() > limit || y1 < w.getMinHeight() || y2 >= w.getMaxHeight())
      throw new IllegalArgumentException("Region not loaded or exceeds block limit");
    List<Block> list = new ArrayList<>();
    for (int x = x1; x <= x2; x++)
      for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) list.add(w.getBlockAt(x, y, z));
    return list;
  }
}
