package vn.benmu;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Arrays;
import javax.imageio.ImageIO;
import vn.benmu.model.Vec;
import static vn.benmu.IntegrationChecks.*;

final class NavigationChecks {
    private long now=1000000L;
    private final Content content;
    NavigationChecks(Content content) { this.content=content; }
    private NavigationSystem.Guide next(GameSession g) {
        g.navigation.refresh(now+=200_000_000L,true);
        return g.navigation.current();
    }
    private void safe(GameSession g,NavigationSystem.Guide guide) {
        check(guide.route()!=null,"không có tuyến "+g.map().id+" → "+guide.objective()+" · "+guide.error());
        var points=guide.route().local().points();
        for(int i=1;i<points.size();i++) check(content.navigationGraph().grid(g.map().id).line(points.get(i-1),points.get(i)),
            "chặng qua địa hình cấm "+g.map().id+" "+points);
        if(guide.gate()!=null) check(content.navigationGraph().open(g,guide.gate()),"chỉ vào cổng khóa");
    }
    private void travel(GameSession g,NavigationSystem.Guide guide) {
        safe(g,guide);
        for(int i=0;guide.gate()!=null&&i<30;i++) {
            var gate=guide.gate();
            check(gate.from().equals(g.map().id),"sai thứ tự bản đồ");
            g.player().moveTo(guide.route().local().points().getLast());
            check(g.player().position().distance(gate.site().position())<30,"waypoint ngoài tầm cổng");
            g.quests.interact(gate.site());
            guide=next(g);safe(g,guide);
        }
        check(guide.gate()==null,"đã tới map mục tiêu");
        g.player().moveTo(guide.route().local().points().getLast());
    }
    void campaign(Path dir) throws Exception {
        var g=session(content,dir,false);
        for(String stage:QuestTracker.MILESTONES) {
            var guide=next(g);
            check(guide!=null,"thiếu chỉ dẫn "+stage);
            var task=guide.objective();
            check(content.maps.has(task.map()),"khu vực không tồn tại");
            check(task.map().equals(guide.effective().map()),"tuyến chính không cần thay nhiệm vụ");
            travel(g,guide);
            var local=next(g);safe(g,local);
            if(task.kind()==QuestTracker.Kind.FIGHT) {
                var target=g.enemies().stream().filter(e->e.alive()&&e.definition.id().equals(task.id())).findFirst().orElseThrow();
                g.impact(target,null,target.health()+1,0);
            } else {
                var site=g.map().sites().stream().filter(o->o.id().equals(task.id())).findFirst().orElseThrow();
                check(g.player().position().distance(site.position())<30,"ngoài tầm tác vụ "+site.id());
                g.quests.interact(site);
                if(g.mode()==GameSession.Mode.VERDICT) g.choose("sealed");
                dialogue(g);
            }
        }
        check(g.progress().has("atlasPrize")&&next(g)==null,"không ẩn chỉ đường khi hoàn thành");
        var save=new SaveStore(dir.resolve("save.properties"));
        var resumed=new GameSession(content,save,save.read(),id->{},false);
        check(next(resumed)==null,"sau tải lại nhiệm vụ đã hoàn thành vẫn ẩn");
    }
    void crossMapAndSide(Path dir) throws Exception {
        var g=session(content,dir,true);
        g.navigation.tracker.select("keeper");
        var locked=next(g);
        check(locked.error().contains("Lối khóa")&&locked.effective().id().equals("letter"),"nhánh phụ phải dẫn tới điều kiện khả dụng");
        g.navigation.tracker.jumpForLab("archiveBrief");
        g.teleport("quay",g.map().id.equals("quay")?g.player().position():content.maps.get("quay").start);
        g.navigation.tracker.select("smith");
        var shortcut=next(g);safe(g,shortcut);
        check(shortcut.route().gates().getFirst().site().id().equals("quayShortcut"),"đường tắt đã mở phải được ưu tiên");
        g.progress().clear("complete");
        var longWay=next(g);safe(g,longWay);
        check(!longWay.route().gates().getFirst().site().id().equals("quayShortcut"),"không vào đường tắt bị khóa");
        for(String id:java.util.List.of("keeper","smith","knife","lift","fishing","ore")) {
            g.navigation.tracker.jumpForLab("atlasPrize");
            g.navigation.tracker.select(id);
            var guide=next(g);check(guide!=null,"nhánh phụ "+id);safe(g,guide);
            travel(g,guide);
            var local=next(g);safe(g,local);
            if(id.equals("knife")) {
                var mentor=g.map().sites().stream().filter(o->o.id().equals("patrolMentor")).findFirst().orElseThrow();
                g.quests.interact(mentor);dialogue(g);
                check(next(g).objective().id().equals("bat"),"chỉ dơi sau hội thoại");
                g.progress().observe("bat");check(next(g).objective().id().equals("reed"),"chỉ tre con sau dơi");
                g.progress().observe("reed");check(next(g).objective().kind()==QuestTracker.Kind.RETURN,"chỉ về trả");
                travel(g,next(g));g.quests.interact(mentor);dialogue(g);
                check(g.progress().has("knifeQuest")&&next(g).objective().id().equals("expPrize"),"tự về nhiệm vụ chính");
            }
            if(id.equals("keeper")||id.equals("smith")) {
                var npc=g.map().sites().stream().filter(o->o.id().equals(guide.objective().id())).findFirst().orElseThrow();
                g.quests.interact(npc);dialogue(g);
                var explore=next(g);
                check(explore.exploring()&&explore.marker()==null&&explore.objective().id().isEmpty(),"không lộ kho bí mật");
                String cache=id.equals("keeper")?"coastCache":"caveCache";
                var hidden=g.map().sites().stream().filter(o->o.id().equals(cache)).findFirst().orElseThrow();
                g.player().moveTo(g.map().nearest(hidden.position(),4,false));g.castFlute();
                check(next(g).objective().id().equals(cache),"chỉ kho đã hiện");
                g.quests.interact(hidden);
                check(next(g).objective().kind()==QuestTracker.Kind.RETURN,"chỉ NPC trả kỷ vật");
                travel(g,next(g));g.quests.interact(npc);dialogue(g);
                check(next(g).objective().id().equals("expPrize"),"hoàn thành kỷ vật và tự về nhiệm vụ chính");
            }
            if(id.equals("lift")) {
                g.equip("hammer");
                g.quests.interact(g.map().sites().stream().filter(o->o.id().equals("lever")).findFirst().orElseThrow());
                check(g.progress().has("lift")&&next(g).objective().id().equals("expPrize"),"mở cầu xong trở lại nhiệm vụ chính");
            }
            if(id.equals("fishing")||id.equals("ore")) {
                g.equip(id.equals("fishing")?"fishing":"pickaxe");
                for(int i=0;i<2;i++) {
                    var harvest=next(g);travel(g,harvest);
                    var site=g.map().sites().stream().filter(o->o.id().equals(harvest.objective().id())).findFirst().orElseThrow();
                    g.quests.interact(site);
                }
                check(next(g).objective().id().equals("expPrize"),"thu hoạch xong trở lại nhiệm vụ chính");
            }
        }
        var save=new SaveStore(dir.resolve("tracked.properties"));save.write(g.snapshot(true));
        g.navigation.tracker.select("keeper");save.write(g.snapshot(true));
        var resumed=new GameSession(content,save,save.read(),id->{},true);
        check(resumed.navigation.tracker.selected().equals("keeper"),"lưu lựa chọn theo dõi");
        g.teleport("training",content.maps.get("training").start);
        check(next(g).route()==null&&next(g).error().contains("Sân tập"),"map tách biệt có lý do");
        g.lab.ghost=true;g.teleport("training",Vec.ZERO);
        check(next(g).route()==null,"không hướng xuyên tường trong no clip");
    }
    void obstacleGrid() {
        String[] info={"fixture","Lưới kiểm thử","quay","12","12","3","3","#000000","0","",""};
        var rows=new java.util.ArrayList<String[]>();
        for(int y=0;y<12;y++) {
            var row=new String[13];
            Arrays.fill(row,"1");row[0]="surface";rows.add(row);
        }
        rows.add(new String[]{"block","78","0","10","148"});
        var grid=new NavGrid(new vn.benmu.world.WorldMap(info,rows));
        Vec start=new Vec(50,60),target=new Vec(125,60);
        check(!grid.line(start,target),"đường thẳng chắn tường");
        var path=grid.path(start,target,16).orElseThrow();
        check(path.points().size()>=3&&path.distance()>start.distance(target)*2,"A* vòng qua chân tường");
        for(int i=1;i<path.points().size();i++) check(grid.line(path.points().get(i-1),path.points().get(i)),"lượt A* đi được");
        rows.set(rows.size()-1,new String[]{"block","78","0","10","192"});
        grid=new NavGrid(new vn.benmu.world.WorldMap(info,rows));
        check(grid.path(start,target,16).isEmpty(),"A* từ chối vùng bị chia cắt");
    }
    void positionsAndPaint(Path dir) throws Exception {
        var g=session(content,dir,true);
        g.navigation.tracker.jumpForLab("grove");
        var first=next(g);safe(g,first);
        var foe=g.enemies().stream().filter(e->e.definition.id().equals("bamboo")).findFirst().orElseThrow();
        foe.moveTo(foe.position().add(new Vec(18,0)));
        check(!next(g).marker().equals(first.marker()),"mục tiêu di động cập nhật");
        foe.takeDamage(foe.health());
        check(next(g).marker()==null,"mục tiêu biến mất không giữ dấu");
        g.navigation.tracker.jumpForLab("post0");
        check(next(g).objective().id().equals("post0"),"Developer jump tái hiện một đèn đã thắp");
        var attempt=next(g);
        int count=g.navigation.runs();
        for(int i=0;i<2200;i++) g.navigation.refresh(now+i*50000,true);
        check(count==g.navigation.runs(),"không tính lại ở mọi frame");
        safe(g,attempt);
        var screen=new BufferedImage(384,224,BufferedImage.TYPE_INT_RGB);
        var assets=new Assets(content);
        var renderer=new WorldRenderer(assets);
        var painter=new NavigationRenderer(assets);
        var graphics=screen.createGraphics();
        renderer.draw(graphics,g,null);graphics.dispose();
        int[] before=screen.getRGB(0,0,384,224,null,0,384);
        graphics=screen.createGraphics();
        painter.draw(graphics,g,renderer.camera(),NavigationSystem.Mode.OFF,false);
        check(Arrays.equals(before,screen.getRGB(0,0,384,224,null,0,384)),"tắt chỉ đường không vẽ");
        painter.draw(graphics,g,renderer.camera(),NavigationSystem.Mode.FULL,true);graphics.dispose();
        check(!Arrays.equals(before,screen.getRGB(0,0,384,224,null,0,384)),"HUD điều hướng dựng được");
        ImageIO.write(screen,"png",dir.resolve("navigation.png").toFile());
        g.navigation.tracker.jumpForLab("trialSky");
        g.teleport("quay",content.maps.get("quay").start);
        var route=next(g);safe(g,route);
        check(route.route().gates().size()>1,"thể hiện tuyến nhiều bản đồ");
        var board=new WorldMapView(g,assets.font(13)); board.setSize(584,365);
        var picture=new BufferedImage(584,365,BufferedImage.TYPE_INT_RGB); graphics=picture.createGraphics();
        board.paint(graphics); graphics.dispose();
        ImageIO.write(picture,"png",dir.resolve("world-map.png").toFile());
    }
    void dialogueInput(Path dir) {
        var g=session(content,dir,false);
        var site=g.map().sites().stream().filter(o->o.id().equals("letter")).findFirst().orElseThrow();
        g.player().moveTo(g.map().nearest(site.position(),4,false));
        var input=new InputState();
        input.keyDown(java.awt.event.KeyEvent.VK_E);g.update(DT,input.sample(g.player().position()));
        check(g.mode()==GameSession.Mode.DIALOG,"E mở bà Mây");
        input.keyUp(java.awt.event.KeyEvent.VK_E);
        input.keyDown(java.awt.event.KeyEvent.VK_D);
        for(int i=0;i<12&&GameWindow.dialogueCommand(g.mode(),java.awt.event.KeyEvent.VK_E);i++) g.nextDialogue();
        check(g.progress().has("letter")&&g.mode()==GameSession.Mode.PLAY,"callback nhận thư");
        var position=g.player().position();
        g.update(DT,input.sample(position));
        check(g.mode()==GameSession.Mode.PLAY&&g.player().position().distance(position)>0,"không mở lại thoại và WASD chạy ngay");
        input.keyDown(java.awt.event.KeyEvent.VK_J);
        g.update(DT,input.sample(g.player().position()));
        check(g.player().attack()!=null,"tấn công được sau hội thoại");
    }
    static void run(Content c,Path dir) throws Exception {
        var suite=new NavigationChecks(c);
        suite.obstacleGrid();suite.campaign(dir);suite.crossMapAndSide(dir);suite.positionsAndPaint(dir);suite.dialogueInput(dir);
    }
}
