package id.sideevent;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.event.vehicle.*;
import org.bukkit.event.world.*;

final class Protection implements Listener {
  final SideEvent p;

  Protection(SideEvent p) {
    this.p = p;
  }

  boolean guarded(Player player) {
    return p.protectedPlayer(player);
  }

  boolean eventWorld(World w) {
    return w != null && w.getName().equals(p.getConfig().getString("world", "events"));
  }

  boolean cart(Entity e) {
    return e.getScoreboardTags().contains("sideevent-cart");
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void command(PlayerCommandPreprocessEvent e) {
    if (guarded(e.getPlayer()) && !e.getMessage().trim().equalsIgnoreCase("/event leave")) {
      e.setCancelled(true);
      e.getPlayer().sendMessage("Only /event leave is allowed during events.");
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void teleport(PlayerTeleportEvent e) {
    if (guarded(e.getPlayer()) && !p.internalTeleport.contains(e.getPlayer().getUniqueId()))
      e.setCancelled(true);
    else if (p.active != null
        && e.getTo() != null
        && p.active.arena.bounds().contains(e.getTo())
        && !p.active.contains(e.getPlayer().getUniqueId())
        && !e.getPlayer().hasPermission("sideevent.setup")
        && !p.internalTeleport.contains(e.getPlayer().getUniqueId())) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void move(PlayerMoveEvent e) {
    Player player = e.getPlayer();
    if (e instanceof PlayerTeleportEvent || e.getTo() == null) return;
    Location from = e.getFrom(), to = e.getTo();
    if (from.getWorld() == to.getWorld()
        && from.getX() == to.getX()
        && from.getY() == to.getY()
        && from.getZ() == to.getZ()) return;
    EventSession s = p.active;
    if (!guarded(player)) {
      if (s != null && s.arena.bounds().contains(to) && !player.hasPermission("sideevent.setup"))
        e.setCancelled(true);
      return;
    }
    if (s == null || !s.contains(player.getUniqueId())) {
      e.setCancelled(true);
      return;
    }
    if (s.state == EventSession.State.JOINING) {
      Region waiting = s.arena.spawnRegion();
      if (waiting == null || !waiting.contains(to)) e.setCancelled(true);
      return;
    }
    if (!s.arena.bounds().contains(to)) {
      e.setCancelled(true);
      if (s.isPlaying(player)) s.eliminate(player.getUniqueId());
      return;
    }
    if (s.isPlaying(player)) {
      s.mode.move(player, from, to);
      if (!s.isPlaying(player)) e.setCancelled(true);
    }
  }

  @EventHandler
  public void join(PlayerJoinEvent e) {
    p.recover(e.getPlayer());
  }

  @EventHandler
  public void quit(PlayerQuitEvent e) {
    if (p.active != null) p.active.leave(e.getPlayer(), true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void drop(PlayerDropItemEvent e) {
    if (guarded(e.getPlayer())) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void pickup(EntityPickupItemEvent e) {
    if (e.getEntity() instanceof Player player && guarded(player)) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void inv(InventoryClickEvent e) {
    if (e.getWhoClicked() instanceof Player player && guarded(player)) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void drag(InventoryDragEvent e) {
    if (e.getWhoClicked() instanceof Player player && guarded(player)) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void open(InventoryOpenEvent e) {
    if (e.getPlayer() instanceof Player player && guarded(player)) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void swap(PlayerSwapHandItemsEvent e) {
    if (guarded(e.getPlayer())) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void held(PlayerItemHeldEvent e) {
    if (guarded(e.getPlayer())) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void interact(PlayerInteractEvent e) {
    if (guarded(e.getPlayer())) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void interactEntity(PlayerInteractEntityEvent e) {
    if (guarded(e.getPlayer()) && !(p.playing(e.getPlayer()) && cart(e.getRightClicked())))
      e.setCancelled(true);
    else if (cart(e.getRightClicked()) && !p.playing(e.getPlayer())) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void armor(PlayerArmorStandManipulateEvent e) {
    if (guarded(e.getPlayer())) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void consume(PlayerItemConsumeEvent e) {
    if (guarded(e.getPlayer())) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void place(BlockPlaceEvent e) {
    if (guarded(e.getPlayer())
        || eventWorld(e.getBlock().getWorld())
            && (!e.getPlayer().hasPermission("sideevent.setup") || p.active != null))
      e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void breakBlock(BlockBreakEvent e) {
    if (guarded(e.getPlayer())
        || eventWorld(e.getBlock().getWorld())
            && (!e.getPlayer().hasPermission("sideevent.setup") || p.active != null))
      e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void food(FoodLevelChangeEvent e) {
    if (e.getEntity() instanceof Player player && guarded(player)) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void damage(EntityDamageEvent e) {
    if (cart(e.getEntity())) {
      e.setCancelled(true);
      return;
    }
    if (e instanceof EntityDamageByEntityEvent) {
      if (e.getEntity() instanceof Player victim
          && guarded(victim)
          && !(((EntityDamageByEntityEvent) e).getDamager() instanceof Player))
        e.setCancelled(true);
      return;
    }
    if (e.getEntity() instanceof Player victim && guarded(victim)) {
      e.setCancelled(true);
      if (p.playing(victim) && e.getCause() == EntityDamageEvent.DamageCause.VOID)
        p.active.eliminate(victim.getUniqueId());
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void hit(EntityDamageByEntityEvent e) {
    if (e.getDamager() instanceof Player a && guarded(a)) {
      boolean allowed = !e.isCancelled();
      e.setCancelled(true);
      if (allowed && p.playing(a) && e.getEntity() instanceof Player b && p.playing(b))
        p.active.mode.hit(a, b);
    } else if (e.getEntity() instanceof Player b && guarded(b)) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void enter(VehicleEnterEvent e) {
    if (e.getEntered() instanceof Player player && (guarded(player) || cart(e.getVehicle()))) {
      if (e.isCancelled() || !p.playing(player) || !p.active.mode.enter(player, e.getVehicle()))
        e.setCancelled(true);
    } else if (cart(e.getVehicle())) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void exit(VehicleExitEvent e) {
    if (e.getExited() instanceof Player player
        && cart(e.getVehicle())
        && p.playing(player)
        && !p.active.mode.exit(player, e.getVehicle())) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void collide(VehicleEntityCollisionEvent e) {
    if (cart(e.getVehicle())) {
      e.setCancelled(true);
      e.setCollisionCancelled(true);
      e.setPickupCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void death(PlayerDeathEvent e) {
    if (guarded(e.getEntity())) {
      e.getDrops().clear();
      e.setDroppedExp(0);
      e.setKeepInventory(true);
      e.setKeepLevel(true);
      if (p.active != null) p.active.leave(e.getEntity(), true);
    }
  }

  @EventHandler
  public void respawn(PlayerRespawnEvent e) {
    if (guarded(e.getPlayer())) Bukkit.getScheduler().runTask(p, () -> p.recover(e.getPlayer()));
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void spawn(CreatureSpawnEvent e) {
    if (eventWorld(e.getLocation().getWorld())
        && e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void explosion(EntityExplodeEvent e) {
    if (eventWorld(e.getLocation().getWorld())) e.blockList().clear();
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void explosion(BlockExplodeEvent e) {
    if (eventWorld(e.getBlock().getWorld())) e.blockList().clear();
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void weather(org.bukkit.event.weather.WeatherChangeEvent e) {
    if (eventWorld(e.getWorld()) && e.toWeatherState()) e.setCancelled(true);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void physics(BlockPhysicsEvent e) {
    if (p.active != null
        && p.active.arena.special() != null
        && (p.active.game == Game.TNT_RUN || p.active.game == Game.BLOCK_PARTY)
        && p.active.arena.special().contains(e.getBlock().getLocation())) e.setCancelled(true);
  }

  @EventHandler
  public void load(ChunkLoadEvent e) {
    if (!eventWorld(e.getWorld())) return;
    for (Entity ent : e.getChunk().getEntities())
      if (cart(ent)
          && (p.active == null
              || p.active.mode == null
              || !p.active.mode.ownsVehicle(ent.getUniqueId()))) ent.remove();
  }
}
