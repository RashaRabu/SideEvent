package id.sideevent;
import org.bukkit.*;import org.bukkit.boss.BarColor;import org.bukkit.entity.Player;import org.bukkit.inventory.ItemStack;import org.bukkit.potion.*;import java.util.*;
final class TntTag extends EventSession.Mode {
    final Set<UUID> taggers=new HashSet<>();final Map<UUID,Long> transfers=new HashMap<>();long end,duration;
    TntTag(EventSession s){super(s);}
    @Override void start(){round();}
    void mark(UUID id,boolean value){Player p=Bukkit.getPlayer(id);if(value)taggers.add(id);else taggers.remove(id);if(p==null)return;p.getInventory().setHelmet(value?new ItemStack(Material.TNT):null);p.getInventory().setItemInMainHand(value?new ItemStack(Material.TNT):null);if(value)p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED,Integer.MAX_VALUE,Math.max(0,Math.min(5,s.num("tagger-speed-level",2)-1)),false,false));else p.removePotionEffect(PotionEffectType.SPEED);}
    void round(){for(UUID u:new ArrayList<>(taggers))mark(u,false);List<UUID> ids=new ArrayList<>(s.alive);Collections.shuffle(ids,random);int count=s.str("tagger-mode","percentage").equalsIgnoreCase("fixed")?s.num("fixed-taggers",3):(int)Math.ceil(ids.size()*s.decimal("tagger-percentage",20)/100);count=Math.max(1,Math.min(ids.size()-1,count));for(int i=0;i<count;i++)mark(ids.get(i),true);duration=20L*Math.max(3,s.num("round-duration",30));end=s.tick+duration;transfers.clear();}
    @Override boolean hit(Player a,Player b){UUID x=a.getUniqueId(),y=b.getUniqueId();if(!taggers.contains(x)||taggers.contains(y)||!s.alive.contains(y)||transfers.getOrDefault(x,0L)>s.tick||transfers.getOrDefault(y,0L)>s.tick)return false;mark(x,false);mark(y,true);long until=s.tick+Math.max(1,(s.num("transfer-cooldown-ms",500)+49)/50);transfers.put(x,until);transfers.put(y,until);return true;}
    @Override void tick(){if(taggers.isEmpty()&&s.alive.size()>1)round();if(s.tick>=end){for(UUID u:new ArrayList<>(taggers)){Player p=Bukkit.getPlayer(u);if(p!=null){p.playSound(p.getLocation(),"minecraft:entity.generic.explode",1,1);p.getWorld().spawnParticle(Particle.EXPLOSION,p.getLocation(),1);}s.eliminate(u);}if(s.alive.size()>1)round();}if(s.tick%20==0)bar("TNT Tag | Taggers: "+taggers.size(),BarColor.RED,end,duration);}
    @Override void removed(UUID u){if(taggers.contains(u))mark(u,false);}
    @Override void stop(){for(UUID u:new ArrayList<>(taggers))mark(u,false);}
}
