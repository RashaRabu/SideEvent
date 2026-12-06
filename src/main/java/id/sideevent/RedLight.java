package id.sideevent;
import org.bukkit.*;import org.bukkit.boss.BarColor;import org.bukkit.entity.Player;import java.util.*;
final class RedLight extends EventSession.Mode {
    boolean red;long phase, duration, grace;final Map<UUID,Location> anchors=new HashMap<>();
    RedLight(EventSession s){super(s);}
    @Override void start(){green();}
    void green(){red=false;duration=20L*range("green-min","green-max",3,7);phase=s.tick+duration;anchors.clear();s.sound(s.str("green-sound","minecraft:block.note_block.pling"));bar("GREEN LIGHT - RUN",BarColor.GREEN,phase,duration);}
    void red(){red=true;duration=20L*range("red-min","red-max",2,5);phase=s.tick+duration;grace=s.tick+(Math.max(0,s.num("grace-ms",350))+49)/50;anchors.clear();s.sound(s.str("red-sound","minecraft:block.note_block.bass"));bar("RED LIGHT - STOP",BarColor.RED,phase,duration);}
    @Override void tick(){if(s.tick>=phase){if(red)green();else red();}if(red&&s.tick>=grace)for(Player p:s.players())anchors.putIfAbsent(p.getUniqueId(),p.getLocation());if(s.tick%20==0)bar(red?"RED LIGHT - STOP":"GREEN LIGHT - RUN",red?BarColor.RED:BarColor.GREEN,phase,duration);}
    @Override void move(Player p,Location from,Location to){if(red&&s.tick>=grace){Location anchor=anchors.computeIfAbsent(p.getUniqueId(),u->from.clone());double tolerance=Math.max(0.01,s.decimal("tolerance",0.12));if(anchor.distanceSquared(to)>tolerance*tolerance){s.eliminate(p.getUniqueId());return;}}if(s.arena.special().contains(to))s.reach(p);}
    @Override void timeout(){s.alive.clear();s.eliminated.clear();}
}
