package vn.benmu;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import vn.benmu.model.Vec;
import vn.benmu.world.WorldMap;

/** Draws pixel-scale navigation cues on existing game art and an abstract terrain minimap. */
final class NavigationRenderer {
    private static final Color MAIN=new Color(255,217,128), SIDE=new Color(133,235,196);
    private static final Color FRAME=new Color(17,31,31,224);
    private static final int WIDTH=WorldRenderer.WIDTH, HEIGHT=WorldRenderer.HEIGHT;
    private final Assets assets;
    private final Map<String,BufferedImage> terrain=new HashMap<>();

    NavigationRenderer(Assets assets) { this.assets=assets; }

    void draw(Graphics2D graphics,GameSession game,Vec camera,NavigationSystem.Mode mode,boolean debug) {
        if(mode==NavigationSystem.Mode.OFF&&!debug) return;
        var g=(Graphics2D)graphics.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        NavigationSystem.Guide guide=game.navigation.current();
        Color ink=game.navigation.tracker.selected().equals("main")?MAIN:SIDE;
        boolean fight=game.enemies().stream().anyMatch(e->e.alive()&&e.engaged()&&e.definition.boss());
        if(guide!=null&&guide.route()!=null&&(mode!=NavigationSystem.Mode.OFF||debug)) {
            if(debug) routeOverlay(g,camera,guide,ink);
            if(!fight&&mode!=NavigationSystem.Mode.OFF) drawWaypoint(g,game,guide,camera,mode,ink);
        }
        if(mode==NavigationSystem.Mode.FULL||debug) minimap(g,game,guide,ink);
        g.dispose();
    }
    private void drawWaypoint(Graphics2D g,GameSession game,NavigationSystem.Guide guide,Vec camera,NavigationSystem.Mode mode,Color ink) {
        Vec p=game.player().position().sub(camera);
        Vec target=guide.marker().sub(camera);
        Vec waypoint=guide.waypoint()==null?null:guide.waypoint().sub(camera);
        double remaining=guide.route().local().distance();
        if((waypoint==null||remaining<24)&&inside(target,16)) {
            Vec icon=target.add(new Vec(0,guide.markerKind()==QuestTracker.Kind.FIGHT?-42:-24));
            g.setColor(FRAME);g.fillRect(px(icon.x())-7,px(icon.y())-8,14,13);
            g.setColor(ink);g.drawRect(px(icon.x())-7,px(icon.y())-8,13,12);
            icon(g,guide.markerKind().icon,icon,9);
            g.fillRect(px(icon.x())-1,px(icon.y())+5,3,2);
        } else if(waypoint!=null) {
            Vec direction=waypoint.sub(p).unit();
            if(direction.length()==0) return;
            if(!inside(waypoint,14)) {
                Vec pointer=edge(p,waypoint);
                arrow(g,pointer,direction,ink);
            } else {
                Vec hint=p.add(direction.mul(Math.min(34,p.distance(waypoint))));
                if(mode==NavigationSystem.Mode.FULL) {
                    g.setColor(ink);
                    for(int d=15;d<Math.min(30,p.distance(hint)-4);d+=5) {
                        Vec at=p.add(direction.mul(d));g.fillRect(px(at.x()),px(at.y()),2,2);
                    }
                }
                arrow(g,hint,direction,ink);
            }
        }
    }
    private static Vec edge(Vec source,Vec target) {
        Vec a=new Vec(Math.clamp(source.x(),17,WIDTH-18),Math.clamp(source.y(),17,HEIGHT-22));
        Vec d=target.sub(a);
        double x=d.x()>0?(WIDTH-17-a.x())/d.x():d.x()<0?(17-a.x())/d.x():Double.POSITIVE_INFINITY;
        double y=d.y()>0?(HEIGHT-20-a.y())/d.y():d.y()<0?(17-a.y())/d.y():Double.POSITIVE_INFINITY;
        Vec p=a.add(d.mul(Math.min(x,y)));
        // Keep the upper-right navigation card clear.
        if(p.x()>WIDTH-105&&p.y()<80) return new Vec(WIDTH-112,Math.max(16,p.y()));
        return p;
    }
    private static boolean inside(Vec p,int margin) {
        return p.x()>margin&&p.x()<WIDTH-margin&&p.y()>margin&&p.y()<HEIGHT-margin;
    }
    private void arrow(Graphics2D g,Vec at,Vec dir,Color ink) {
        var arrow=assets.image("arrow");
        var copy=(Graphics2D)g.create();copy.translate(px(at.x()),px(at.y()));copy.rotate(dir.angle());
        copy.setColor(FRAME);copy.fillRect(-8,-4,17,9);
        copy.setColor(ink);copy.fillRect(-10,-1,2,3);
        copy.drawImage(arrow,-6,-2,13,5,null);
        copy.dispose();
    }
    private void icon(Graphics2D g,String id,Vec p,int size) {
        var image=assets.image(id);
        int w=id.equals("chest")?image.getWidth()/2:image.getWidth();
        int h=image.getHeight();
        double scale=Math.min(size/(double)w,size/(double)h);
        int dx=Math.max(1,px(w*scale)),dy=Math.max(1,px(h*scale)),x=px(p.x())-dx/2,y=px(p.y())-dy/2;
        g.drawImage(image,x,y,x+dx,y+dy,0,0,w,h,null);
    }
    private void minimap(Graphics2D g,GameSession game,NavigationSystem.Guide guide,Color ink) {
        int left=WIDTH-102,top=7;
        g.setColor(FRAME);g.fillRect(left,top,95,64);
        g.setColor(new Color(90,121,108));g.drawRect(left,top,94,63);
        WorldMap map=game.map();
        double scale=Math.min(86.0/(map.width*16),55.0/(map.height*16));
        int w=px(map.width*16*scale),h=px(map.height*16*scale);
        Vec origin=new Vec(left+(95-w)/2.0,top+(64-h)/2.0);
        g.drawImage(terrain.computeIfAbsent(map.id,id->terrain(map)),px(origin.x()),px(origin.y()),w,h,null);
        for(var gate:game.data.navigationGraph().exits(map.id)) {
            if(!game.progress().allows(gate.site().hidden())) continue;
            Vec position=origin.add(gate.site().position().mul(scale));
            g.setColor(game.data.navigationGraph().open(game,gate)?new Color(172,171,130):new Color(192,103,103));
            g.drawRect(px(position.x())-1,px(position.y())-1,2,2);
        }
        g.setColor(new Color(140,190,169));
        for(var npc:map.npcs()) if(!npc.creature()&&!npc.id().equals("froglet")) {
            Vec position=origin.add(npc.position().mul(scale));
            g.fillRect(px(position.x())-1,px(position.y())-1,2,2);
        }
        if(guide!=null&&guide.route()!=null) {
            var path=guide.route().local().points();
            g.setColor(new Color(ink.getRed(),ink.getGreen(),ink.getBlue(),170));
            for(int i=1;i<path.size();i++) {
                Vec a=origin.add(path.get(i-1).mul(scale)),b=origin.add(path.get(i).mul(scale));
                g.drawLine(px(a.x()),px(a.y()),px(b.x()),px(b.y()));
            }
            Vec target=origin.add(guide.marker().mul(scale));
            g.setColor(ink);g.drawRect(px(target.x())-3,px(target.y())-3,6,6);
        }
        Vec p=origin.add(game.player().position().mul(scale));
        Vec tip=p.add(game.player().direction().mul(6));
        g.setColor(Color.WHITE);g.fillRect(px(p.x())-1,px(p.y())-1,3,3);
        g.drawLine(px(p.x()),px(p.y()),px(tip.x()),px(tip.y()));
    }
    private static BufferedImage terrain(WorldMap map) {
        var image=new BufferedImage(map.width,map.height,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<map.height;y++) for(int x=0;x<map.width;x++) {
            Vec p=Vec.tile(x,y);
            int color=switch(map.surface(p)) {
                case 2 -> 0x294d63; case 4 -> 0x1e292b; case 3 -> 0xae8e64;
                case 1,5 -> 0x788580; default -> 0x415d4c;
            };
            if(map.surface(p)!=2&&map.surface(p)!=4&&!map.passable(p,4,false)) color=0x31423d;
            image.setRGB(x,y,color);
        }
        return image;
    }
    private static void routeOverlay(Graphics2D g,Vec camera,NavigationSystem.Guide guide,Color ink) {
        g.setColor(ink);
        var points=guide.route().local().points();
        for(int i=1;i<points.size();i++) {
            Vec a=points.get(i-1).sub(camera),b=points.get(i).sub(camera);
            g.drawLine(px(a.x()),px(a.y()),px(b.x()),px(b.y()));
            g.drawRect(px(b.x())-2,px(b.y())-2,4,4);
        }
    }
    private static int px(double n) { return (int)Math.round(n); }
}
