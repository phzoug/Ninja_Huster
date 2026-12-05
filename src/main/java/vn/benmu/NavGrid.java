package vn.benmu;

import java.util.*;
import vn.benmu.model.Vec;
import vn.benmu.world.WorldMap;

/** Player-radius occupancy, connected components and A* on the same collision function as movement. */
final class NavGrid {
    static final int STEP=4;
    private static final double RADIUS=4;
    private final WorldMap map;
    private final int width,height;
    private final int[] region;
    private final byte[] links;
    private record Entry(int node,int score) {}
    record Path(List<Vec> points,double distance) {}

    NavGrid(WorldMap map) {
        this.map=map;
        width=map.width*16/STEP;
        height=map.height*16/STEP;
        region=new int[width*height];
        links=new byte[region.length];
        for(int i=0;i<region.length;i++) if(map.passable(point(i),RADIUS,false)) region[i]=-1;
        for(int i=0;i<region.length;i++) if(region[i]==-1) {
            for(int dir:new int[]{0,1}) {
                int next=neighbor(i,dir);
                if(next>=0&&region[next]==-1&&line(point(i),point(next))) {
                    links[i]|=(byte)(1<<dir);
                    links[next]|=(byte)(1<<(dir+2));
                }
            }
        }
        int id=0;
        int[] queue=new int[region.length];
        for(int i=0;i<region.length;i++) if(region[i]==-1) {
            int head=0,tail=0;
            region[i]=++id;
            queue[tail++]=i;
            while(head<tail) {
                int node=queue[head++];
                for(int d=0;d<4;d++) if((links[node]&(1<<d))!=0) {
                    int next=neighbor(node,d);
                    if(region[next]!=-1) continue;
                    region[next]=id;
                    queue[tail++]=next;
                }
            }
        }
    }
    private int neighbor(int i,int dir) {
        return switch(dir) {
            case 0 -> i%width+1<width?i+1:-1;
            case 1 -> i/width+1<height?i+width:-1;
            case 2 -> i%width>0?i-1:-1;
            default -> i/width>0?i-width:-1;
        };
    }
    private Vec point(int i) { return new Vec((i%width)*STEP,(i/width)*STEP); }
    int component(Vec p) {
        int i=connectedNode(p);
        return i<0?0:region[i];
    }
    private int connectedNode(Vec p) {
        if(!map.passable(p,RADIUS,false)) return -1;
        int gx=(int)Math.round(p.x()/STEP),gy=(int)Math.round(p.y()/STEP);
        int nearest=-1;
        double distance=Double.MAX_VALUE;
        for(int y=Math.max(0,gy-2);y<=Math.min(height-1,gy+2);y++)
            for(int x=Math.max(0,gx-2);x<=Math.min(width-1,gx+2);x++) {
                int i=y*width+x;
                if(region[i]==0) continue;
                double d=p.distance(point(i));
                if(d<distance&&line(p,point(i))) { nearest=i;distance=d; }
            }
        return nearest;
    }
    boolean reachable(int group,Vec target,double radius) {
        return targetNode(group,target,radius)>=0;
    }
    private int targetNode(int group,Vec target,double radius) {
        if(group==0) return -1;
        int gx=(int)Math.round(target.x()/STEP),gy=(int)Math.round(target.y()/STEP);
        int scan=(int)Math.ceil(radius/STEP);
        int nearest=-1;double min=radius;
        for(int y=Math.max(0,gy-scan);y<=Math.min(height-1,gy+scan);y++)
            for(int x=Math.max(0,gx-scan);x<=Math.min(width-1,gx+scan);x++) {
                int i=y*width+x;
                if(region[i]!=group) continue;
                double d=target.distance(point(i));
                if(d<=min) { nearest=i;min=d; }
            }
        return nearest;
    }
    boolean line(Vec a,Vec b) {
        Vec delta=b.sub(a);
        int samples=Math.max(1,(int)Math.ceil(delta.length()/2));
        for(int i=1;i<=samples;i++) if(!map.passable(a.add(delta.mul((double)i/samples)),RADIUS,false)) return false;
        return true;
    }
    Optional<Path> path(Vec start,Vec target,double radius) {
        int source=connectedNode(start);
        if(source<0) return Optional.empty();
        int goal=targetNode(region[source],target,radius);
        if(goal<0) return Optional.empty();
        if(start.distance(target)<=radius&&line(start,point(goal))) return Optional.of(new Path(List.of(start),0));
        if(line(start,point(goal))) return Optional.of(new Path(List.of(start,point(goal)),start.distance(point(goal))));
        int[] parent=new int[region.length],distance=new int[region.length];
        Arrays.fill(parent,-1);Arrays.fill(distance,Integer.MAX_VALUE);
        PriorityQueue<Entry> queue=new PriorityQueue<>(Comparator.comparingInt(Entry::score));
        distance[source]=0;
        queue.add(new Entry(source,heuristic(source,goal)));
        while(!queue.isEmpty()) {
            Entry entry=queue.remove();
            int node=entry.node();
            if(entry.score()!=distance[node]+heuristic(node,goal)) continue;
            if(node==goal) return Optional.of(smooth(start,goal,parent));
            for(int d=0;d<4;d++) if((links[node]&(1<<d))!=0) {
                int next=neighbor(node,d);
                int cost=distance[node]+1;
                if(cost>=distance[next]) continue;
                distance[next]=cost;parent[next]=node;
                queue.add(new Entry(next,cost+heuristic(next,goal)));
            }
        }
        return Optional.empty();
    }
    private int heuristic(int a,int b) { return Math.abs(a%width-b%width)+Math.abs(a/width-b/width); }
    private Path smooth(Vec origin,int goal,int[] parent) {
        var raw=new ArrayList<Vec>();
        for(int i=goal;i>=0;i=parent[i]) raw.add(point(i));
        raw.add(origin);
        Collections.reverse(raw);
        var points=new ArrayList<Vec>();
        points.add(origin);
        double distance=0;
        for(int at=0;at<raw.size()-1;) {
            Vec from=raw.get(at);
            int next=at+1;
            for(int i=at+2;i<Math.min(raw.size(),at+48);i++) {
                if(!line(from,raw.get(i))) break;
                next=i;
            }
            Vec to=raw.get(next);
            if(!from.equals(to)) { points.add(to);distance+=from.distance(to); }
            at=next;
        }
        return new Path(List.copyOf(points),distance);
    }
}
