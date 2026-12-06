package id.sideevent;
import org.bukkit.*;import org.bukkit.block.Block;import org.bukkit.boss.BarColor;import org.bukkit.entity.*;import java.util.*;
final class Chairs extends EventSession.Mode {
    enum Phase{MUSIC,SEATING,BREAK} Phase phase;long end,duration;String music;
    final List<Location> spots=new ArrayList<>();final Map<UUID,Minecart> carts=new LinkedHashMap<>();final Map<UUID,UUID> seated=new LinkedHashMap<>();boolean removing;
    Chairs(EventSession s){super(s);}
    @Override void start(){for(Block b:s.arena.special().blocks(s.plugin.floorLimit())){Location l=b.getLocation().add(.5,0,.5);if(b.isPassable()&&b.getRelative(0,1,0).isPassable()&&b.getRelative(0,-1,0).getType().isSolid())spots.add(l);}if(selectSpots(chairCount()).size()<chairCount())throw new IllegalArgumentException("Chair region has too few safe positions");music=s.str("music","minecraft:music_disc.cat");music();}
    int chairCount(){int n=s.alive.size();double survive=1-Math.max(1,Math.min(99,s.decimal("elimination-percentage",50)))/100;return Math.max(1,Math.min(n-1,(int)Math.floor(n*survive)));}
    List<Location> selectSpots(int count){List<Location> pool=new ArrayList<>(spots),out=new ArrayList<>();Collections.shuffle(pool,random);double d=Math.max(1,s.decimal("chair-distance",2));for(Location loc:pool){if(out.stream().allMatch(other->other.distanceSquared(loc)>=d*d))out.add(loc);if(out.size()==count)break;}return out;}
    void music(){clear();phase=Phase.MUSIC;duration=20L*range("music-min","music-max",5,15);end=s.tick+duration;s.sound(music);bar("Music playing",BarColor.GREEN,end,duration);}
    void seat(){for(Player p:s.players())p.stopSound(music);phase=Phase.SEATING;duration=20L*Math.max(1,s.num("seating-time",5));end=s.tick+duration;List<Location> selected=selectSpots(chairCount());if(selected.size()<chairCount())throw new IllegalStateException("Not enough chair spots");for(Location l:selected){Minecart cart=l.getWorld().spawn(l,Minecart.class);cart.setGravity(false);cart.setPersistent(false);cart.setInvulnerable(true);cart.setMaxSpeed(0);cart.addScoreboardTag("sideevent-cart");carts.put(cart.getUniqueId(),cart);}bar("Find a minecart!",BarColor.RED,end,duration);}
    void resolve(){Set<UUID> safe=new HashSet<>();for(var e:seated.entrySet()){Player pl=Bukkit.getPlayer(e.getKey());if(pl!=null&&pl.getVehicle()!=null&&pl.getVehicle().getUniqueId().equals(e.getValue()))safe.add(e.getKey());}clear();List<UUID> losers=new ArrayList<>(s.alive);losers.removeAll(safe);losers.sort(Comparator.comparingLong((UUID u)->s.seatOrder.getOrDefault(u,Long.MAX_VALUE)).reversed());for(UUID id:losers)s.eliminate(id);phase=Phase.BREAK;duration=20L*Math.max(1,s.num("round-break",3));end=s.tick+duration;}
    @Override void tick(){if(s.tick>=end){switch(phase){case MUSIC->seat();case SEATING->resolve();case BREAK->music();}}if(s.tick%20==0)bar(switch(phase){case MUSIC->"Music playing";case SEATING->"Find a minecart!";case BREAK->"Next round";},phase==Phase.SEATING?BarColor.RED:BarColor.GREEN,end,duration);}
    @Override boolean enter(Player p,Vehicle v){UUID u=p.getUniqueId();if(phase!=Phase.SEATING||!carts.containsKey(v.getUniqueId())||!s.alive.contains(u)||seated.containsKey(u)||seated.containsValue(v.getUniqueId())||!v.getPassengers().isEmpty())return false;seated.put(u,v.getUniqueId());s.seatOrder.put(u,System.nanoTime());return true;}
    @Override boolean exit(Player p,Vehicle v){return removing||!seated.containsKey(p.getUniqueId());}
    @Override void removed(UUID u){seated.remove(u);}
    void clear(){removing=true;for(Minecart c:carts.values()){c.eject();c.remove();}carts.clear();seated.clear();removing=false;}
    @Override void stop(){for(Player p:s.players())if(music!=null)p.stopSound(music);clear();}
}
