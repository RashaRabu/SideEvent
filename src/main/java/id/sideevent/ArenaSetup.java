package id.sideevent;

import java.util.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

final class ArenaSetup implements Listener {
  private final SideEvent p;
  final SetupMenu menus;
  final NamespacedKey wandKey;
  final Map<UUID, Draft> drafts = new HashMap<>();

  static class Draft {
    final Game game;
    final String name;
    String region = "bounds";

    Draft(Game g, String n) {
      game = g;
      name = n;
    }
  }

  ArenaSetup(SideEvent p) {
    this.p = p;
    wandKey = new NamespacedKey(p, "wand");
    menus = new SetupMenu(p, this);
  }

  static String path(Game g, String n) {
    if (!n.matches("[a-zA-Z0-9_-]{1,40}"))
      throw new IllegalArgumentException("Use a simple arena name");
    return "arenas." + g.key + "." + n;
  }

  Draft draft(Player player) {
    Draft d = drafts.get(player.getUniqueId());
    if (d == null) throw new IllegalArgumentException("Use /event arena edit <game> <name> first");
    return d;
  }

  String path(Draft d) {
    return path(d.game, d.name);
  }

  void idle() {
    if (p.active != null)
      throw new IllegalArgumentException("Stop the current event before editing");
  }

  void select(Player pl, Game g, String n) {
    if (!p.arenas.isConfigurationSection(path(g, n)))
      throw new IllegalArgumentException("Arena not found; create first");
    Draft current = drafts.get(pl.getUniqueId());
    if (current == null || current.game != g || !current.name.equals(n))
      drafts.put(pl.getUniqueId(), new Draft(g, n));
    menus.menu(pl);
  }

  String regionKey(Game game, String name) {
    return switch (name.toLowerCase(Locale.ROOT)) {
      case "bounds" -> "bounds";
      case "spawn", "waiting", "spawn-region" -> "spawn-region";
      case "special" -> {
        if (game == Game.TNT_TAG)
          throw new IllegalArgumentException("TNT Tag does not require a special region");
        yield "special";
      }
      case "finish" -> {
        if (game != Game.RED_LIGHT_GREEN_LIGHT)
          throw new IllegalArgumentException("Finish is for Red Light Green Light");
        yield "special";
      }
      case "minecart", "chairs", "minecart-spawn" -> {
        if (game != Game.MUSICAL_CHAIRS)
          throw new IllegalArgumentException("Minecart region is for Musical Chairs");
        yield "special";
      }
      case "floor", "color-floor" -> {
        if (game != Game.TNT_RUN && game != Game.BLOCK_PARTY)
          throw new IllegalArgumentException("Floor region is for TNT Run or Block Party");
        yield "special";
      }
      default ->
          throw new IllegalArgumentException(
              "Use bounds, spawn" + (game == Game.TNT_TAG ? "" : ", " + Arena.specialName(game)));
    };
  }

  String regionLabel(Draft d) {
    return d.region.equals("spawn-region")
        ? "spawn"
        : d.region.equals("special") ? Arena.specialName(d.game) : d.region;
  }

  String regionState(Draft d, String key) {
    String b = path(d) + "." + key;
    boolean a = p.arenas.contains(b + ".pos1"), z = p.arenas.contains(b + ".pos2");
    return a && z ? "[2/2]" : a ? "[1/2: pos2 missing]" : z ? "[1/2: pos1 missing]" : "[0/2]";
  }

  String pointState(Draft d, String key) {
    return p.arenas.contains(path(d) + "." + key) ? "[SET]" : "[NOT SET]";
  }

  void setupStatus(Player pl) {
    Draft d = draft(pl);
    pl.sendMessage(
        "SideEvent | " + d.game.title + " / " + d.name + " | Selecting: " + regionLabel(d));
    pl.sendMessage(
        "Bounds " + regionState(d, "bounds") + " | Spawn region " + regionState(d, "spawn-region"));
    pl.sendMessage(
        "Spawn point "
            + pointState(d, "spawn")
            + " | Spectator "
            + pointState(d, "spectator")
            + " | Start point "
            + pointState(d, "start-point"));
    if (d.game != Game.TNT_TAG)
      pl.sendMessage(Arena.specialName(d.game) + " region " + regionState(d, "special"));
    if (!p.arenas.contains(path(d) + ".spawn-region"))
      pl.sendMessage("Legacy mode: no spawn region, players frozen before start.");
    try {
      Arena.read(p, d.game, d.name, p.arenas.getConfigurationSection(path(d)));
      pl.sendMessage("Basic arena validation passed.");
    } catch (Exception e) {
      pl.sendMessage("Validation: " + e.getMessage());
    }
  }

  void wand(Player player) {
    ItemStack item = new ItemStack(Material.WOODEN_AXE);
    ItemMeta m = item.getItemMeta();
    m.displayName(
        SetupMenu.styled(SetupMenu.small("SideEvent Selection Wand"), SetupMenu.GOLD, true));
    m.lore(
        List.of(
            SetupMenu.styled("Klik kiri: posisi 1", SetupMenu.GRAY, false),
            SetupMenu.styled("Klik kanan: posisi 2", SetupMenu.GRAY, false),
            SetupMenu.styled("Gunakan /event region untuk memilih area.", SetupMenu.GRAY, false)));
    m.getPersistentDataContainer().set(wandKey, PersistentDataType.BYTE, (byte) 1);
    item.setItemMeta(m);
    if (!player.getInventory().addItem(item).isEmpty()) player.sendMessage("Inventory full");
  }

  void pos(Player pl, int i, Location loc) throws Exception {
    idle();
    Draft d = draft(pl);
    p.arenas.set(path(d) + "." + d.region + ".pos" + i, loc);
    p.saveArenas();
    pl.sendMessage(
        regionLabel(d)
            + " position "
            + i
            + " saved: "
            + loc.getBlockX()
            + ", "
            + loc.getBlockY()
            + ", "
            + loc.getBlockZ());
  }

  @EventHandler(priority = EventPriority.HIGH)
  public void selectWand(PlayerInteractEvent e) {
    ItemStack it = e.getItem();
    if (it == null
        || !it.hasItemMeta()
        || !it.getItemMeta().getPersistentDataContainer().has(wandKey, PersistentDataType.BYTE))
      return;
    if (p.protectedPlayer(e.getPlayer())) {
      e.setCancelled(true);
      return;
    }
    if (e.getClickedBlock() == null || e.getHand() != EquipmentSlot.HAND) return;
    e.setCancelled(true);
    try {
      EventCommand.require(e.getPlayer(), "setup");
      if (e.getAction() == Action.LEFT_CLICK_BLOCK)
        pos(e.getPlayer(), 1, e.getClickedBlock().getLocation());
      else if (e.getAction() == Action.RIGHT_CLICK_BLOCK)
        pos(e.getPlayer(), 2, e.getClickedBlock().getLocation());
    } catch (Exception ex) {
      e.getPlayer().sendMessage(ex.getMessage());
    }
  }
}
