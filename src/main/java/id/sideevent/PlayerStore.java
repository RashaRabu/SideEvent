package id.sideevent;

import java.io.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

final class PlayerStore {
  private final SideEvent plugin;
  private final Set<UUID> pendingIds = new HashSet<>();

  PlayerStore(SideEvent p) {
    plugin = p;
    File dir = new File(p.getDataFolder(), "recovery");
    File[] records = dir.listFiles((d, n) -> n.endsWith(".yml"));
    if (records != null)
      for (File f : records) pendingIds.add(UUID.fromString(f.getName().replace(".yml", "")));
  }

  File file(UUID id) {
    return new File(plugin.getDataFolder(), "recovery/" + id + ".yml");
  }

  boolean pending(UUID id) {
    return pendingIds.contains(id);
  }

  void backup(Player p) throws IOException {
    if (pending(p.getUniqueId())) throw new IOException("Existing recovery record");
    YamlConfiguration y = new YamlConfiguration();
    y.set("location", p.getLocation());
    y.set("inventory", Arrays.asList(p.getInventory().getStorageContents()));
    y.set("armor", Arrays.asList(p.getInventory().getArmorContents()));
    y.set("offhand", p.getInventory().getItemInOffHand());
    y.set("held-slot", p.getInventory().getHeldItemSlot());
    y.set("level", p.getLevel());
    y.set("exp", p.getExp());
    y.set("total-exp", p.getTotalExperience());
    y.set("health", p.getHealth());
    y.set("food", p.getFoodLevel());
    y.set("saturation", p.getSaturation());
    y.set("exhaustion", p.getExhaustion());
    y.set("gamemode", p.getGameMode().name());
    y.set("allow-flight", p.getAllowFlight());
    y.set("flying", p.isFlying());
    y.set("fly-speed", p.getFlySpeed());
    y.set("walk-speed", p.getWalkSpeed());
    y.set("fire", p.getFireTicks());
    y.set("fall", p.getFallDistance());
    y.set("effects", new ArrayList<>(p.getActivePotionEffects()));
    Files.write(file(p.getUniqueId()), y);
    pendingIds.add(p.getUniqueId());
  }

  static void clear(Player p) {
    p.closeInventory();
    p.getInventory().clear();
    p.getInventory().setArmorContents(new ItemStack[4]);
    p.getInventory().setItemInOffHand(null);
    p.setLevel(0);
    p.setExp(0);
    p.setTotalExperience(0);
    p.setGameMode(GameMode.ADVENTURE);
    p.setFlying(false);
    p.setAllowFlight(false);
    for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
    p.setHealth(p.getMaxHealth());
    p.setFoodLevel(20);
    p.setSaturation(20);
    p.setExhaustion(0);
    p.setFireTicks(0);
    p.setFallDistance(0);
  }

  private ItemStack[] items(YamlConfiguration y, String key, int size) throws IOException {
    List<?> l = y.getList(key);
    if (l == null || l.size() != size) throw new IOException("Invalid inventory backup: " + key);
    ItemStack[] a = new ItemStack[size];
    for (int i = 0; i < size; i++) {
      Object x = l.get(i);
      if (x != null && !(x instanceof ItemStack)) throw new IOException("Invalid item");
      a[i] = (ItemStack) x;
    }
    return a;
  }

  boolean restore(Player p) {
    File f = file(p.getUniqueId());
    if (!f.exists()) return true;
    try {
      YamlConfiguration y = Files.read(f);
      Location loc = y.getLocation("location");
      if (loc == null || loc.getWorld() == null || p.isDead())
        throw new IOException("Original world not available or player dead");
      ItemStack[] inv = items(y, "inventory", 36), armor = items(y, "armor", 4);
      GameMode mode = GameMode.valueOf(y.getString("gamemode", "SURVIVAL"));
      p.leaveVehicle();
      p.closeInventory();
      if (!plugin.teleport(p, loc)) throw new IOException("Return teleport cancelled");
      p.getInventory().clear();
      p.getInventory().setStorageContents(inv);
      p.getInventory().setArmorContents(armor);
      p.getInventory().setItemInOffHand(y.getItemStack("offhand"));
      p.getInventory().setHeldItemSlot(y.getInt("held-slot"));
      p.setGameMode(mode);
      p.setAllowFlight(y.getBoolean("allow-flight"));
      p.setFlying(y.getBoolean("flying") && p.getAllowFlight());
      p.setWalkSpeed((float) y.getDouble("walk-speed", 0.2));
      p.setFlySpeed((float) y.getDouble("fly-speed", 0.1));
      p.setTotalExperience(y.getInt("total-exp"));
      p.setLevel(y.getInt("level"));
      p.setExp((float) y.getDouble("exp"));
      for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
      List<?> effects = y.getList("effects");
      if (effects != null)
        for (Object o : effects) if (o instanceof PotionEffect e) p.addPotionEffect(e);
      p.setHealth(Math.max(0.5, Math.min(p.getMaxHealth(), y.getDouble("health", 20))));
      p.setFoodLevel(y.getInt("food", 20));
      p.setSaturation((float) y.getDouble("saturation"));
      p.setExhaustion((float) y.getDouble("exhaustion"));
      p.setFireTicks(y.getInt("fire"));
      p.setFallDistance((float) y.getDouble("fall"));
      p.saveData();
      java.nio.file.Files.delete(f.toPath());
      pendingIds.remove(p.getUniqueId());
      return true;
    } catch (Exception e) {
      plugin.getLogger().severe("Recovery failed for " + p.getUniqueId() + ": " + e);
      return false;
    }
  }
}
