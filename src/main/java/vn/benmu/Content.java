package vn.benmu;

import java.io.IOException;
import java.util.*;
import vn.benmu.combat.*;
import vn.benmu.model.Player;
import vn.benmu.world.*;
import static vn.benmu.world.Tables.*;

final class Content {
    record Story(String title,String face,List<String> lines) {}
    record Proof(String flag,Story story) {}
    record Goal(String title,String help) {}
    record Clip(String art,int width,int height,int frames,double fps,boolean directional) {}
    record Commodity(String name,String icon,String flag,int cost) {}
    final Registry<WorldMap> maps;
    private final WorldGraph navigationGraph;
    final Registry<Player.Hero> heroes;
    final Registry<Weapon> weapons;
    final Registry<Enemy.Definition> enemies;
    final Registry<Story> dialogue,endings;
    final Registry<Proof> proofs;
    final Registry<Goal> goals;
    final Registry<String> assets,music;
    final Map<String,Map<String,Clip>> clips=new HashMap<>();
    final List<String[]> clans;
    final Registry<String[]> caches,guides;
    final Map<String,Commodity> shop=new LinkedHashMap<>();
    final Map<String,String> items=new LinkedHashMap<>();

    Content() throws IOException {
        var poses=new Registry<>(read("poses"),WeaponPose::parse);
        weapons=new Registry<>(read("weapons"),r->Weapon.create(Weapon.Definition.parse(r),poses.get(r[0])));
        maps=new Registry<>(read("maps"),WorldMap::load);
        heroes=new Registry<>(read("heroes"),Player.Hero::parse);
        enemies=new Registry<>(read("enemies"),Enemy.Definition::parse);
        dialogue=new Registry<>(read("story"),r->new Story(r[1],r[2],tail(r,3)));
        endings=new Registry<>(read("endings"),r->new Story(r[1],"",tail(r,2)));
        proofs=new Registry<>(read("proofs"),r->new Proof(r[1],new Story(r[2],"",tail(r,3))));
        goals=new Registry<>(read("goals"),r->new Goal(r[1],r[2]));
        assets=new Registry<>(read("assets"),r->r[1]); music=new Registry<>(read("music"),r->r[1]);
        caches=new Registry<>(read("cache"),r->r);
        clans=read("clans");guides=new Registry<>(read("guides"),r->r);
        for(var row:read("shop")) shop.put(row[0],new Commodity(row[1],row[2],row[3],integer(row[4])));
        for(var r:read("clips")) clips.computeIfAbsent(r[0],id->new HashMap<>()).put(r[1],
            new Clip(r[6],integer(r[2]),integer(r[3]),integer(r[4]),number(r[5]),r[7].equals("directional")));
        shop.put("twinBow",new Commodity("Cung sừng","twinBow","twinBought",16));
        shop.put("clayBomb",new Commodity("Hỏa cầu đất","clayBomb","bombBought",12));
        weapons.values().forEach(w->items.put(w.definition().id(),w.definition().icon()));
        items.put("coins","coin");items.put("ration","rice");items.put("letter","letter");items.put("bell","bell");
        items.put("talisman","talisman");items.put("necklace","necklace");items.put("feather","feather");items.put("cup","cup");
        caches.values().forEach(r->items.put(r[2],r[2]));
        enemies.values().stream().filter(e->!e.reward().isBlank()).forEach(e->items.put(e.reward(),e.reward()));
        for(var map:maps.values()) {
            for(var spawn:map.enemies()) enemies.get(spawn.id());
            for(var entry:map.sites()) if(!entry.destination().isBlank()) maps.get(entry.destination());
        }
        navigationGraph=new WorldGraph(this);
    }
    WorldGraph navigationGraph() { return navigationGraph; }
    private static List<String> tail(String[] r,int i) { return List.of(Arrays.copyOfRange(r,i,r.length)); }
}
