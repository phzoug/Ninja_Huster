package vn.benmu;

import java.util.*;
import vn.benmu.model.Vec;
import vn.benmu.world.WorldMap;

/** Directed exits. BFS searches walkable components rather than only map names. */
final class WorldGraph {
    record Gate(String from,WorldMap.Site site) {
        String to() { return site.destination(); }
    }
    record Route(List<Gate> gates,NavGrid.Path local) {}
    private record Zone(String map,int component) {}
    private record Node(Zone zone,Vec arrival,List<Gate> gates) {}
    private final Content content;
    private final Map<String,NavGrid> grids=new HashMap<>();
    private final Map<String,List<Gate>> graph=new LinkedHashMap<>();

    WorldGraph(Content content) {
        this.content=content;
        for(var map:content.maps.values()) {
            grids.put(map.id,new NavGrid(map));
            graph.put(map.id,map.sites().stream().filter(s->!s.destination().isEmpty()).map(s->new Gate(map.id,s)).toList());
        }
    }
    List<Gate> exits(String map) { return graph.getOrDefault(map,List.of()); }
    boolean open(GameSession game,Gate gate) {
        return game.progress().allows(gate.site().hidden())&&game.quests.blocked(gate.site()).isEmpty();
    }
    NavGrid grid(String id) { return grids.get(id); }

    Set<String> reachableMaps(GameSession game) {
        var found=new LinkedHashSet<String>();
        var queue=new ArrayDeque<String>();
        found.add(game.map().id);queue.add(game.map().id);
        while(!queue.isEmpty()) for(Gate exit:exits(queue.removeFirst()))
            if(open(game,exit)&&found.add(exit.to())) queue.addLast(exit.to());
        return found;
    }

    Optional<Route> route(GameSession game,String destination,Vec target,double radius) {
        return route(game,destination,target,radius,false);
    }
    Optional<Route> route(GameSession game,String destination,Vec target,double radius,boolean ignoreGates) {
        Vec pos=game.player().position();
        String map=game.map().id;
        Zone start=new Zone(map,grid(map).component(pos));
        if(start.component()==0) return Optional.empty();
        var queue=new ArrayDeque<Node>();
        var visited=new HashSet<Zone>();
        queue.add(new Node(start,pos,List.of())); visited.add(start);
        while(!queue.isEmpty()) {
            Node node=queue.removeFirst();
            Zone zone=node.zone();
            if(zone.map().equals(destination)&&grid(destination).reachable(zone.component(),target,radius)) {
                List<Gate> gates=node.gates();
                Vec local=gates.isEmpty()?target:gates.getFirst().site().position();
                double localRadius=gates.isEmpty()?radius:18;
                return grid(map).path(pos,local,localRadius).map(path->new Route(gates,path));
            }
            var candidates=exits(zone.map()).stream().sorted(Comparator.comparingDouble(g->g.site().position().distance(node.arrival()))).toList();
            for(Gate gate:candidates) {
                if(!ignoreGates&&!open(game,gate)) continue;
                if(!grid(zone.map()).reachable(zone.component(),gate.site().position(),18)) continue;
                WorldMap next=content.maps.get(gate.to());
                Vec arrival=next.nearest(gate.site().entry(),4,false);
                Zone neighbor=new Zone(next.id,grid(next.id).component(arrival));
                if(neighbor.component()==0||!visited.add(neighbor)) continue;
                var gates=new ArrayList<>(node.gates());
                gates.add(gate);queue.addLast(new Node(neighbor,arrival,List.copyOf(gates)));
            }
        }
        return Optional.empty();
    }
}
