package id.sideevent;

import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;

record Arena(Game game, String name, Region bounds, Region special, Location spawn, Location spectator, int min, int max) {
    static Arena read(SideEvent plugin, Game game, String name, ConfigurationSection s) {
        if(s==null||!s.getBoolean("enabled",true)) throw new IllegalArgumentException("Arena missing or disabled");
        Region bounds=Region.read(s,"bounds"), special=Region.read(s,"special");
        Location spawn=s.getLocation("spawn"), spectator=s.getLocation("spectator");
        int min=s.getInt("min-players",plugin.number(game,"min-players",4)), max=s.getInt("max-players",plugin.number(game,"max-players",32));
        if(min<2||max<min||max>500) throw new IllegalArgumentException("Invalid min/max players (2..500)");
        if(bounds==null||!bounds.world().equals(plugin.getConfig().getString("world","events"))||!bounds.contains(spawn)||!bounds.contains(spectator)) throw new IllegalArgumentException("Set bounds, spawn, spectator inside event world");
        if(game!=Game.TNT_TAG && special==null) throw new IllegalArgumentException("Set special region");
        if(special!=null && (!special.world().equals(bounds.world())||special.x1()<bounds.x1()||special.y1()<bounds.y1()||special.z1()<bounds.z1()||special.x2()>bounds.x2()||special.y2()>bounds.y2()||special.z2()>bounds.z2())) throw new IllegalArgumentException("Special region must be inside arena bounds");
        if(game==Game.TNT_RUN && special.y1()<=bounds.y1()) throw new IllegalArgumentException("TNT Run needs room below lowest floor inside bounds");
        if(game==Game.BLOCK_PARTY && special.y1()!=special.y2()) throw new IllegalArgumentException("Block Party floor must be one block high");
        if(game==Game.MUSICAL_CHAIRS && special.y1()!=special.y2()) throw new IllegalArgumentException("Chair region must be one block high (air above floor)");
        return new Arena(game,name,bounds,special,spawn,spectator,min,max);
    }
}
