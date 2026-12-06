package id.sideevent;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.configuration.file.YamlConfiguration;
import java.util.*;
import java.io.*;

final class ArenaJournal {
    private final SideEvent plugin; private final File file;
    private final Map<Block,String> original=new LinkedHashMap<>();
    ArenaJournal(SideEvent p){plugin=p;file=new File(p.getDataFolder(),"arena-recovery.yml");}
    boolean pending(){return file.exists();}
    void prepare(Collection<Block> blocks) throws IOException {
        if(pending())throw new IOException("Previous arena recovery pending");
        original.clear(); YamlConfiguration y=new YamlConfiguration(); List<Map<String,Object>> list=new ArrayList<>();
        for(Block b:blocks){if(b.getState() instanceof TileState)throw new IOException("Block entities not allowed in mutable floor"); String d=b.getBlockData().getAsString(); original.put(b,d); list.add(Map.of("world",b.getWorld().getName(),"x",b.getX(),"y",b.getY(),"z",b.getZ(),"data",d));}
        if(!list.isEmpty()){y.set("blocks",list); Files.write(file,y);}
    }
    boolean recover(){
        if(!pending()){original.clear();return true;}
        try{
            YamlConfiguration y=Files.read(file); List<Map<?,?>> list=y.getMapList("blocks"); Map<Block,org.bukkit.block.data.BlockData> parsed=new LinkedHashMap<>(); Set<World> worlds=new HashSet<>();
            if(list.isEmpty())throw new IOException("Invalid arena journal");
            for(Map<?,?> m:list){World w=Bukkit.getWorld((String)m.get("world"));if(w==null)throw new IOException("World not loaded: "+m.get("world"));Block b=w.getBlockAt(((Number)m.get("x")).intValue(),((Number)m.get("y")).intValue(),((Number)m.get("z")).intValue());parsed.put(b,Bukkit.createBlockData((String)m.get("data")));worlds.add(w);}
            for(var e:parsed.entrySet())if(!e.getKey().getBlockData().equals(e.getValue()))e.getKey().setBlockData(e.getValue(),false);
            for(World w:worlds)w.save(); java.nio.file.Files.delete(file.toPath()); original.clear();return true;
        }catch(Exception e){plugin.getLogger().severe("Arena recovery failed: "+e);return false;}
    }
}
