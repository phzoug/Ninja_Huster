package vn.benmu.world;

import vn.benmu.model.Vec;
import java.io.IOException;
import java.util.*;
import static vn.benmu.world.Tables.*;

public final class WorldMap {
    public record Tile(String art, int sx, int sy, int x, int y) {}
    public record Scenery(String art, int sx, int sy, int w, int h, int x, int y, double depth) {}
    public record Decoration(String id, Vec position, int variant, int direction) {}
    public record Spawn(String id, Vec position, boolean creature) {}
    public record Site(String id, String title, String kind, Vec position, String destination, Vec entry,
                       String gate, String hidden, String art, int sx, int sy, int post, String story, String guide, String clue) {}
    private record Block(double x, double y, double w, double h) {
        boolean overlaps(Vec p, double r) {
            return p.x()+r > x && p.x()-r < x+w && p.y()+r > y && p.y()-r < y+h;
        }
    }
    public final String id, title, music, lore, prerequisite, tint;
    public final double shade;
    public final int width, height;
    public final Vec start;
    private final int[][] surface;
    private final List<Tile> tiles = new ArrayList<>();
    private final List<Scenery> scenery = new ArrayList<>();
    private final List<Decoration> decorations = new ArrayList<>();
    private final List<Spawn> enemies = new ArrayList<>(), npcs = new ArrayList<>();
    private final List<Site> sites = new ArrayList<>();
    private final List<Block> blocks = new ArrayList<>();

    public WorldMap(String[] row, List<String[]> contents) {
        id=row[0]; title=row[1]; music=row[2];
        width=integer(row[3]); height=integer(row[4]); start=Vec.tile(integer(row[5]),integer(row[6]));
        tint=row[7]; shade=number(row[8]); lore=row[9]; prerequisite=row[10];
        if (width<4 || height<4) throw new IllegalArgumentException("Kích thước map: " + id);
        surface=new int[height][width];
        int line=0;
        for (String[] r : contents) {
            switch(r[0]) {
                case "surface" -> {
                    if(r.length != width+1 || line>=height) throw new IllegalArgumentException("Dòng địa hình sai: "+id);
                    for(int x=0;x<width;x++) surface[line][x]=integer(r[x+1]);
                    line++;
                }
                case "tile" -> tiles.add(new Tile(r[1],integer(r[2])*16,integer(r[3])*16,integer(r[4])*16,integer(r[5])*16));
                case "scenery" -> scenery.add(new Scenery(r[1],integer(r[2]),integer(r[3]),integer(r[4]),integer(r[5]),integer(r[6]),integer(r[7]),number(r[8])));
                case "block" -> blocks.add(new Block(number(r[1]),number(r[2]),number(r[3]),number(r[4])));
                case "effect" -> decorations.add(new Decoration(r[1],new Vec(number(r[2]),number(r[3])),integer(r[4]),integer(r[5])));
                case "npc", "foe" -> (r[0].equals("npc") ? npcs : enemies).add(new Spawn(r[1],new Vec(number(r[2]),number(r[3])),r.length>4&&r[4].equals("1")));
                case "object" -> sites.add(new Site(r[1],r[2],r[3],new Vec(number(r[4]),number(r[5])),r[6],
                    Vec.tile(integer(r[7]),integer(r[8])),r[9],r[10],r[11],integer(r[12]),integer(r[13]),integer(r[14]),r[15],r[16],r[17]));
                default -> throw new IllegalArgumentException("Dữ liệu bản đồ không hợp lệ: "+r[0]);
            }
        }
        if(line!=height) throw new IllegalArgumentException("Thiếu địa hình: "+id);
    }
    public static WorldMap load(String[] row) {
        try { return new WorldMap(row,read("map-"+row[0])); }
        catch(IOException e) { throw new java.io.UncheckedIOException(e); }
    }
    public List<Tile> tiles() { return Collections.unmodifiableList(tiles); }
    public List<Scenery> scenery() { return Collections.unmodifiableList(scenery); }
    public List<Decoration> decorations() { return Collections.unmodifiableList(decorations); }
    public List<Spawn> enemies() { return Collections.unmodifiableList(enemies); }
    public List<Spawn> npcs() { return Collections.unmodifiableList(npcs); }
    public List<Site> sites() { return Collections.unmodifiableList(sites); }
    public int surface(Vec p) {
        int x=(int)Math.floor(p.x()/16),y=(int)Math.floor(p.y()/16);
        return x>=0&&x<width&&y>=0&&y<height ? surface[y][x] : 4;
    }
    public boolean passable(Vec p, double radius, boolean air) {
        if(p.x()-radius<17 || p.y()-radius<17 || p.x()+radius>=width*16-17 || p.y()+radius>=height*16-17) return false;
        if(!air) for(double x:new double[]{-radius,radius}) for(double y:new double[]{-radius,radius}) {
            int tile=surface(p.add(new Vec(x,y)));
            if(tile==2||tile==4) return false;
        }
        for(Block block:blocks) if(block.overlaps(p,radius)) return false;
        return true;
    }
    public Vec slide(Vec origin, Vec delta, double r, boolean air, boolean ghost) {
        int count=Math.max(1,(int)Math.ceil(delta.length()/3));
        Vec step=delta.mul(1.0/count), current=origin;
        for(int i=0;i<count;i++) {
            Vec x=current.add(new Vec(step.x(),0));
            if(ghost ? x.x()>=0&&x.x()<width*16 : passable(x,r,air)) current=x;
            Vec y=current.add(new Vec(0,step.y()));
            if(ghost ? y.y()>=0&&y.y()<height*16 : passable(y,r,air)) current=y;
        }
        return current;
    }
    public boolean clear(Vec a, Vec b) {
        Vec span=b.sub(a);
        int count=(int)Math.ceil(span.length()/4);
        for(int i=1;i<=count;i++) if(!passable(a.add(span.mul((double)i/count)),1,true)) return false;
        return true;
    }
    public Vec nearest(Vec p, double r, boolean air) {
        if(passable(p,r,air)) return p;
        for(int radius=4;radius<=192;radius+=4)
            for(int i=0;i<32;i++) {
                Vec q=p.add(Vec.polar(i*Math.PI/16).mul(radius));
                if(passable(q,r,air)) return q;
            }
        if(passable(start,r,air)) return start;
        throw new IllegalArgumentException("Không có vị trí hợp lệ trong "+title);
    }
}
