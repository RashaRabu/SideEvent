package id.sideevent.game;

import java.util.*;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Player;

final class RedLight extends Minigame {
  boolean red;
  long phase, duration, grace;
  final Map<UUID, Location> anchors = new HashMap<>();

  RedLight(MatchContext match) {
    super(match);
  }

  @Override
  public void start() {
    green();
  }

  void green() {
    red = false;
    duration = 20L * range("green-min", "green-max", 3, 7);
    phase = match.currentTick() + duration;
    anchors.clear();
    match.sound(match.str("green-sound", "minecraft:block.note_block.pling"));
    bar("GREEN LIGHT - RUN", BarColor.GREEN, phase, duration);
  }

  void red() {
    red = true;
    duration = 20L * range("red-min", "red-max", 2, 5);
    phase = match.currentTick() + duration;
    grace = match.currentTick() + (Math.max(0, match.num("grace-ms", 350)) + 49) / 50;
    anchors.clear();
    match.sound(match.str("red-sound", "minecraft:block.note_block.bass"));
    bar("RED LIGHT - STOP", BarColor.RED, phase, duration);
  }

  @Override
  public void tick() {
    if (match.currentTick() >= phase) {
      if (red) green();
      else red();
    }
    if (red && match.currentTick() >= grace)
      for (Player p : match.players()) anchors.putIfAbsent(p.getUniqueId(), p.getLocation());
    if (match.currentTick() % 20 == 0)
      bar(
          red ? "RED LIGHT - STOP" : "GREEN LIGHT - RUN",
          red ? BarColor.RED : BarColor.GREEN,
          phase,
          duration);
  }

  @Override
  public void move(Player p, Location from, Location to) {
    if (red && match.currentTick() >= grace) {
      Location anchor = anchors.computeIfAbsent(p.getUniqueId(), u -> from.clone());
      double tolerance = Math.max(0.01, match.decimal("tolerance", 0.12));
      if (anchor.distanceSquared(to) > tolerance * tolerance) {
        match.eliminate(p.getUniqueId());
        return;
      }
    }
    if (match.arena().special().contains(to)) match.finishCourse(p);
  }
}
