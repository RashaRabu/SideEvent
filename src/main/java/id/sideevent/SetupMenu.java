package id.sideevent;

import id.sideevent.ArenaSetup.Draft;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;

final class SetupMenu implements Listener {
  private final SideEvent p;
  private final ArenaSetup setup;

  SetupMenu(SideEvent plugin, ArenaSetup setup) {
    this.p = plugin;
    this.setup = setup;
  }

  static class Menu implements InventoryHolder {
    Inventory inv;
    final Map<Integer, String> actions = new HashMap<>();

    public Inventory getInventory() {
      return inv;
    }
  }

  Menu newMenu(String title, int size) {
    Menu m = new Menu();
    m.inv = Bukkit.createInventory(m, size, title);
    return m;
  }

  static final String PURPLE = "#A78BFA",
      CYAN = "#22D3EE",
      GREEN = "#4ADE80",
      GOLD = "#FBBF24",
      RED = "#FB7185",
      BLUE = "#60A5FA",
      GRAY = "#94A3B8";

  static String small(String value) {
    String a = "abcdefghijklmnopqrstuvwxyz", b = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘꞯʀꜱᴛᴜᴠᴡxʏᴢ";
    StringBuilder out = new StringBuilder();
    for (char c : value.toLowerCase(Locale.ROOT).toCharArray()) {
      int i = a.indexOf(c);
      out.append(i < 0 ? c : b.charAt(i));
    }
    return out.toString();
  }

  static Component styled(String value, String color, boolean bold) {
    return Component.text(value)
        .color(TextColor.fromHexString(color))
        .decoration(TextDecoration.ITALIC, false)
        .decoration(TextDecoration.BOLD, bold);
  }

  void add(
      Menu m,
      int slot,
      Material mat,
      String name,
      String color,
      String action,
      String click,
      String status,
      String... description) {
    ItemStack item = new ItemStack(mat);
    ItemMeta meta = item.getItemMeta();
    meta.displayName(styled(small(name), color, true));
    List<Component> lore = new ArrayList<>();
    for (String line : description) lore.add(styled(line, GRAY, false));
    if (status != null) {
      String sc =
          status.startsWith("[2/2]") || status.startsWith("[SET]")
              ? GREEN
              : status.startsWith("[0/2]") || status.startsWith("[NOT SET]") ? RED : GOLD;
      lore.add(Component.empty());
      lore.add(styled("Status: ", GRAY, false).append(styled(status, sc, true)));
    }
    if (action != null) {
      lore.add(Component.empty());
      lore.add(
          styled("Click >>", color, true).append(styled(" (" + click + ")", "#FFFFFF", false)));
      m.actions.put(slot, action);
    }
    meta.lore(lore);
    item.setItemMeta(meta);
    m.inv.setItem(slot, item);
  }

  void frame(Menu m) {
    ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
    ItemMeta meta = pane.getItemMeta();
    meta.displayName(Component.text(" "));
    pane.setItemMeta(meta);
    int size = m.inv.getSize();
    for (int i = 0; i < size; i++)
      if (i < 9 || i >= size - 9 || i % 9 == 0 || i % 9 == 8) m.inv.setItem(i, pane);
  }

  String editCommand(Draft d) {
    return "event setup " + d.game.key + " " + d.name;
  }

  void gameMenu(Player pl) {
    Menu m = newMenu("SideEvent | Games", 27);
    frame(m);
    int[] slots = {10, 11, 13, 15, 16};
    int i = 0;
    for (Game g : Game.values()) {
      Material icon =
          switch (g) {
            case RED_LIGHT_GREEN_LIGHT -> Material.REDSTONE;
            case MUSICAL_CHAIRS -> Material.MINECART;
            case TNT_RUN -> Material.TNT;
            case TNT_TAG -> Material.TNT_MINECART;
            case BLOCK_PARTY -> Material.GREEN_CONCRETE;
          };
      String color =
          switch (g) {
            case RED_LIGHT_GREEN_LIGHT -> GREEN;
            case MUSICAL_CHAIRS -> CYAN;
            case TNT_RUN -> GOLD;
            case TNT_TAG -> RED;
            case BLOCK_PARTY -> PURPLE;
          };
      String desc =
          switch (g) {
            case RED_LIGHT_GREEN_LIGHT -> "Bergerak saat hijau, berhenti saat merah.";
            case MUSICAL_CHAIRS -> "Berebut minecart saat musik berhenti.";
            case TNT_RUN -> "Berlari sebelum lantai menghilang.";
            case TNT_TAG -> "Oper TNT sebelum waktu habis.";
            case BLOCK_PARTY -> "Berdiri di warna yang ditentukan.";
          };
      add(
          m,
          slots[i++],
          icon,
          g.title,
          color,
          "event setup " + g.key,
          "Buka GUI",
          null,
          desc,
          "Pilih untuk mengatur arena permainan.");
    }
    add(
        m,
        22,
        Material.BOOK,
        "Setup Guide",
        BLUE,
        "event help",
        "Lihat Command",
        null,
        "Pilih minigame, lalu pilih arena.",
        "Semua perubahan langsung tersimpan.");
    pl.openInventory(m.inv);
  }

  void arenaMenu(Player pl, Game g) {
    Menu m = newMenu("SideEvent | Arenas", 54);
    frame(m);
    var section = p.arenas.getConfigurationSection("arenas." + g.key);
    int i = 0;
    if (section != null)
      for (String name : section.getKeys(false)) {
        if (i >= 45) break;
        String base = ArenaSetup.path(g, name);
        boolean enabled = p.arenas.getBoolean(base + ".enabled", true);
        add(
            m,
            i++,
            Material.MAP,
            name,
            enabled ? CYAN : GRAY,
            "event arena edit " + g.key + " " + name,
            "Buka GUI",
            null,
            "Arena " + g.title,
            enabled ? "Arena aktif." : "Arena dinonaktifkan.");
      }
    add(
        m,
        45,
        Material.ARROW,
        "Back",
        GRAY,
        "event setup",
        "Kembali",
        null,
        "Kembali ke daftar minigame.");
    add(
        m,
        49,
        Material.PAPER,
        "Create Arena",
        GREEN,
        null,
        null,
        null,
        "Buat arena baru dengan command:",
        "/event arena create " + g.key + " <nama>");
    pl.openInventory(m.inv);
  }

  void menu(Player pl) {
    Draft d = setup.draft(pl);
    Menu m = newMenu("SideEvent | " + d.name, 45);
    frame(m);
    add(
        m,
        4,
        Material.NETHER_STAR,
        d.name,
        PURPLE,
        null,
        null,
        null,
        d.game.title,
        "Mode seleksi: " + setup.regionLabel(d),
        "Pengaturan otomatis tersimpan.");
    add(
        m,
        10,
        Material.WOODEN_AXE,
        "Selection Wand",
        GOLD,
        "event wand",
        "Ambil Wand",
        null,
        "Klik kiri blok untuk posisi 1.",
        "Klik kanan blok untuk posisi 2.");
    add(
        m,
        11,
        Material.GRASS_BLOCK,
        "Arena Bounds",
        PURPLE,
        "event region bounds",
        "Pilih Region",
        setup.regionState(d, "bounds"),
        "Batas seluruh area permainan.",
        "Pilih dua sudut termasuk ketinggian.");
    add(
        m,
        12,
        Material.LIGHT_BLUE_WOOL,
        "Spawn Region",
        CYAN,
        "event region spawn",
        "Pilih Region",
        setup.regionState(d, "spawn-region"),
        "Area bebas bergerak sebelum start.",
        "Pilih dua sudut area tunggu.");
    add(
        m,
        13,
        Material.ENDER_PEARL,
        "Spawn Point",
        GREEN,
        "event setspawn",
        "Set Lokasi",
        setup.pointState(d, "spawn"),
        "Titik teleport saat pemain join.",
        "Berdiri di dalam spawn region.");
    add(
        m,
        14,
        Material.SPYGLASS,
        "Spectator Point",
        GOLD,
        "event setspectator",
        "Set Lokasi",
        setup.pointState(d, "spectator"),
        "Lokasi pemain yang tereliminasi.",
        "Berdiri di tempat aman dalam bounds.");
    add(
        m,
        15,
        Material.LIME_WOOL,
        "Gameplay Start",
        GREEN,
        "event setstart",
        "Set Lokasi",
        setup.pointState(d, "start-point"),
        "Titik teleport saat game dimulai.",
        "Opsional jika spawn sudah sesuai.");
    if (d.game != Game.TNT_TAG) {
      String label =
          switch (d.game) {
            case RED_LIGHT_GREEN_LIGHT -> "Finish Region";
            case MUSICAL_CHAIRS -> "Minecart Region";
            case TNT_RUN -> "Floor Region";
            case BLOCK_PARTY -> "Color Floor";
            default -> "Special Region";
          };
      Material icon =
          switch (d.game) {
            case RED_LIGHT_GREEN_LIGHT -> Material.GOLD_BLOCK;
            case MUSICAL_CHAIRS -> Material.MINECART;
            case TNT_RUN -> Material.TNT;
            case BLOCK_PARTY -> Material.GREEN_CONCRETE;
            default -> Material.PAPER;
          };
      String desc =
          switch (d.game) {
            case RED_LIGHT_GREEN_LIGHT -> "Area tujuan akhir pemain.";
            case MUSICAL_CHAIRS -> "Area munculnya minecart saat musik berhenti.";
            case TNT_RUN -> "Lantai yang akan menghilang.";
            case BLOCK_PARTY -> "Lantai tempat warna permainan.";
            default -> "Area khusus permainan.";
          };
      String how =
          switch (d.game) {
            case MUSICAL_CHAIRS -> "Seleksi udara satu blok di atas lantai.";
            case BLOCK_PARTY -> "Seleksi lantai setinggi satu blok.";
            case TNT_RUN -> "Seleksi semua tingkat lantai permainan.";
            default -> "Seleksi volume garis finish.";
          };
      add(
          m,
          16,
          icon,
          label,
          RED,
          "event region " + Arena.specialName(d.game),
          "Pilih Region",
          setup.regionState(d, "special"),
          desc,
          how);
    }
    add(
        m,
        20,
        Material.BOOK,
        "Setup Progress",
        BLUE,
        "event setupstatus",
        "Lihat Status",
        null,
        "Cek posisi dan lokasi yang tersimpan.",
        "Mode aktif: " + setup.regionLabel(d));
    add(
        m,
        22,
        Material.EMERALD,
        "Validate Arena",
        GREEN,
        "event validate",
        "Validasi Arena",
        null,
        "Periksa apakah arena siap digunakan.",
        "Error akan ditampilkan di chat.");
    int min = p.arenas.getInt(setup.path(d) + ".min-players", p.number(d.game, "min-players", 4)),
        max = p.arenas.getInt(setup.path(d) + ".max-players", p.number(d.game, "max-players", 32));
    add(
        m,
        24,
        Material.PLAYER_HEAD,
        "Player Limits",
        GOLD,
        null,
        null,
        null,
        "Minimum: " + min + " | Maximum: " + max,
        "/event arena setmin " + d.game.key + " " + d.name + " <jumlah>",
        "/event arena setmax " + d.game.key + " " + d.name + " <jumlah>");
    add(
        m,
        30,
        Material.PAPER,
        "Set Position 1",
        CYAN,
        "event setpos1",
        "Set Pos 1",
        null,
        "Simpan posisi berdiri saat ini.",
        "Region aktif: " + setup.regionLabel(d));
    add(
        m,
        31,
        Material.PAPER,
        "Set Position 2",
        CYAN,
        "event setpos2",
        "Set Pos 2",
        null,
        "Simpan posisi berdiri saat ini.",
        "Region aktif: " + setup.regionLabel(d));
    add(
        m,
        32,
        Material.REPEATER,
        "Reward Help",
        PURPLE,
        "event help",
        "Lihat Command",
        null,
        "Atur hadiah berdasarkan ranking.",
        "/event reward set <game> <rank> <command>");
    add(
        m,
        36,
        Material.ARROW,
        "Back",
        GRAY,
        "event setup " + d.game.key,
        "Kembali",
        null,
        "Kembali ke daftar arena.");
    add(
        m,
        40,
        Material.COMPASS,
        "Refresh",
        BLUE,
        editCommand(d),
        "Buka Ulang GUI",
        null,
        "Perbarui indikator setup.",
        "Mode seleksi tetap dipertahankan.");
    pl.openInventory(m.inv);
  }

  @EventHandler
  public void gui(InventoryClickEvent e) {
    if (!(e.getView().getTopInventory().getHolder() instanceof Menu m)) return;
    e.setCancelled(true);
    if (!(e.getWhoClicked() instanceof Player pl)
        || p.protectedPlayer(pl)
        || !pl.hasPermission("sideevent.setup")) return;
    String action = m.actions.get(e.getRawSlot());
    if (action != null)
      Bukkit.getScheduler()
          .runTask(
              p,
              () -> {
                if (pl.isOnline()) {
                  pl.closeInventory();
                  pl.performCommand(action);
                }
              });
  }

  @EventHandler
  public void guiDrag(InventoryDragEvent e) {
    if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
  }
}
