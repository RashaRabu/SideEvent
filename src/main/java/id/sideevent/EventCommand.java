package id.sideevent;

import id.sideevent.ArenaSetup.Draft;
import java.util.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;

final class EventCommand implements TabExecutor {
  private final SideEvent p;
  private final ArenaSetup setup;

  EventCommand(SideEvent plugin, ArenaSetup setup) {
    this.p = plugin;
    this.setup = setup;
  }

  static void require(CommandSender sender, String perm) {
    if (!sender.hasPermission("sideevent." + perm))
      throw new IllegalArgumentException("No permission");
  }

  private static Player player(CommandSender s) {
    if (s instanceof Player pl) return pl;
    throw new IllegalArgumentException("Player only");
  }

  @Override
  public boolean onCommand(CommandSender s, Command command, String label, String[] args) {
    try {
      String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
      if (s instanceof Player pl && p.protectedPlayer(pl) && !sub.equals("leave"))
        throw new IllegalArgumentException("Only /event leave allowed");
      switch (sub) {
        case "join" -> {
          require(s, "join");
          if (p.active == null) throw new IllegalArgumentException("No open event");
          p.active.join(player(s));
        }
        case "leave" -> {
          Player pl = player(s);
          if (p.active != null && p.active.contains(pl.getUniqueId())) p.active.leave(pl, false);
          else if (p.store.pending(pl.getUniqueId())) p.recover(pl);
          else pl.sendMessage("Not in event");
        }
        case "start" -> {
          require(s, "start");
          p.start(Game.parse(args[1]), args.length > 2 ? args[2] : null);
        }
        case "forcestart" -> {
          require(s, "start");
          if (p.active == null || p.active.state != EventSession.State.JOINING)
            throw new IllegalArgumentException("No joining event");
          if (p.active.joined.size() < p.active.arena.min())
            throw new IllegalArgumentException("Not enough players");
          p.active.deadline = p.active.tick + 1;
        }
        case "stop" -> {
          require(s, "stop");
          if (p.active != null) p.active.end(false);
        }
        case "status" -> {
          if (p.active == null) s.sendMessage("No active event");
          else
            s.sendMessage(
                p.active.game.title
                    + " | "
                    + p.active.arena.name()
                    + " | "
                    + p.active.state
                    + " | joined "
                    + p.active.joined.size()
                    + " | alive "
                    + p.active.alive.size());
        }
        case "reload" -> {
          require(s, "reload");
          setup.idle();
          p.reloadConfig();
          p.loadFiles();
          p.startScheduler();
          s.sendMessage("Reloaded");
        }
        case "recover" -> {
          require(s, "admin");
          setup.idle();
          if (!p.journal.recover())
            throw new IllegalArgumentException("Arena recovery still pending");
          for (Player pl : Bukkit.getOnlinePlayers()) p.recover(pl);
          s.sendMessage("Recovery attempted; check logs");
        }
        case "setup" -> {
          require(s, "setup");
          setup.idle();
          Player pl = player(s);
          if (args.length >= 3) setup.select(pl, Game.parse(args[1]), args[2]);
          else if (args.length == 2) setup.menus.arenaMenu(pl, Game.parse(args[1]));
          else setup.menus.gameMenu(pl);
        }
        case "arena" -> handleArena(s, args);
        case "wand" -> {
          require(s, "setup");
          setup.idle();
          setup.draft(player(s));
          setup.wand(player(s));
        }
        case "region" -> {
          require(s, "setup");
          setup.idle();
          Draft d = setup.draft(player(s));
          d.region = setup.regionKey(d.game, args[1]);
          s.sendMessage(
              "Selecting "
                  + setup.regionLabel(d)
                  + ". Select pos1 and pos2 using wand or /event setpos1 and /event setpos2.");
        }
        case "setpos1", "setpos2" -> {
          require(s, "setup");
          Player pl = player(s);
          setup.pos(pl, sub.endsWith("1") ? 1 : 2, pl.getLocation());
        }
        case "setspawn", "setspectator", "setstart" -> {
          require(s, "setup");
          setup.idle();
          Player pl = player(s);
          Draft d = setup.draft(pl);
          String key =
              switch (sub) {
                case "setspawn" -> "spawn";
                case "setspectator" -> "spectator";
                default -> "start-point";
              };
          p.arenas.set(setup.path(d) + "." + key, pl.getLocation());
          p.saveArenas();
          s.sendMessage(
              key
                  + " saved: "
                  + pl.getLocation().getBlockX()
                  + ", "
                  + pl.getLocation().getBlockY()
                  + ", "
                  + pl.getLocation().getBlockZ());
        }
        case "clearstart" -> {
          require(s, "setup");
          setup.idle();
          Draft d = setup.draft(player(s));
          p.arenas.set(setup.path(d) + ".start-point", null);
          p.saveArenas();
          s.sendMessage("Optional start point cleared");
        }
        case "clearspawnregion" -> {
          require(s, "setup");
          setup.idle();
          Draft d = setup.draft(player(s));
          p.arenas.set(setup.path(d) + ".spawn-region", null);
          p.saveArenas();
          s.sendMessage("Spawn region cleared; countdown will freeze players");
        }
        case "setupstatus" -> {
          require(s, "setup");
          setup.setupStatus(player(s));
        }
        case "save", "validate" -> {
          require(s, "setup");
          Draft d = setup.draft(player(s));
          Arena.read(p, d.game, d.name, p.arenas.getConfigurationSection(setup.path(d)));
          s.sendMessage("Basic arena validation passed. Test each game before production.");
        }
        case "cancel" -> {
          require(s, "setup");
          setup.drafts.remove(player(s).getUniqueId());
          s.sendMessage("Setup closed; previous edits were saved");
        }
        case "reward" -> handleReward(s, args);
        default -> {
          s.sendMessage("/event join | leave | status");
          if (s.hasPermission("sideevent.setup"))
            s.sendMessage(
                "/event setup | arena create/edit/list | wand | region"
                    + " bounds/spawn/finish/minecart/floor | setspawn | setstart | setspectator |"
                    + " setupstatus | validate");
          if (s.hasPermission("sideevent.start"))
            s.sendMessage(
                "/event start <game> [arena] | forcestart | stop | reload | recover | reward");
        }
      }
      return true;
    } catch (IndexOutOfBoundsException ex) {
      s.sendMessage("Missing arguments. /event help");
      return true;
    } catch (Exception ex) {
      s.sendMessage("SideEvent: " + ex.getMessage());
      return true;
    }
  }

  private void handleArena(CommandSender s, String[] args) throws java.io.IOException {
    require(s, "setup");
    setup.idle();
    String action = args[1];
    if (action.equals("list")) {
      for (Game g : Game.values()) {
        ConfigurationSection section = p.arenas.getConfigurationSection("arenas." + g.key);
        s.sendMessage(
            g.key + ": " + (section == null ? "-" : String.join(", ", section.getKeys(false))));
      }
      return;
    }
    Game g = Game.parse(args[2]);
    String n = args[3], base = ArenaSetup.path(g, n);
    if (action.equals("create")) {
      if (p.arenas.contains(base)) throw new IllegalArgumentException("Arena already exists");
      p.arenas.set(base + ".enabled", true);
      p.saveArenas();
      if (s instanceof Player pl) {
        setup.drafts.put(pl.getUniqueId(), new Draft(g, n));
        pl.sendMessage("Created. /event wand, /event region bounds, select both positions.");
      }
    } else {
      if (!p.arenas.isConfigurationSection(base))
        throw new IllegalArgumentException("Arena not found");
      switch (action) {
        case "edit" -> setup.select(player(s), g, n);
        case "delete" -> {
          p.arenas.set(base, null);
          p.saveArenas();
          setup.drafts.values().removeIf(d -> d.game == g && d.name.equals(n));
        }
        case "enable", "disable" -> {
          p.arenas.set(base + ".enabled", action.equals("enable"));
          p.saveArenas();
        }
        case "setmin", "setmax" -> {
          int value = Integer.parseInt(args[4]);
          if (value < 2 || value > 500) throw new IllegalArgumentException("Use 2..500");
          p.arenas.set(base + (action.equals("setmin") ? ".min-players" : ".max-players"), value);
          p.saveArenas();
        }
        default -> throw new IllegalArgumentException("Unknown arena action");
      }
    }
  }

  private void handleReward(CommandSender s, String[] args) throws java.io.IOException {
    require(s, "reward");
    setup.idle();
    String act = args[1];
    Game g = Game.parse(args[2]);
    if (act.equals("list")) {
      var section = p.rewardConfig.getConfigurationSection(g.key);
      s.sendMessage(section == null ? "No rewards" : section.getValues(false).toString());
      return;
    }
    int rank = Integer.parseInt(args[3]);
    if (rank < 1 || rank > 500) throw new IllegalArgumentException("Rank must be 1..500");
    String base = g.key + "." + rank;
    switch (act) {
      case "remove" -> p.rewardConfig.set(base, null);
      case "set", "add" -> {
        String cmd = String.join(" ", Arrays.copyOfRange(args, 4, args.length));
        if (cmd.isBlank()) throw new IllegalArgumentException("Enter a console command");
        List<String> l = act.equals("add") ? p.rewardConfig.getStringList(base) : new ArrayList<>();
        l.add(cmd);
        p.rewardConfig.set(base, l);
      }
      default -> throw new IllegalArgumentException("Unknown reward action");
    }
    p.saveRewards();
    s.sendMessage("Reward saved");
  }

  @Override
  public List<String> onTabComplete(CommandSender s, Command c, String alias, String[] args) {
    List<String> out = new ArrayList<>();
    if (s instanceof Player pl && p.protectedPlayer(pl))
      return args.length == 1 ? List.of("leave") : List.of();
    if (args.length == 1) {
      out.addAll(List.of("join", "leave", "status", "help"));
      if (s.hasPermission("sideevent.admin") || s.hasPermission("sideevent.setup"))
        out.addAll(
            List.of(
                "setup",
                "arena",
                "wand",
                "region",
                "setpos1",
                "setpos2",
                "setspawn",
                "setspectator",
                "setstart",
                "clearstart",
                "clearspawnregion",
                "setupstatus",
                "validate",
                "save",
                "cancel"));
      if (s.hasPermission("sideevent.start")) out.addAll(List.of("start", "forcestart"));
      if (s.hasPermission("sideevent.stop")) out.add("stop");
      if (s.hasPermission("sideevent.reload")) out.add("reload");
      if (s.hasPermission("sideevent.reward")) out.add("reward");
      if (s.hasPermission("sideevent.admin")) out.add("recover");
    } else if (args.length == 2 && Set.of("start", "setup").contains(args[0])
        || args.length == 3 && Set.of("arena", "reward").contains(args[0]))
      for (Game g : Game.values()) out.add(g.key);
    else if (args.length == 2 && args[0].equals("arena"))
      out.addAll(
          List.of("create", "edit", "delete", "list", "enable", "disable", "setmin", "setmax"));
    else if (args.length == 2 && args[0].equals("region")) {
      out.addAll(List.of("bounds", "spawn"));
      if (s instanceof Player pl) {
        Draft d = setup.drafts.get(pl.getUniqueId());
        if (d != null && d.game != Game.TNT_TAG)
          out.addAll(List.of(Arena.specialName(d.game), "special"));
      }
    } else if (args.length == 2 && args[0].equals("reward"))
      out.addAll(List.of("set", "add", "remove", "list"));
    String q = args[args.length - 1].toLowerCase(Locale.ROOT);
    return out.stream().filter(x -> x.startsWith(q)).toList();
  }
}
