package vn.benmu;

import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import vn.benmu.combat.*;
import vn.benmu.model.*;
import static java.awt.event.KeyEvent.*;

/** Reusable deterministic checks. Also runnable on bare Java 21 without JUnit dependencies. */
final class IntegrationChecks {
    static final double DT=1/120.0;
    static void check(boolean result,String test) { if(!result) throw new AssertionError(test); }
    static GameSession.Input input(Vec vector,Vec aim,boolean attack) {
        return new GameSession.Input(vector,aim,attack,false,false,false,false,false,false,false);
    }
    static void ticks(GameSession g,int n,GameSession.Input command) {
        for(int i=0;i<n;i++) g.update(DT,command);
    }
    static void dialogue(GameSession g) {
        for(int i=0;i<16&&g.mode()==GameSession.Mode.DIALOG;i++) g.nextDialogue();
    }
    static GameSession session(Content c,Path dir,boolean dev) {
        return new GameSession(c,new SaveStore(dir.resolve(dev?"sandbox.properties":"save.properties")),
            GameSession.fresh("nep","normal"),id->{},dev);
    }
    static void orientations(Content content) {
        var kunai=content.weapons.get("kunai");
        Vec feet=new Vec(200,200);
        for(int i=0;i<361;i++) {
            double angle=Math.toRadians(i);
            var v=Vec.polar(angle);
            double rotate=Projectile.Art.KUNAI.angle(v,37);
            Vec tip=Vec.polar(Projectile.Art.KUNAI.nativeAngle+rotate);
            check(tip.dot(v)>.99999999,"góc Kunai "+i);
            var transform=kunai.pose().transform(feet,v,kunai.definition().hit(),kunai.definition());
            check(transform.muzzle().sub(transform.hand()).dot(v)>0,"điểm phóng Kunai "+i);
            check(transform.hand().sub(feet.add(new Vec(0,-7))).dot(v)>8,"tay nằm trước khi phóng "+i);
            check(Projectile.Art.STAR.angle(v,1)==17,"phi tiêu xoay riêng");
        }
        check(kunai.pose().nativeAngle()==-Math.PI/4,"góc đo từ asset");
        check(content.weapons.get("spear").pose().motion()==WeaponPose.Motion.THRUST,"thương đâm");
        var first=new Projectile(Vec.ZERO,new Vec(1,0),Projectile.Art.KUNAI,1,2,1,true,kunai,new HashSet<>(),1);
        first.steer(new Vec(0,-1));
        check(Math.abs(first.rotation()+Math.PI/4)<1e-9,"đổi hướng cập nhật góc");
    }
    static void motionAndCombat(Content content,Path dir) {
        var g=session(content,dir,true);g.teleport("training",content.maps.get("training").start);g.lab.freeze=true;
        Vec start=g.player().position();var s=new InputState();
        s.keyDown(VK_W);s.keyDown(VK_D);s.keyDown(VK_D);
        Vec sampled=s.sample(start).movement();check(sampled.equals(new Vec(1,-1)),"W+D");
        ticks(g,24,input(sampled,Vec.ZERO,false));
        check(Math.abs(g.player().position().distance(start)-g.player().hero().speed()*.2)<.01,"chéo chuẩn hóa");
        s.keyUp(VK_W);check(s.movement().equals(new Vec(1,0)),"nhả W");
        s.reset();check(s.movement().equals(Vec.ZERO),"mất focus");
        s.keyDown(VK_A);s.keyUp(VK_A);
        check(s.sample(start).movement().equals(new Vec(-1,0)), "bấm nhanh giữa hai tick");
        check(s.sample(start).movement().equals(Vec.ZERO), "xóa đệm sau một tick");
        Vec before=g.player().position();ticks(g,12,s.sample(before));check(before.equals(g.player().position()),"không tự di chuyển");
        g.grant("kunai",1);g.equip("kunai");
        var target=g.spawn("slime",g.player().position().add(new Vec(48,-5)),true);
        ticks(g,1,input(Vec.ZERO,new Vec(1,0),true));
        ticks(g,7,GameSession.Input.NONE);check(g.combat.shots().isEmpty(),"chưa đến thời điểm phóng");
        ticks(g,4,GameSession.Input.NONE);check(g.combat.shots().size()==1,"phóng ở frame phát đòn");
        var shot=g.combat.shots().getFirst();check(shot.velocity().x()>240&&Math.abs(shot.velocity().y())<1e-8,"phóng sang phải");
        ticks(g,60,GameSession.Input.NONE);check(g.combat.stats().hits>0&&target.health()<target.maxHealth(),"trúng quái");
        ticks(g,8,input(new Vec(1,0),new Vec(-1,0),true));
        check(g.player().facing()==2&&g.motion().x()>0,"ngắm trái và đi phải độc lập");
        g.player().takeDamage(999);check(g.player().health()==0,"máu chặn ở 0");
        g.player().heal(999);check(g.player().health()==g.player().maxHealth(),"máu không vượt tối đa");
    }
    static void duelAndMapRoutes(Content content,Path dir) {
        for(var map:content.maps.values()) {
            var start=map.start;
            var points=new ArrayList<Vec>();var visited=new HashSet<Vec>();points.add(start);visited.add(start);
            var cardinal=List.of(new Vec(4,0),new Vec(-4,0),new Vec(0,4),new Vec(0,-4));
            for(int i=0;i<points.size();i++) for(var d:cardinal) {
                Vec n=points.get(i).add(d);
                if(map.passable(n,4,false)&&visited.add(n)) points.add(n);
            }
            for(var site:map.sites()) check(points.stream().anyMatch(p->p.distance(site.position())<28),
                "Lối đi: "+map.id+"/"+site.id());
        }
        var g=session(content,dir,false);
        g.load("grove",Vec.tile(28,16),true);
        Enemy boss=g.enemies().stream().filter(e->e.definition.id().equals("bamboo")).findFirst().orElseThrow();
        for(int i=0;i<2400&&boss.alive()&&g.player().alive();i++) {
            Vec aim=boss.position().sub(g.player().position());
            Vec direction=aim.length()>19?aim.unit():Vec.ZERO;
            if(boss.state()==Enemy.State.TELL&&boss.tellProgress()>.70&&aim.length()<33) direction=aim.unit().mul(-1);
            boolean dodge=boss.state()==Enemy.State.TELL&&boss.tellProgress()>.83;
            g.update(DT,new GameSession.Input(direction,aim,aim.length()<35,dodge,false,false,false,false,false,false));
        }
        check(!boss.alive()&&g.player().alive()&&g.progress().has("grove"),
            "đấu Ông Tre bằng input thường, HP: "+g.player().health()+" / "+boss.health());
    }
    static void questAndSave(Content content,Path dir) throws Exception {
        var g=session(content,dir,false);
        act(g,"letter");dialogue(g);check(g.progress().has("letter"),"nhận thư");
        act(g,"toGrove");check(g.map().id.equals("grove"),"đi rừng");
        act(g,"toMarsh");check(g.map().id.equals("grove"),"khóa đầm trước boss");
        beat(g,"bamboo");act(g,"toMarsh");
        act(g,"post0");act(g,"post2");act(g,"post0");act(g,"post1");
        check(g.progress().has("marsh"),"mật hiệu Đông Tây Giữa");
        act(g,"toTower");beat(g,"frog");act(g,"altar");dialogue(g);
        act(g,"toCoastFromTower");beat(g,"squid");act(g,"toCave");beat(g,"samurai");
        act(g,"toPeak");beat(g,"tengu");act(g,"windAltar");dialogue(g);act(g,"peakShortcut");act(g,"toArchive");
        act(g,"enterGarden");beat(g,"raccoonBoss");act(g,"outGarden");
        act(g,"enterRuins");beat(g,"cyclops");act(g,"outRuins");
        act(g,"enterFalls");act(g,"fallsSluice");act(g,"fallsToWorks");beat(g,"slimeBoss");act(g,"sealProof");dialogue(g);act(g,"outWorks");
        act(g,"enterKiln");beat(g,"flameBoss");act(g,"outKiln");
        act(g,"enterSky");check(g.map().id.equals("archive"),"gác cửa khi thiếu bản lệnh");
        act(g,"enterCrypt");beat(g,"spiritBoss");act(g,"orderProof");dialogue(g);act(g,"outCrypt");
        act(g,"enterSky");beat(g,"dragonBoss");act(g,"skyBell");check(g.mode()==GameSession.Mode.VERDICT,"màn chọn kết");
        g.choose("public");dialogue(g);act(g,"outSky");act(g,"expPrize");dialogue(g);
        check(g.progress().has("atlasPrize"),"đến Cúp Sáu Dấu");
        var store=new SaveStore(dir.resolve("save.properties"));
        byte[] before=Files.readAllBytes(dir.resolve("save.properties"));
        var loaded=new GameSession(content,store,store.read(),id->{},false);
        check(loaded.map().id.equals("archive")&&loaded.progress().has("atlasPrize"),"nạp kết thúc");
        var lab=session(content,dir,true);lab.grant("kunai",1);lab.progress().mark("trialSky");lab.save();
        check(Arrays.equals(before,Files.readAllBytes(dir.resolve("save.properties"))),"save chính cách ly");
        Files.writeString(dir.resolve("broken.properties"),"not=a save");
        try { new SaveStore(dir.resolve("broken.properties")).read();throw new AssertionError("save lỗi còn được đọc"); }
        catch(java.io.IOException expected) { }
    }
    private static void beat(GameSession g,String id) {
        Enemy e=g.enemies().stream().filter(a->a.definition.id().equals(id)).findFirst().orElseThrow();
        // Quest plumbing fixture. Native attacks are tested independently below.
        g.impact(e,null,e.health()+1,0);check(!e.alive(),"boss "+id);
    }
    private static void act(GameSession g,String id) {
        var site=g.map().sites().stream().filter(s->s.id().equals(id)).findFirst()
            .orElseThrow(()->new IllegalStateException(g.map().id+" thiếu "+id));
        g.quests.interact(site);
    }
    static void render(Content c,Path dir) throws Exception {
        var g=session(c,dir,true);var renderer=new WorldRenderer(new Assets(c));
        var image=new BufferedImage(384,224,BufferedImage.TYPE_INT_RGB);
        var out=image.createGraphics();
        for(var map:c.maps.values()) {
            g.teleport(map.id,map.start);
            renderer.draw(out,g,null);
            for(var e:g.enemies()) {
                g.player().moveTo(g.map().nearest(e.position(),4,false));
                renderer.draw(out,g,new WorldRenderer.Debug(true,true,true,true));
            }
        }
        g.teleport("training",c.maps.get("training").start);g.lab.god=true;g.lab.freeze=true;
        for(String id:c.enemies.ids()) {
            g.clearSpawn();
            var e=g.spawn(id,g.player().position().add(new Vec(46,0)),false);
            renderer.draw(out,g,null);
            if(e.definition.boss()) {
                var patterns=g.factory.patterns(id);check(!patterns.isEmpty(),"thiếu kỹ năng "+id);
                for(var pattern:patterns) {
                    e.forceStage(2);e.force(pattern);g.lab.freeze=false;ticks(g,95,GameSession.Input.NONE);
                    renderer.draw(out,g,new WorldRenderer.Debug(true,true,true,false));g.lab.freeze=true;
                }
            }
        }
        g.clearSpawn();g.lab.noCooldown=true;
        for(String hero:c.heroes.ids()) {
            g.changeHero(hero);
            for(var weapon:c.weapons.values()) {
                g.grant(weapon.definition().id(),1);g.equip(weapon.definition().id());
                for(double aim:new double[]{0,-Math.PI/2,Math.PI/2,Math.PI,Math.PI/4,-3*Math.PI/4}) {
                    g.player().reset();
                    ticks(g,1,input(Vec.ZERO,Vec.polar(aim),true));
                    renderer.draw(out,g,null);
                    ticks(g,(int)(weapon.definition().hit()*120)+3,GameSession.Input.NONE);
                    renderer.draw(out,g,new WorldRenderer.Debug(false,false,true,false));
                }
                ticks(g,135,GameSession.Input.NONE);
            }
        }
        g.changeHero("nep");g.equip("kunai");g.player().reset();ticks(g,1,input(Vec.ZERO,new Vec(1,0),true));
        ticks(g,22,GameSession.Input.NONE);renderer.draw(out,g,new WorldRenderer.Debug(false,false,true,false));
        ImageIO.write(image,"png",dir.resolve("kunai.png").toFile());
        g.teleport("quay",c.maps.get("quay").start);
        renderer.draw(out,g,null);ImageIO.write(image,"png",dir.resolve("quay.png").toFile());
        out.dispose();
        weaponGallery(c,dir);
        for(String id:c.music.ids()) {
            try(var pcm=Assets.Audio.decode("m_"+id)) { check(pcm.read(new byte[256])>0,"âm nhạc "+id); }
        }
    }
    private static void weaponGallery(Content c,Path dir) throws Exception {
        var renderer=new WorldRenderer(new Assets(c));
        var plate=new BufferedImage(768,552,BufferedImage.TYPE_INT_RGB);
        var canvas=plate.createGraphics();
        var tile=new BufferedImage(384,224,BufferedImage.TYPE_INT_RGB);
        var g=session(c,dir,true);g.teleport("training",c.maps.get("training").start);
        g.lab.freeze=true;g.lab.noCooldown=true;
        List<String> sample=List.of("sword","spear","bow","kunai","stars","bone","book","clayBomb");
        for(int i=0;i<sample.size();i++) {
            String id=sample.get(i);
            var weapon=c.weapons.get(id);g.grant(id,1);g.equip(id);g.player().reset();g.combat.resetScene();
            Vec target=Vec.polar(new double[]{0,-Math.PI/2,Math.PI,0,-Math.PI/4,Math.PI/4,0,Math.PI}[i]);
            ticks(g,1,input(Vec.ZERO,target,true));
            int capture=(int)(weapon.definition().hit()*120)+(id.equals("bow")||id.equals("kunai")||id.equals("stars")||id.equals("bone")?13:0);
            ticks(g,capture,GameSession.Input.NONE);
            var graphics=tile.createGraphics();
            renderer.draw(graphics,g,new WorldRenderer.Debug(false,false,true,false));graphics.dispose();
            int x=(i%4)*192,y=(i/4)*276;
            var player=g.player().position().sub(renderer.camera());
            int left=(int)player.x()-58, top=(int)player.y()-57;
            canvas.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            canvas.drawImage(tile,x,y,x+192,y+240,left,top,left+116,top+145,null);
            canvas.setColor(new java.awt.Color(23,41,38));canvas.fillRect(x,y+240,192,36);
            canvas.setColor(java.awt.Color.WHITE);canvas.drawString(weapon.definition().name(),x+9,y+263);
        }
        canvas.dispose();ImageIO.write(plate,"png",dir.resolve("weapons.png").toFile());
    }
    public static void main(String[] args) throws Exception {
        var content=new Content();
        Path dir=args.length==0?Files.createTempDirectory("benmu-check"):Path.of(args[0]);
        Files.createDirectories(dir);
        orientations(content);System.out.println("PASS: Kunai 361 angles, grip, launch offset and velocity changes");
        motionAndCombat(content,dir);System.out.println("PASS: input, diagonal speed, draw timing, hp and live combat");
        duelAndMapRoutes(content,dir);System.out.println("PASS: map reachability and live bamboo duel with normal player rules");
        questAndSave(content,dir);System.out.println("PASS: 15-map story route, gate conditions, ending, save and isolation");
        NavigationChecks.run(content,dir);System.out.println("PASS: 23 navigation milestones, six side tracks, shortcuts, save, lab, draw and dialogue input");
        PolishChecks.run(content,dir);System.out.println("PASS: quay dialogue and scoped input, all 11 boss simulations and three HUD sizes");
        render(content,dir);System.out.println("PASS: native Java2D game frames, all maps, actors, weapons, boss skills and 41 music tracks");
    }
}
