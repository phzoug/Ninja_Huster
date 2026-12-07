package vn.benmu;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import vn.benmu.combat.*;
import vn.benmu.model.*;
import vn.benmu.world.WorldMap;

final class WorldRenderer {
    static final int WIDTH=384,HEIGHT=224;
    record Debug(boolean hitbox,boolean ai,boolean anchors,boolean terrain) {}
    private final Assets assets;
    private final Map<String,BufferedImage> grounds=new HashMap<>();
    private Vec camera=Vec.ZERO;
    private record RenderEntry(double depth,Runnable paint) {}
    WorldRenderer(Assets assets) { this.assets=assets; }
    Vec camera() { return camera; }
    void draw(Graphics2D target,GameSession game,Debug debug) {
        Graphics2D g=(Graphics2D)target.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        WorldMap map=game.map();Vec p=game.player().position();
        int cx=(int)Math.round(Math.clamp(p.x()-WIDTH/2.0,0,Math.max(0,map.width*16-WIDTH)));
        int cy=(int)Math.round(Math.clamp(p.y()-HEIGHT/2.0,0,Math.max(0,map.height*16-HEIGHT)));
        camera=new Vec(cx,cy);
        g.setColor(new Color(13,24,21));g.fillRect(0,0,WIDTH,HEIGHT);
        g.translate(-cx,-cy);
        g.drawImage(grounds.computeIfAbsent(map.id,id->ground(map)),0,0,null);
        double now=game.time();
        for(var decor:map.decorations()) drawDecoration(g,decor,now);
        for(var zone:game.combat.zones()) drawZone(g,zone,now);
        for(var site:map.sites()) drawSite(g,game,site,now);
        for(var enemy:game.enemies()) if(enemy.alive()&&enemy.state()==Enemy.State.TELL) warning(g,enemy);
        List<RenderEntry> layers=new ArrayList<>();
        for(var prop:map.scenery()) if(visible(new Vec(prop.x(),prop.y()),90))
            layers.add(new RenderEntry(prop.depth(),()->region(g,prop.art(),prop.sx(),prop.sy(),prop.w(),prop.h(),prop.x(),prop.y())));
        for(var npc:map.npcs()) if(visible(npc.position(),35))
            layers.add(new RenderEntry(npc.position().y(),()->npc(g,npc,now)));
        for(var e:game.enemies()) if(e.alive()&&visible(e.position(),70))
            layers.add(new RenderEntry(e.position().y(),()->enemy(g,e,game.data,now)));
        layers.add(new RenderEntry(p.y(),()->player(g,game)));
        layers.sort(Comparator.comparingDouble(RenderEntry::depth));layers.forEach(e->e.paint().run());
        for(var item:game.pickups()) icon(g,game.data.items.get(item.item()),item.position().add(new Vec(0,-6+Math.sin(now*9)*2)));
        for(var shot:game.combat.shots()) projectile(g,shot);
        for(var fx:game.effects()) {
            int f=(int)Math.min(fx.frames()-1,(now-fx.start())/fx.life()*fx.frames());
            frame(g,fx.art(),fx.width(),fx.height(),Math.max(0,f),fx.position());
        }
        if(game.combat.ward()!=null) circle(g,game.combat.ward(),29,new Color(164,232,210,160),false);
        if(map.shade>0) {
            var c=Color.decode(map.tint);
            g.setColor(new Color(c.getRed(),c.getGreen(),c.getBlue(),(int)(map.shade*255)));
            g.fillRect(cx,cy,WIDTH,HEIGHT);
        }
        if(debug!=null) debug(g,game,debug);
        g.dispose();
    }
    private BufferedImage ground(WorldMap map) {
        var canvas=new BufferedImage(map.width*16,map.height*16,BufferedImage.TYPE_INT_RGB);
        var g=canvas.createGraphics();
        for(var t:map.tiles()) region(g,t.art(),t.sx(),t.sy(),16,16,t.x(),t.y());
        g.dispose();return canvas;
    }
    private boolean visible(Vec p,double margin) {
        return p.x()>=camera.x()-margin&&p.y()>=camera.y()-margin&&p.x()<camera.x()+WIDTH+margin&&p.y()<camera.y()+HEIGHT+margin;
    }
    private void drawDecoration(Graphics2D g,WorldMap.Decoration o,double t) {
        if(!visible(o.position(),45)) return;
        Vec p=o.position();
        switch(o.id()) {
            case "flag" -> frame(g,"flag",16,16,(int)(t*6+p.x()/16)%4,p.add(new Vec(0,-6)));
            case "flower" -> frame(g,"flower",16,16,(int)(t*3+o.variant())%4,p);
            case "fall" -> frame(g,"fallTiles",16,16,(int)(t*9+p.x()/16)%5,p);
            case "belt" -> frame(g,"beltTiles",16,16,((int)(t*8)+(o.direction()<0?1:0))%2,p);
            case "sand" -> frame(g,"sand",32,32,(int)(t*4)%8,p);
            case "wheel" -> frame(g,"wheel",34,36,(int)(t*4)%3,p);
            case "boat" -> icon(g,"boat",p.add(new Vec(0,Math.sin(t*2+p.x())*2)));
            case "ripple" -> frame(g,"ripple",16,16,(int)(t*5+o.variant())%4,p);
            default -> { }
        }
    }
    private void drawSite(Graphics2D g,GameSession game,WorldMap.Site o,double t) {
        if(!visible(o.position(),28)||!game.progress().allows(o.hidden())) return;
        Vec p=o.position();
        if(!o.destination().isEmpty()) {
            frame(g,"flag",16,16,(int)(t*6)%4,p.add(new Vec(0,-7)));
            if(!game.quests.blocked(o).isEmpty()) icon(g,"key",p.add(new Vec(0,-19)));
        } else if(o.kind().equals("cache")) {
            if(game.quests.visible(o)) frame(g,"chest",16,16,game.progress().has(o.id())?1:0,p.add(new Vec(0,-5)));
            else if(Math.sin(t*3+p.x())>.79) frame(g,"spark",32,32,(int)(t*7)%5,p);
        } else if(o.kind().equals("post")) {
            region(g,"element",game.quests.lit(o.post())?64:48,32,16,16,px(p.x()-8),px(p.y()-12));
            if(game.quests.lit(o.post())) frame(g,"spark",32,32,(int)(t*7)%5,p.add(new Vec(0,-10)));
        } else if(!o.art().isEmpty()) {
            region(g,o.art(),o.sx()*16,o.sy()*16,16,16,px(p.x()-8),px(p.y()-12));
        }
    }
    private void npc(Graphics2D g,WorldMap.Spawn n,double time) {
        Vec p=n.position();shadow(g,p,14,4);
        if(n.id().equals("froglet")) { frame(g,n.id(),16,16,(int)(time*3)%2,p.add(new Vec(0,-5)));return; }
        BufferedImage image=assets.image(n.id());
        if(n.creature()) {
            int w=image.getWidth()/2,h=image.getHeight();
            region(g,n.id(),(int)(time*3)%2*w,0,w,h,px(p.x()-w/2.0),px(p.y()-h+5));
        } else region(g,n.id(),0,Math.min((int)(time*2)%2,(image.getHeight()-16)/16)*16,16,16,px(p.x()-8),px(p.y()-13));
    }
    private void player(Graphics2D g,GameSession game) {
        var p=game.player();
        Vec at=p.position();shadow(g,at,15,5);
        var attack=p.attack();
        WeaponPose.Transform pose=attack==null?null:attack.weapon.pose().transform(at,attack.aim,p.age(),attack.weapon.definition());
        if(pose!=null&&pose.behind()&&pose.visible()) held(g,attack.weapon,pose);
        String hero=p.hero().id();boolean main=hero.equals("nep");int size=main?32:16;
        String animation=switch(p.state()) {
            case IDLE -> "Idle";case WALK -> "Walk"; case ATTACK -> {
                if(attack==null) yield "Idle";
                yield switch(attack.weapon.pose().motion()) {
                    case DRAW -> "Idle";case CAST -> "Item";default -> "Attack";
                };
            }
            case HIT -> main?"Hit":"Idle";case DEAD -> "Dead";case ROLL -> main?"Roll":"Jump";case ITEM -> "Item";
        };
        String art=(main?"hero":hero)+animation;
        var im=assets.image(art);int dir=im.getWidth()>=4*size?p.facing():0;
        int available=im.getHeight()/size;
        double frameTime=p.state()==Player.State.ATTACK?Math.max(.03,p.duration()/available):.115;
        int index=(int)(p.age()/frameTime);
        int row=(p.state()==Player.State.WALK||p.state()==Player.State.IDLE)?index%available:Math.min(index,available-1);
        var prior=g.getComposite();
        if(game.sneaking()) g.setComposite(AlphaComposite.SrcOver.derive(.78f));
        else if(game.combat.invincibility()>0&&((int)(game.time()*21)%2==0)) g.setComposite(AlphaComposite.SrcOver.derive(.62f));
        int lift=p.state()==Player.State.ROLL?(int)(Math.sin(Math.PI*Math.min(1,p.age()/p.duration()))*4):0;
        region(g,art,size*dir,size*row,size,size,px(at.x()-size/2.0),px(at.y()-(main?24:15)-lift));
        g.setComposite(prior);
        if(pose!=null&&!pose.behind()&&pose.visible()) held(g,attack.weapon,pose);
        if(game.combat.guarded()) frame(g,"ring",32,32,(int)(game.time()*8)%4,at.add(new Vec(0,-8)));
    }
    private void held(Graphics2D g,Weapon weapon,WeaponPose.Transform pose) {
        String art=weapon.definition().hand();var image=assets.image(art);
        rotate(g,art,0,image.getWidth(),image.getHeight(),pose.hand(),pose.angle(),weapon.pose().grip(),weapon.pose().scale());
    }
    private void enemy(Graphics2D g,Enemy e,Content content,double t) {
        Vec p=e.position();String id=e.definition.id();
        shadow(g,p,e.definition.boss()?27:13,e.definition.boss()?8:4);
        if(id.equals("dragonBoss")) {
            for(int i=3;i>=1;i--) {
                String part=i==3?"dragonBossBodyEnd":"dragonBossBody"+i;
                icon(g,part,p.add(new Vec(Math.sin(t*5+i)*7+i*4,i*16)));
            }
            var wing=assets.image("dragonBossWing");
            var pivot=new Vec(wing.getWidth()/2.0,wing.getHeight()/2.0);
            rotate(g,"dragonBossWing",0,wing.getWidth(),wing.getHeight(),p.add(new Vec(-25,-20)),Math.sin(t*13)*.28,pivot,1);
            var copy=(Graphics2D)g.create();copy.translate(2*p.x(),0);copy.scale(-1,1);
            rotate(copy,"dragonBossWing",0,wing.getWidth(),wing.getHeight(),p.add(new Vec(-25,-20)),Math.sin(t*13)*.28,pivot,1);copy.dispose();
            icon(g,"dragonBossHead",p.add(new Vec(0,-14)));return;
        }
        var clips=content.clips.get(id);String side=e.facing()==2?"Left":"Right";
        String clip=e.flash()>0&&clips.containsKey("Hit")?"Hit":switch(e.state()) {
            case TELL -> first(clips,"Charge","Charge"+side,"Attack","Idle");
            case ATTACK -> first(clips,"Attack","Attack"+side,"Shoot","Jump","Idle");
            default -> e.moving()?first(clips,"Walk","Idle"):"Idle";
        };
        var a=clips.get(clip);
        double clock=clip.equals("Idle")||clip.equals("Walk")?t:e.age();
        int f=(int)(clock*a.fps());
        f=clip.equals("Idle")||clip.equals("Walk")?f%a.frames():Math.min(f,a.frames()-1);
        double bob=e.definition.air()?2+Math.sin(t*9+e.serial)*2:0;
        int x=a.directional()?e.facing()*a.width():f*a.width(),y=a.directional()?f*a.height():0;
        region(g,a.art(),x,y,a.width(),a.height(),px(p.x()-a.width()/2.0),px(p.y()-a.height()*.82+2-bob));
        if(id.equals("lantern")&&e.state()!=Enemy.State.RECOVER) circle(g,p.add(new Vec(0,-8)),10,new Color(236,226,145,115),false);
    }
    private static String first(Map<String,Content.Clip> clips,String... names) {
        for(String name:names) if(clips.containsKey(name)) return name;
        return "Idle";
    }
    private void warning(Graphics2D g,Enemy e) {
        double step=e.tellProgress();
        Color lamp=new Color(255,192,103,165);
        for(var cue:e.cues()) {
            if(cue.radius()==0) line(g,cue.from(),cue.to(),lamp);
            else {
                circle(g,cue.from(),cue.radius(),new Color(182,61,39,62),true);
                circle(g,cue.from(),cue.radius(),lamp,false);
                circle(g,cue.from(),Math.max(2,cue.radius()*step),lamp,false);
            }
        }
    }
    private void drawZone(Graphics2D g,Combat.Zone z,double time) {
        if(time<z.begins()) {
            circle(g,z.p(),z.radius(),new Color(214,63,48,75),true);
            circle(g,z.p(),z.radius(),new Color(255,200,112,165),false);return;
        }
        String art;int w,h,n;
        switch(z.effect()) {
            case "flame" -> {art="ash";w=12;h=12;n=8;}
            case "water" -> {art="waterBurst";w=40;h=33;n=11;}
            case "bloom" -> {art="bloom";w=30;h=28;n=8;}
            case "frost" -> {art="frost";w=24;h=26;n=6;}
            case "ghost","wind" -> {art="ring";w=32;h=32;n=4;}
            default -> {art="slump";w=32;h=32;n=6;}
        }
        int f=Math.max(0,Math.min(n-1,(int)((time-z.begins())/(z.ends()-z.begins())*n)));
        frame(g,art,w,h,f,z.p());
    }
    private void projectile(Graphics2D g,Projectile s) {
        var art=s.art;
        int f=((int)(s.age()*14))%art.frames;
        rotate(g,art.id,f*art.w,art.w,art.h,s.position(),s.rotation(),new Vec(art.w/2.0,art.h/2.0),1);
    }
    private void debug(Graphics2D g,GameSession game,Debug d) {
        Vec p=game.player().position();
        if(d.terrain()) for(int y=px(camera.y()/16);y<(camera.y()+HEIGHT)/16;y++) for(int x=px(camera.x()/16);x<(camera.x()+WIDTH)/16;x++) {
            Vec at=Vec.tile(x,y);
            if(!game.map().passable(at,4,false)) {
                g.setColor(new Color(240,85,63,82));g.fillRect(x*16,y*16,16,16);
            }
        }
        if(d.hitbox()) {
            circle(g,p,4,Color.CYAN,false);
            for(var e:game.enemies()) if(e.alive()) circle(g,e.position(),e.radius(),Color.PINK,false);
            var attack=game.player().attack();
            if(attack!=null&&attack.weapon.definition().reach()>0) {
                var def=attack.weapon.definition();double half=Math.acos(Math.clamp(def.arc(),-1,1));
                circle(g,p,def.reach(),Color.ORANGE,false);
                for(double angle:new double[]{-half,0,half}) line(g,p,p.add(Vec.polar(attack.aim.angle()+angle).mul(def.reach())),Color.ORANGE);
            }
        }
        if(d.ai()) for(var e:game.enemies()) if(e.alive()) {
            circle(g,e.position(),e.definition.aggro(),new Color(95,215,165,87),false);
            line(g,e.position(),e.target(),Color.GREEN);
            if(e.plannedStep()!=null) line(g,e.position(),e.plannedStep(),Color.CYAN);
            g.setColor(Color.WHITE);g.drawString(e.state().toString(),px(e.position().x()+7),px(e.position().y()-12));
        }
        if(d.anchors()) {
            var attack=game.player().attack();
            if(attack!=null) {
                var transform=attack.weapon.pose().transform(p,attack.aim,game.player().age(),attack.weapon.definition());
                circle(g,transform.hand(),2,Color.CYAN,true);
                circle(g,transform.muzzle(),2,Color.ORANGE,true);
                line(g,transform.hand(),transform.hand().add(attack.aim.mul(46)),Color.CYAN);
            }
            for(var s:game.combat.shots()) line(g,s.position(),s.position().add(s.velocity().mul(.14)),Color.MAGENTA);
        }
    }
    private void frame(Graphics2D g,String id,int w,int h,int index,Vec p) {
        region(g,id,w*index,0,w,h,px(p.x()-w/2.0),px(p.y()-h/2.0));
    }
    private void icon(Graphics2D g,String id,Vec p) {
        if(id==null||!assets.hasImage(id)) return;
        var image=assets.image(id);frame(g,id,image.getWidth(),image.getHeight(),0,p);
    }
    private void rotate(Graphics2D g,String id,int sx,int w,int h,Vec point,double angle,Vec anchor,int scale) {
        Graphics2D copy=(Graphics2D)g.create();
        copy.translate(px(point.x()),px(point.y()));copy.rotate(angle);copy.scale(scale,scale);
        // Draw an exact rectangle around the verified stock sprite. The pivot stays fixed as it rotates.
        copy.translate(-anchor.x(),-anchor.y());region(copy,id,sx,0,w,h,0,0);copy.dispose();
    }
    private void region(Graphics2D g,String id,int sx,int sy,int w,int h,int x,int y) {
        var image=assets.image(id);
        if(sx<0||sy<0||sx+w>image.getWidth()||sy+h>image.getHeight())
            throw new IllegalStateException("Khung ngoài ảnh "+id+" "+sx+","+sy+","+w+","+h+" / "+image.getWidth()+"×"+image.getHeight());
        g.drawImage(image,x,y,x+w,y+h,sx,sy,sx+w,sy+h,null);
    }
    private static int px(double n) { return (int)Math.round(n); }
    private static void shadow(Graphics2D g,Vec p,int w,int h) {
        g.setColor(new Color(11,18,23,85));g.fillOval(px(p.x()-w/2.0),px(p.y()-h/2.0),w,h);
    }
    private static void circle(Graphics2D g,Vec p,double r,Color c,boolean fill) {
        g.setColor(c);var shape=new Ellipse2D.Double(p.x()-r,p.y()-r,r*2,r*2);
        if(fill) g.fill(shape);else g.draw(shape);
    }
    private static void line(Graphics2D g,Vec start,Vec end,Color c) {
        g.setColor(c);g.draw(new Line2D.Double(start.x(),start.y(),end.x(),end.y()));
    }
}
