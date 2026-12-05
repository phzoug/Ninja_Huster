package vn.benmu;

import java.util.*;
import vn.benmu.model.Progress;
import vn.benmu.model.Vec;
import vn.benmu.world.WorldMap;

/** Maps the game's actual quest flags to ordered tasks and live world targets. */
final class QuestTracker {
    enum Kind {
        NPC("letter"), FIGHT("swordIcon"), OBSERVE("talisman"), ITEM("chest"), EXPLORE("talisman"),
        GATE("key"), RETURN("stamp"), NONE("letter");
        final String icon;
        Kind(String icon) { this.icon=icon; }
    }
    record Objective(String title,String action,String map,String id,Kind kind,String progress) {
        Objective status(String value) { return new Objective(title,action,map,id,kind,value); }
    }
    record Track(String id,String title) {
        @Override public String toString() { return title; }
    }
    static final List<Track> TRACKS=List.of(new Track("main","Nhiệm vụ chính"),
        new Track("knife","Phi đao của cô Diều"),new Track("keeper","Mặt dây của Ông Vỏ"),
        new Track("smith","Lông nhẹ của bác Đe"),new Track("lift","Mở cầu thợ mỏ"),
        new Track("fishing","Câu cá"),new Track("ore","Thu quặng"));
    // Completion flags in their true order. The bridge briefing advances through a real NPC interaction.
    static final List<String> MILESTONES=List.of("letter","grove","clue","post2","post0","post1","tower","ended",
        "coast","cave","peak","complete","archiveBrief","trialGarden","trialRuins","sluice",
        "trialWorks","counterfeit","trialKiln","trialCrypt","trueOrder","trialSky","atlasEnd","atlasPrize");

    private final GameSession game;
    QuestTracker(GameSession game) { this.game=game; }
    String selected() { return game.progress().tracked(); }
    void select(String id) {
        if(TRACKS.stream().noneMatch(t->t.id().equals(id))) throw new IllegalArgumentException("Mã nhiệm vụ không có: "+id);
        if(selected().equals(id)) return;
        game.progress().track(id);
        game.save();
    }
    Objective objective() {
        String id=selected();
        if(id.equals("main")) return main();
        Objective side=switch(id) {
            case "knife" -> knife();
            case "keeper" -> gift("keeperQuest","coastCache","coast","keeperTalk","Mặt dây của Ông Vỏ","Ông Vỏ");
            case "smith" -> gift("smithQuest","caveCache","cave","smithTalk","Lông nhẹ của bác Đe","Bác Đe");
            case "lift" -> game.progress().has("lift")?null:
                at("Mở cầu thợ mỏ","Trang bị Búa mỏ rồi dùng chốt cầu","cave","lever",Kind.EXPLORE).status("0/1 chốt cầu");
            case "fishing" -> harvest("Câu cá",true);
            case "ore" -> harvest("Thu quặng",false);
            default -> null;
        };
        if(side!=null) return side;
        game.progress().track("main");
        return main();
    }
    Objective main() {
        int done=0;
        for(String flag:MILESTONES) if(reached(flag)) done++;
        String progress=done+"/"+MILESTONES.size()+" mốc";
        for(String flag:MILESTONES) {
            if(reached(flag)) continue;
            Objective o=task(flag);
            return o.status(progress+(flag.startsWith("post")?" · "+game.quests.postsDone()+"/3 đèn":""));
        }
        return null;
    }
    Objective prerequisite(String flag) {
        return switch(flag) {
            case "marsh" -> List.of("clue","post2","post0","post1").stream().filter(f->!reached(f)).findFirst().map(this::task).orElse(null);
            case "fiveTrials" -> List.of("trialGarden","trialRuins","sluice","trialWorks","counterfeit","trialKiln","trialCrypt","trueOrder")
                .stream().filter(f->!reached(f)).findFirst().map(this::task).orElse(null);
            case "allTrials" -> reached("trialSky")?task("atlasEnd"):task("trialSky");
            case "lift" -> at("Mở cầu thợ mỏ","Dùng Búa mỏ trên chốt cầu","cave","lever",Kind.EXPLORE);
            default -> MILESTONES.contains(flag)?task(flag):null;
        };
    }
    private Objective task(String flag) {
        return switch(flag) {
            case "letter" -> at("Nhận mật thư Lau Xám","Nói chuyện với bà Mây","quay","letter",Kind.NPC);
            case "grove" -> foe("Theo dấu người đưa tin","Hạ Ông Tre","grove","bamboo");
            case "clue" -> at("Phục nguyên mật hiệu","Đọc bia ghi thứ tự thắp đèn","marsh","clue",Kind.EXPLORE);
            case "post2" -> at("Phục nguyên mật hiệu","Thắp đèn Đông","marsh","post2",Kind.EXPLORE);
            case "post0" -> at("Phục nguyên mật hiệu","Thắp đèn Tây","marsh","post0",Kind.EXPLORE);
            case "post1" -> at("Phục nguyên mật hiệu","Thắp đèn Giữa","marsh","post1",Kind.EXPLORE);
            case "tower" -> foe("Đối chiếu lệnh ở tháp","Hạ Ếch Già","tower","frog");
            case "ended" -> at("Mở mật thư trước cửa xả","Đọc thư ở cửa xả","tower","altar",Kind.EXPLORE);
            case "coast" -> foe("Tìm nguyên do nước đục","Hạ Mực Rêu","coast","squid");
            case "cave" -> foe("Khơi lại mạch nước ngầm","Hạ Giáp Đỏ","cave","samurai");
            case "peak" -> foe("Tìm chuông gió đầu nguồn","Hạ Thần Gió","peak","tengu");
            case "complete" -> at("Treo lại bùa đầu nguồn","Treo bùa vào trụ chuông","peak","windAltar",Kind.ITEM);
            case "archiveBrief" -> at("Điều tra Hội Mặt Trắng","Hỏi ông Mực tại bàn lưu trữ","archive","atlasDesk",Kind.NPC);
            case "trialGarden" -> foe("Thu thập dấu xác nhận","Hạ Chồn Chúa","garden","raccoonBoss");
            case "trialRuins" -> foe("Thu thập dấu xác nhận","Hạ Độc Nhãn","ruins","cyclops");
            case "sluice" -> at("Điều tra Hội Mặt Trắng","Mở van tại thác để vào kho mực","falls","fallsSluice",Kind.EXPLORE);
            case "trialWorks" -> foe("Tìm khuôn mực giả","Hạ Khối Nhầy","works","slimeBoss");
            case "counterfeit" -> at("Tìm khuôn mực giả","Kiểm tra khuôn mực răng sứt","works","sealProof",Kind.ITEM);
            case "trialKiln" -> foe("Thu thập dấu xác nhận","Hạ Lửa Lớn","kiln","flameBoss");
            case "trialCrypt" -> foe("Tìm bản lệnh chưa niêm","Hạ Bóng Trắng","crypt","spiritBoss");
            case "trueOrder" -> at("Tìm bản lệnh chưa niêm","Kiểm tra bản lệnh","crypt","orderProof",Kind.ITEM);
            case "trialSky" -> foe("Đài Thiên Ấn","Hạ Rồng Lam","sky","dragonBoss");
            case "atlasEnd" -> at("Phán quyết cuối cùng","Đặt ấn và chọn cách xử lý hồ sơ","sky","skyBell",Kind.EXPLORE);
            case "atlasPrize" -> at("Báo cáo với ông Mực","Về gặp ông Mực nhận Cúp Sáu Dấu","archive","expPrize",Kind.RETURN);
            default -> throw new IllegalStateException(flag);
            };
    }
    private boolean reached(String flag) {
        Progress p=game.progress();
        return switch(flag) {
            case "clue" -> p.has("clue")||p.has("marsh")||game.quests.postsDone()>0;
            case "post2","post0","post1" -> p.has("marsh")||
                (game.map().id.equals("marsh")&&game.quests.lit(flag.charAt(4)-'0'));
            case "atlasEnd" -> !p.verdict().isEmpty();
            case "archiveBrief" -> p.has(flag)||p.has("counterfeit")||p.has("trueOrder")||!p.verdict().isEmpty();
            default -> p.has(flag);
        };
    }
    private Objective knife() {
        var p=game.progress();
        if(p.has("knifeQuest")) return null;
        if(!p.has("mentorBrief")) return at("Phi đao của cô Diều","Hỏi cô Diều về đội tuần đê","archive","patrolMentor",Kind.NPC).status("0/3 bước");
        if(!p.seen().contains("bat")) return at("Phi đao của cô Diều","Quan sát dơi trong rừng","grove","bat",Kind.OBSERVE).status("1/3 bước");
        if(!p.seen().contains("reed")) return at("Phi đao của cô Diều","Quan sát tre con trong rừng","grove","reed",Kind.OBSERVE).status("2/3 bước");
        return at("Phi đao của cô Diều","Quay lại báo với cô Diều","archive","patrolMentor",Kind.RETURN).status("Đủ hai loài");
    }
    private Objective gift(String flag,String cache,String map,String npc,String title,String who) {
        var p=game.progress();
        if(p.has(flag)) return null;
        if(p.has(cache)) return at(title,"Về đưa kỷ vật cho "+who,map,npc,Kind.RETURN).status("Đã có kỷ vật");
        if(!p.has("brief-"+flag)) return at(title,"Hỏi "+who+" về kỷ vật",map,npc,Kind.NPC).status("Chưa hỏi NPC");
        if(game.map().id.equals(map)&&game.revealed(cache))
            return at(title,"Thu kỷ vật vừa lộ ra",map,cache,Kind.ITEM).status("Đã phát hiện");
        return at(title,"Tìm dấu bí mật và thổi sáo khi đến gần",map,"",Kind.EXPLORE).status("Chưa thấy kỷ vật");
    }
    private Objective harvest(String title,boolean fish) {
        var p=game.progress();
        String a=fish?"fishQuay":"oreCave",b=fish?"fishFalls":"oreWorks";
        if(p.has(a)&&p.has(b)) return null;
        if(fish&&!game.owns("fishing"))
            return at(title,"Mở van ở thác để nhận cần câu","falls","fallsSluice",Kind.EXPLORE).status("Chưa có cần câu");
        if(!fish&&!game.owns("pickaxe"))
            return foe(title,"Hạ Khối Nhầy để nhận cuốc đá","works","slimeBoss").status("Chưa có cuốc đá");
        boolean second=p.has(a)||(!p.has(b)&&game.map().id.equals(fish?"falls":"works"));
        return at(title,fish?"Trang bị cần câu rồi tương tác với biển":"Trang bị cuốc đá rồi tương tác với mạch quặng",
            second?(fish?"falls":"works"):(fish?"quay":"cave"),second?b:a,Kind.ITEM)
            .status((p.has(a)||p.has(b)?"1":"0")+"/2 điểm");
    }
    void jumpForLab(String id) {
        if(game.lab==null) throw new IllegalStateException("Chỉ dùng trong Developer Mode");
        int stage=MILESTONES.indexOf(id);
        if(stage<0) throw new IllegalArgumentException("Mốc không tồn tại");
        var p=game.progress();
        p.reopenVerdict();
        for(int i=0;i<MILESTONES.size();i++) {
            String flag=MILESTONES.get(i);
            p.clear(flag);
            if(flag.startsWith("post")||flag.equals("atlasEnd")) continue;
            if(i<stage) p.mark(flag);
        }
        if(stage>MILESTONES.indexOf("post1")) p.mark("marsh"); else p.clear("marsh");
        if(stage>MILESTONES.indexOf("atlasEnd")) p.decide("public");
        select("main");
        Objective target=main();
        if(target==null) return;
        game.reloadLabScene(target.map());
        if(id.startsWith("post")) game.quests.restorePostsForLab(stage-MILESTONES.indexOf("post2"));
        game.navigation.invalidate();
    }
    Optional<Vec> locate(Objective objective) {
        WorldMap map=game.data.maps.get(objective.map());
        if(objective.id().isEmpty()) return Optional.of(map.start);
        if(objective.kind()==Kind.FIGHT||objective.kind()==Kind.OBSERVE) {
            if(map==game.map()) return game.enemies().stream()
                .filter(e->e.alive()&&!e.labSpawned&&e.definition.id().equals(objective.id()))
                .map(Enemy::position).min(Comparator.comparingDouble(game.player().position()::distance));
            return map.enemies().stream().filter(e->e.id().equals(objective.id())).map(WorldMap.Spawn::position).findFirst();
        }
        return map.sites().stream().filter(s->s.id().equals(objective.id())&&(map!=game.map()||game.quests.visible(s)))
            .map(WorldMap.Site::position).findFirst();
    }
    private static Objective foe(String title,String action,String map,String id) { return at(title,action,map,id,Kind.FIGHT); }
    private static Objective at(String title,String action,String map,String id,Kind kind) {
        return new Objective(title,action,map,id,kind,"");
    }
}
