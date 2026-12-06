package id.sideevent;

import org.bukkit.*;import org.bukkit.command.*;import org.bukkit.configuration.ConfigurationSection;import org.bukkit.entity.Player;import org.bukkit.event.*;import org.bukkit.event.block.Action;import org.bukkit.event.inventory.*;import org.bukkit.event.player.PlayerInteractEvent;import org.bukkit.inventory.*;import org.bukkit.inventory.meta.ItemMeta;import org.bukkit.persistence.PersistentDataType;import java.util.*;
final class Setup implements Listener,CommandExecutor,TabCompleter {
    final SideEvent p;final NamespacedKey wandKey;final Map<UUID,Draft> drafts=new HashMap<>();
    static class Draft{final Game game;final String name;String region="bounds";Draft(Game g,String n){game=g;name=n;}}
    Setup(SideEvent p){this.p=p;wandKey=new NamespacedKey(p,"wand");}
    String path(Game g,String n){if(!n.matches("[a-zA-Z0-9_-]{1,40}"))throw new IllegalArgumentException("Use a simple arena name");return "arenas."+g.key+"."+n;}
    Draft draft(Player player){Draft d=drafts.get(player.getUniqueId());if(d==null)throw new IllegalArgumentException("Use /event arena edit <game> <name> first");return d;}
    String path(Draft d){return path(d.game,d.name);}
    void require(CommandSender sender,String perm){if(!sender.hasPermission("sideevent."+perm))throw new IllegalArgumentException("No permission");}
    Player player(CommandSender s){if(s instanceof Player pl)return pl;throw new IllegalArgumentException("Player only");}
    void idle(){if(p.active!=null)throw new IllegalArgumentException("Stop the current event before editing");}
    void select(Player pl,Game g,String n){if(!p.arenas.isConfigurationSection(path(g,n)))throw new IllegalArgumentException("Arena not found; create first");Draft current=drafts.get(pl.getUniqueId());if(current==null||current.game!=g||!current.name.equals(n))drafts.put(pl.getUniqueId(),new Draft(g,n));menu(pl);}
    String regionKey(Game game,String name){
        return switch(name.toLowerCase(Locale.ROOT)){
            case "bounds" -> "bounds";
            case "spawn","waiting","spawn-region" -> "spawn-region";
            case "special" -> {if(game==Game.TNT_TAG)throw new IllegalArgumentException("TNT Tag does not require a special region");yield "special";}
            case "finish" -> {if(game!=Game.RED_LIGHT_GREEN_LIGHT)throw new IllegalArgumentException("Finish is for Red Light Green Light");yield "special";}
            case "minecart","chairs","minecart-spawn" -> {if(game!=Game.MUSICAL_CHAIRS)throw new IllegalArgumentException("Minecart region is for Musical Chairs");yield "special";}
            case "floor","color-floor" -> {if(game!=Game.TNT_RUN&&game!=Game.BLOCK_PARTY)throw new IllegalArgumentException("Floor region is for TNT Run or Block Party");yield "special";}
            default -> throw new IllegalArgumentException("Use bounds, spawn"+(game==Game.TNT_TAG?"":", "+Arena.specialName(game)));
        };
    }
    String regionLabel(Draft d){return d.region.equals("spawn-region")?"spawn":d.region.equals("special")?Arena.specialName(d.game):d.region;}
    String regionState(Draft d,String key){
        String b=path(d)+"."+key;boolean a=p.arenas.contains(b+".pos1"),z=p.arenas.contains(b+".pos2");
        return a&&z?"[2/2]":a?"[1/2: pos2 missing]":z?"[1/2: pos1 missing]":"[0/2]";
    }
    String pointState(Draft d,String key){return p.arenas.contains(path(d)+"."+key)?"[SET]":"[NOT SET]";}
    void setupStatus(Player pl){
        Draft d=draft(pl);
        pl.sendMessage("SideEvent | "+d.game.title+" / "+d.name+" | Selecting: "+regionLabel(d));
        pl.sendMessage("Bounds "+regionState(d,"bounds")+" | Spawn region "+regionState(d,"spawn-region"));
        pl.sendMessage("Spawn point "+pointState(d,"spawn")+" | Spectator "+pointState(d,"spectator")+" | Start point "+pointState(d,"start-point"));
        if(d.game!=Game.TNT_TAG)pl.sendMessage(Arena.specialName(d.game)+" region "+regionState(d,"special"));
        if(!p.arenas.contains(path(d)+".spawn-region"))pl.sendMessage("Legacy mode: no spawn region, players frozen before start.");
        try{Arena.read(p,d.game,d.name,p.arenas.getConfigurationSection(path(d)));pl.sendMessage("Basic arena validation passed.");}catch(Exception e){pl.sendMessage("Validation: "+e.getMessage());}
    }
    void wand(Player player){ItemStack item=new ItemStack(Material.WOODEN_AXE);ItemMeta m=item.getItemMeta();m.setDisplayName("SideEvent Selection Wand");m.getPersistentDataContainer().set(wandKey,PersistentDataType.BYTE,(byte)1);item.setItemMeta(m);if(!player.getInventory().addItem(item).isEmpty())player.sendMessage("Inventory full");}
    void pos(Player pl,int i,Location loc)throws Exception{idle();Draft d=draft(pl);p.arenas.set(path(d)+"."+d.region+".pos"+i,loc);p.saveArenas();pl.sendMessage(regionLabel(d)+" position "+i+" saved: "+loc.getBlockX()+", "+loc.getBlockY()+", "+loc.getBlockZ());}
    @EventHandler(priority=EventPriority.HIGH) public void selectWand(PlayerInteractEvent e){ItemStack it=e.getItem();if(it==null||!it.hasItemMeta()||!it.getItemMeta().getPersistentDataContainer().has(wandKey,PersistentDataType.BYTE))return;if(p.protectedPlayer(e.getPlayer())){e.setCancelled(true);return;}if(e.getClickedBlock()==null||e.getHand()!=EquipmentSlot.HAND)return;e.setCancelled(true);try{require(e.getPlayer(),"setup");if(e.getAction()==Action.LEFT_CLICK_BLOCK)pos(e.getPlayer(),1,e.getClickedBlock().getLocation());else if(e.getAction()==Action.RIGHT_CLICK_BLOCK)pos(e.getPlayer(),2,e.getClickedBlock().getLocation());}catch(Exception ex){e.getPlayer().sendMessage(ex.getMessage());}}
    @Override public boolean onCommand(CommandSender s,Command command,String label,String[] args){try{
        String sub=args.length==0?"help":args[0].toLowerCase(Locale.ROOT);if(s instanceof Player pl&&p.protectedPlayer(pl)&&!sub.equals("leave"))throw new IllegalArgumentException("Only /event leave allowed");
        switch(sub){
        case "join"->{require(s,"join");if(p.active==null)throw new IllegalArgumentException("No open event");p.active.join(player(s));}
        case "leave"->{Player pl=player(s);if(p.active!=null&&p.active.contains(pl.getUniqueId()))p.active.leave(pl,false);else if(p.store.pending(pl.getUniqueId()))p.recover(pl);else pl.sendMessage("Not in event");}
        case "start"->{require(s,"start");p.start(Game.parse(args[1]),args.length>2?args[2]:null);}
        case "forcestart"->{require(s,"start");if(p.active==null||p.active.state!=EventSession.State.JOINING)throw new IllegalArgumentException("No joining event");if(p.active.joined.size()<p.active.arena.min())throw new IllegalArgumentException("Not enough players");p.active.deadline=p.active.tick+1;}
        case "stop"->{require(s,"stop");if(p.active!=null)p.active.end(false);}
        case "status"->{if(p.active==null)s.sendMessage("No active event");else s.sendMessage(p.active.game.title+" | "+p.active.arena.name()+" | "+p.active.state+" | joined "+p.active.joined.size()+" | alive "+p.active.alive.size());}
        case "reload"->{require(s,"reload");idle();p.reloadConfig();p.loadFiles();p.startScheduler();s.sendMessage("Reloaded");}
        case "recover"->{require(s,"admin");idle();if(!p.journal.recover())throw new IllegalArgumentException("Arena recovery still pending");for(Player pl:Bukkit.getOnlinePlayers())p.recover(pl);s.sendMessage("Recovery attempted; check logs");}
        case "setup"->{require(s,"setup");idle();Player pl=player(s);if(args.length>=3)select(pl,Game.parse(args[1]),args[2]);else if(args.length==2)arenaMenu(pl,Game.parse(args[1]));else gameMenu(pl);}
        case "arena"->{require(s,"setup");idle();String action=args[1];if(action.equals("list")){for(Game g:Game.values()){ConfigurationSection section=p.arenas.getConfigurationSection("arenas."+g.key);s.sendMessage(g.key+": "+(section==null?"-":String.join(", ",section.getKeys(false))));}break;}Game g=Game.parse(args[2]);String n=args[3],base=path(g,n);
            if(action.equals("create")){if(p.arenas.contains(base))throw new IllegalArgumentException("Arena already exists");p.arenas.set(base+".enabled",true);p.saveArenas();if(s instanceof Player pl){drafts.put(pl.getUniqueId(),new Draft(g,n));pl.sendMessage("Created. /event wand, /event region bounds, select both positions.");}}
            else{if(!p.arenas.isConfigurationSection(base))throw new IllegalArgumentException("Arena not found");switch(action){case "edit"->select(player(s),g,n);case "delete"->{p.arenas.set(base,null);p.saveArenas();drafts.values().removeIf(d->d.game==g&&d.name.equals(n));}case "enable","disable"->{p.arenas.set(base+".enabled",action.equals("enable"));p.saveArenas();}case "setmin","setmax"->{int value=Integer.parseInt(args[4]);if(value<2||value>500)throw new IllegalArgumentException("Use 2..500");p.arenas.set(base+(action.equals("setmin")?".min-players":".max-players"),value);p.saveArenas();}default->throw new IllegalArgumentException("Unknown arena action");}}}
        case "wand"->{require(s,"setup");idle();draft(player(s));wand(player(s));}
        case "region"->{require(s,"setup");idle();Draft d=draft(player(s));d.region=regionKey(d.game,args[1]);s.sendMessage("Selecting "+regionLabel(d)+". Select pos1 and pos2 using wand or /event setpos1 and /event setpos2.");}
        case "setpos1","setpos2"->{require(s,"setup");Player pl=player(s);pos(pl,sub.endsWith("1")?1:2,pl.getLocation());}
        case "setspawn","setspectator","setstart"->{require(s,"setup");idle();Player pl=player(s);Draft d=draft(pl);String key=switch(sub){case "setspawn"->"spawn";case "setspectator"->"spectator";default->"start-point";};p.arenas.set(path(d)+"."+key,pl.getLocation());p.saveArenas();s.sendMessage(key+" saved: "+pl.getLocation().getBlockX()+", "+pl.getLocation().getBlockY()+", "+pl.getLocation().getBlockZ());}
        case "clearstart"->{require(s,"setup");idle();Draft d=draft(player(s));p.arenas.set(path(d)+".start-point",null);p.saveArenas();s.sendMessage("Optional start point cleared");}
        case "clearspawnregion"->{require(s,"setup");idle();Draft d=draft(player(s));p.arenas.set(path(d)+".spawn-region",null);p.saveArenas();s.sendMessage("Spawn region cleared; countdown will freeze players");}
        case "setupstatus"->{require(s,"setup");setupStatus(player(s));}
        case "save","validate"->{require(s,"setup");Draft d=draft(player(s));Arena a=Arena.read(p,d.game,d.name,p.arenas.getConfigurationSection(path(d)));if(a.special()!=null&&a.game()!=Game.RED_LIGHT_GREEN_LIGHT&&a.special().volume()>p.floorLimit())throw new IllegalArgumentException("Special region exceeds max-floor-blocks");s.sendMessage("Basic arena validation passed. Test each game before production.");}
        case "cancel"->{require(s,"setup");drafts.remove(player(s).getUniqueId());s.sendMessage("Setup closed; previous edits were saved");}
        case "reward"->{require(s,"reward");idle();String act=args[1];Game g=Game.parse(args[2]);if(act.equals("list")){var section=p.rewardConfig.getConfigurationSection(g.key);s.sendMessage(section==null?"No rewards":section.getValues(false).toString());break;}int rank=Integer.parseInt(args[3]);if(rank<1||rank>500)throw new IllegalArgumentException("Rank must be 1..500");String base=g.key+"."+rank;switch(act){case "remove"->p.rewardConfig.set(base,null);case "set","add"->{String cmd=String.join(" ",Arrays.copyOfRange(args,4,args.length));if(cmd.isBlank())throw new IllegalArgumentException("Enter a console command");List<String> l=act.equals("add")?p.rewardConfig.getStringList(base):new ArrayList<>();l.add(cmd);p.rewardConfig.set(base,l);}default->throw new IllegalArgumentException("Unknown reward action");}p.saveRewards();s.sendMessage("Reward saved");}
        default->{s.sendMessage("/event join | leave | status");if(s.hasPermission("sideevent.setup"))s.sendMessage("/event setup | arena create/edit/list | wand | region bounds/spawn/finish/minecart/floor | setspawn | setstart | setspectator | setupstatus | validate");if(s.hasPermission("sideevent.start"))s.sendMessage("/event start <game> [arena] | forcestart | stop | reload | recover | reward");}
        }return true;
        }catch(IndexOutOfBoundsException ex){s.sendMessage("Missing arguments. /event help");return true;}catch(Exception ex){s.sendMessage("SideEvent: "+ex.getMessage());return true;}}
    static class Menu implements InventoryHolder{Inventory inv;final Map<Integer,String> actions=new HashMap<>();public Inventory getInventory(){return inv;}}
    Menu newMenu(String title,int size){Menu m=new Menu();m.inv=Bukkit.createInventory(m,size,title);return m;}
    void add(Menu m,int slot,Material mat,String name,String action){ItemStack item=new ItemStack(mat);ItemMeta meta=item.getItemMeta();meta.setDisplayName(name);item.setItemMeta(meta);m.inv.setItem(slot,item);m.actions.put(slot,action);}
    void gameMenu(Player pl){Menu m=newMenu("SideEvent | Games",27);int i=10;for(Game g:Game.values())add(m,i++,switch(g){case RED_LIGHT_GREEN_LIGHT->Material.REDSTONE;case MUSICAL_CHAIRS->Material.MINECART;case TNT_RUN,TNT_TAG->Material.TNT;case BLOCK_PARTY->Material.GREEN_CONCRETE;},g.title,"event setup "+g.key);pl.openInventory(m.inv);}
    void arenaMenu(Player pl,Game g){Menu m=newMenu("SideEvent | Arenas",54);var section=p.arenas.getConfigurationSection("arenas."+g.key);int i=0;if(section!=null)for(String name:section.getKeys(false)){if(i>=45)break;add(m,i++,Material.MAP,name,"event arena edit "+g.key+" "+name);}add(m,49,Material.PAPER,"Create via /event arena create "+g.key+" <name>","event help");pl.openInventory(m.inv);}
    void menu(Player pl){
        Draft d=draft(pl);Menu m=newMenu("SideEvent | "+d.name,36);
        add(m,10,Material.WOODEN_AXE,"Get selection wand","event wand");
        add(m,11,Material.GRASS_BLOCK,"Arena bounds "+regionState(d,"bounds"),"event region bounds");
        add(m,12,Material.LIGHT_BLUE_WOOL,"Spawn region "+regionState(d,"spawn-region"),"event region spawn");
        add(m,13,Material.ENDER_PEARL,"Spawn point "+pointState(d,"spawn"),"event setspawn");
        add(m,14,Material.SPYGLASS,"Spectator point "+pointState(d,"spectator"),"event setspectator");
        add(m,15,Material.LIME_WOOL,"Gameplay start "+pointState(d,"start-point"),"event setstart");
        if(d.game!=Game.TNT_TAG){
            String label=switch(d.game){case RED_LIGHT_GREEN_LIGHT->"Finish region";case MUSICAL_CHAIRS->"Minecart spawn region";case TNT_RUN->"TNT Run floor region";case BLOCK_PARTY->"Color floor region";default->"Special region";};
            Material icon=switch(d.game){case RED_LIGHT_GREEN_LIGHT->Material.GOLD_BLOCK;case MUSICAL_CHAIRS->Material.MINECART;case TNT_RUN->Material.TNT;case BLOCK_PARTY->Material.GREEN_CONCRETE;default->Material.PAPER;};
            add(m,16,icon,label+" "+regionState(d,"special"),"event region "+Arena.specialName(d.game));
        }
        add(m,21,Material.BOOK,"Setup progress | Selecting: "+regionLabel(d),"event setupstatus");
        add(m,22,Material.EMERALD,"Validate arena","event validate");
        add(m,23,Material.PAPER,"Min/max and rewards via commands","event help");
        pl.openInventory(m.inv);
    }
    @EventHandler public void gui(InventoryClickEvent e){if(!(e.getView().getTopInventory().getHolder() instanceof Menu m))return;e.setCancelled(true);if(!(e.getWhoClicked() instanceof Player pl)||p.protectedPlayer(pl)||!pl.hasPermission("sideevent.setup"))return;String action=m.actions.get(e.getRawSlot());if(action!=null)Bukkit.getScheduler().runTask(p,()->{if(pl.isOnline()){pl.closeInventory();pl.performCommand(action);}});}
    @EventHandler public void guiDrag(InventoryDragEvent e){if(e.getView().getTopInventory().getHolder() instanceof Menu)e.setCancelled(true);}
    @Override public List<String> onTabComplete(CommandSender s,Command c,String alias,String[] args){List<String> out=new ArrayList<>();if(s instanceof Player pl&&p.protectedPlayer(pl))return args.length==1?List.of("leave"):List.of();if(args.length==1){out.addAll(List.of("join","leave","status","help"));if(s.hasPermission("sideevent.admin")||s.hasPermission("sideevent.setup"))out.addAll(List.of("setup","arena","wand","region","setpos1","setpos2","setspawn","setspectator","setstart","clearstart","clearspawnregion","setupstatus","validate","save","cancel"));if(s.hasPermission("sideevent.start"))out.addAll(List.of("start","forcestart"));if(s.hasPermission("sideevent.stop"))out.add("stop");if(s.hasPermission("sideevent.reload"))out.add("reload");if(s.hasPermission("sideevent.reward"))out.add("reward");if(s.hasPermission("sideevent.admin"))out.add("recover");}else if(args.length==2&&Set.of("start","setup").contains(args[0])||args.length==3&&Set.of("arena","reward").contains(args[0]))for(Game g:Game.values())out.add(g.key);else if(args.length==2&&args[0].equals("arena"))out.addAll(List.of("create","edit","delete","list","enable","disable","setmin","setmax"));else if(args.length==2&&args[0].equals("region")){out.addAll(List.of("bounds","spawn"));if(s instanceof Player pl){Draft d=drafts.get(pl.getUniqueId());if(d!=null&&d.game!=Game.TNT_TAG)out.addAll(List.of(Arena.specialName(d.game),"special"));}}else if(args.length==2&&args[0].equals("reward"))out.addAll(List.of("set","add","remove","list"));String q=args[args.length-1].toLowerCase(Locale.ROOT);return out.stream().filter(x->x.startsWith(q)).toList();}
}
