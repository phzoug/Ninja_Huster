package vn.benmu;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;
import vn.benmu.model.Vec;
import static vn.benmu.IntegrationChecks.*;
import static java.awt.event.KeyEvent.*;

/** Regression tests for the visible game, dialogue ownership and native boss loop. */
final class PolishChecks {
    private static final GameSession.Input TALK=new GameSession.Input(Vec.ZERO,Vec.ZERO,false,false,true,false,false,false,false,false);
    static void dialogue(Path folder,Content data) {
        var game=session(data,folder,true);
        game.player().moveTo(Vec.tile(10,15));
        Vec start=game.player().position();
        for(int i=0;i<500&&game.quests.nearest().map(s->!s.id().equals("letter")).orElse(true);i++) {
            var npc=game.map().sites().stream().filter(s->s.id().equals("letter")).findFirst().orElseThrow();
            var path=data.navigationGraph().grid("quay").path(game.player().position(),npc.position(),18).orElseThrow();
            var next=path.points().getLast();
            if(path.points().size()>1) next=path.points().get(1);
            game.update(DT,input(next.sub(game.player().position()).unit(),Vec.ZERO,false));
        }
        check(start.distance(game.player().position())>15,"đi bộ thật tới bà Mây");
        game.update(DT,TALK);check(game.mode()==GameSession.Mode.DIALOG,"mở thoại bà Mây");
        var held=new InputState();held.keyDown(VK_D);
        var locked=game.player().position();
        for(int i=0;i<30;i++) game.update(DT,held.sample(locked));
        check(game.player().position().equals(locked),"khóa di chuyển trong thoại");
        while(game.mode()==GameSession.Mode.DIALOG) game.nextDialogue();
        check(game.progress().has("letter"),"nhận thư sau trang cuối");
        held.keyUp(VK_D);held.keyDown(VK_S);
        game.update(DT,held.sample(locked));
        check(game.player().position().distance(locked)>0,"WASD hoạt động sau trang cuối");
        held.keyDown(VK_J);game.update(DT,held.sample(locked));check(game.player().attack()!=null,"đánh được sau thoại");

        int[] count={0};
        var demo=new Content.Story("Bà Mây","herbalistFace",List.of("Trang 1","Trang 2"));
        game.talk(demo,()->count[0]++);
        game.talk(demo,()->count[0]+=10);
        game.nextDialogue();game.nextDialogue();game.nextDialogue();
        check(count[0]==1&&game.dialogue()==null&&game.mode()==GameSession.Mode.PLAY,"callback chỉ một lần và từ chối thoại chồng");
        game.talk(demo,()->count[0]+=5);game.cancelDialogue();game.nextDialogue();
        check(count[0]==1&&game.dialogue()==null,"hủy không chạy callback");
        game.talk(new Content.Story("Rỗng","",List.of()),()->count[0]++);
        check(count[0]==2&&game.mode()==GameSession.Mode.PLAY,"thoại rỗng không khóa và không làm lỗi render");
        game.talk(demo,()->count[0]+=50);game.teleport("quay",game.map().start);game.nextDialogue();
        check(count[0]==2&&game.dialogue()==null,"teleport cùng map giải phóng thoại");
        game.talk(demo,()->count[0]+=50);game.teleport("marsh",data.maps.get("marsh").start);
        check(count[0]==2&&game.dialogue()==null,"chuyển map bỏ callback bản đồ trước");
        var guard=new UiGate();
        var menu=guard.hold("menu");var settings=guard.hold("cài đặt");
        menu.close();check(guard.locked()&&guard.reason().equals("cài đặt"),"chỉ nhả khóa của mình");
        menu.close();settings.close();check(!guard.locked(),"nhả khóa idempotent");
        held.reset();check(held.sample(locked).movement().length()==0,"focus loss loại bỏ trạng thái phím");

        game.teleport("quay",data.maps.get("quay").start);
        var gate=game.map().sites().stream().filter(s->s.destination().equals("grove")).findFirst().orElseThrow();
        game.player().moveTo(game.map().nearest(gate.position(),4,false));
        var before=game.time();
        game.update(DT,new GameSession.Input(new Vec(1,0),Vec.ZERO,true,true,true,false,false,false,false,false));
        check(game.map().id.equals("grove")&&game.player().attack()==null&&game.player().position().equals(gate.entry()),
            "chuyển bản đồ không mang đòn hoặc lăn từ tick cũ");
        check(game.time()>before,"tick không kẹt sau chuyển vùng");
    }
    static void bosses(Path folder,Content data) {
        var game=session(data,folder,true);
        game.lab.god=true;
        var metrics=new ArrayList<String>();
        for(var definition:data.enemies.values()) {
            if(!definition.boss()) continue;
            var map=data.maps.values().stream().filter(m->m.enemies().stream().anyMatch(s->s.id().equals(definition.id()))).findFirst().orElseThrow();
            var seed=map.enemies().stream().filter(s->s.id().equals(definition.id())).findFirst().orElseThrow().position();
            game.reloadLabScene(map.id);
            var enemy=game.enemies().stream().filter(e->e.definition.id().equals(definition.id())).findFirst().orElseThrow();
            enemy.alert();
            var before=enemy.position();
            game.player().moveTo(map.nearest(seed.add(new Vec(-58,16)),4,false));
            Vec position=game.player().position();
            double movement=0,longest=0;
            var patterns=new TreeSet<String>();
            for(int i=0;i<1560;i++) {
                if(i==520) enemy.forceStage(2);
                if(i==1040) enemy.forceStage(3);
                // Three periods: stand, close and retreat, then run around the arena.
                if(i>=460&&i%4==0) {
                    double angle=i*.007;
                    double radius=i<940?42+22*Math.sin(i*.022):68;
                    var point=seed.add(Vec.polar(angle).mul(radius));
                    var delta=point.sub(position).unit().mul(1.7);
                    position=map.slide(position,delta,4,false,false);
                    game.player().moveTo(position);
                }
                game.update(DT,GameSession.Input.NONE);
                movement+=enemy.position().distance(before);before=enemy.position();
                longest=Math.max(longest,enemy.idleSeconds());
                if(enemy.state()==Enemy.State.TELL) patterns.add(enemy.attackName());
                check(map.passable(enemy.position(),enemy.radius(),enemy.definition.air()),"boss xuyên va chạm: "+definition.id());
            }
            check(enemy.stage()==3&&enemy.sequence()>=2&&movement>18,"boss linh hoạt: "+definition.id()+" "+movement+" "+patterns);
            var forced=game.factory.patterns(definition.id()).getFirst();
            enemy.force(forced);game.update(DT,GameSession.Input.NONE);
            check(enemy.state()==Enemy.State.TELL,"bắt đầu báo đòn "+definition.id());
            var committed=enemy.target();game.player().moveTo(map.nearest(seed.add(new Vec(20,-63)),4,false));
            game.update(DT,GameSession.Input.NONE);
            check(enemy.target().equals(committed),"không đổi ngắm trong báo đòn "+definition.id());
            enemy.interrupt(.25);
            check(enemy.state()==Enemy.State.RECOVER,"cắt đòn thành hồi phục");
            enemy.force(forced);game.update(DT,GameSession.Input.NONE);
            int sequence=enemy.sequence();
            game.impact(enemy,null,10000,1);
            for(int i=0;i<160;i++) game.update(DT,GameSession.Input.NONE);
            check(!enemy.alive()&&enemy.sequence()==sequence,"boss chết giữa báo đòn không đánh tiếp");
            metrics.add(String.format(Locale.ROOT,"%s\t%.1f\t%.2f\t%s",definition.id(),movement,longest,patterns));
        }
        try {
            var report=new ArrayList<String>();report.add("id\tquang-duong-px\tdung-lien-tuc-s\tky-nang-quan-sat");report.addAll(metrics);
            Files.write(folder.resolve("boss-activity.tsv"),report);
        } catch(java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }
    static void paint(Path folder,Content data) throws Exception {
        var game=session(data,folder,false);
        game.trace.add("GUI offscreen");
        var assets=new Assets(data);assets.preload();
        var skin=new PixelSkin(assets);
        var hud=new GameHud(skin,assets);
        var renderer=new WorldRenderer(assets);
        var base=new BufferedImage(384,224,BufferedImage.TYPE_INT_RGB);
        var scene=base.createGraphics();renderer.draw(scene,game,null);scene.dispose();
        for(int width:new int[]{384,640,768}) {
            int height=width*224/384;
            var image=new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB);
            var g=image.createGraphics();g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            var view=new Rectangle(0,0,width,height);
            g.drawImage(base,0,0,width,height,null);
            hud.draw(g,view,game,true);
            if(width==768) ImageIO.write(image,"png",folder.resolve("title-java.png").toFile());
            for(var story:data.dialogue.values()) if(!story.lines().isEmpty()) {
                game.talk(story,null);
                do { hud.draw(g,view,game,false);game.nextDialogue(); } while(game.mode()==GameSession.Mode.DIALOG);
            }
            game.talk(data.dialogue.get("letter"),null);
            g.drawImage(base,0,0,width,height,null);hud.draw(g,view,game,false);
            if(width!=640) ImageIO.write(image,"png",folder.resolve("dialogue-"+width+".png").toFile());
            check(view.contains(hud.dialogueBounds(view,game)),"khung thoại nằm trong viewport");
            game.cancelDialogue();
            g.dispose();
        }
        var example=new JPanel(new FlowLayout());
        example.add(skin.button("Trang bị",()->{}));example.add(new JLabel(skin.slotIcon("swordIcon",38)));
        skin.style(example);
        var card=skin.card("Túi đồ · vật mẫu",example);
        SwingUtilities.invokeAndWait(()->{card.setSize(410,120);card.doLayout();example.doLayout();});
        var detail=new BufferedImage(410,120,BufferedImage.TYPE_INT_RGB);
        var frame=detail.createGraphics();card.paint(frame);frame.dispose();
        ImageIO.write(detail,"png",folder.resolve("pixel-components.png").toFile());
    }
    static void run(Content data,Path folder) throws Exception {
        dialogue(folder,data);bosses(folder,data);paint(folder,data);
    }
}
