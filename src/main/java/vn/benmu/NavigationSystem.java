package vn.benmu;

import java.util.List;
import vn.benmu.model.Vec;

final class NavigationSystem {
    enum Mode {
        FULL("Đầy đủ"), BASIC("Tối giản"), OFF("Tắt");
        final String title;
        Mode(String title) { this.title=title; }
        @Override public String toString() { return title; }
    }
    record Guide(QuestTracker.Objective objective,QuestTracker.Objective effective,
                 WorldGraph.Route route,Vec marker,String error,boolean exploring,String required) {
        WorldGraph.Gate gate() { return route==null||route.gates().isEmpty()?null:route.gates().getFirst(); }
        Vec waypoint() {
            if(route==null||route.local().points().size()<2) return null;
            return route.local().points().get(1);
        }
        QuestTracker.Kind markerKind() { return gate()!=null?QuestTracker.Kind.GATE:effective.kind(); }
    }
    private static final long PERIOD=145_000_000L;
    private final GameSession game;
    final QuestTracker tracker;
    private Guide guide;
    private String map="";
    private Vec source=Vec.ZERO,destination;
    private long next,mutation=-1;
    private int posts=-1,runs;
    private boolean gateOverride;
    private boolean enabledBefore;

    NavigationSystem(GameSession game) { this.game=game;tracker=new QuestTracker(game); }
    Guide current() { return guide; }
    int runs() { return runs; }
    void invalidate() { mutation=-1;next=0; }
    void refresh(long now,boolean enabled) {
        if(!enabled) { enabledBefore=false;return; }
        boolean forced=!enabledBefore||!map.equals(game.map().id)||mutation!=game.progress().revision()||
            posts!=game.quests.postsDone()||gateOverride!=(game.lab!=null&&game.lab.gates);
        enabledBefore=true;
        if(!forced&&now<next) return;
        next=now+PERIOD;
        var obj=tracker.objective();
        Vec pos=game.player().position();
        Vec target=obj==null?null:tracker.locate(obj).orElse(null);
        if(!forced&&guide==null&&obj==null) return;
        if(!forced&&guide!=null&&guide.objective().equals(obj)&&pos.distance(source)<7&&
                (destination==null?target==null:target!=null&&destination.distance(target)<7)) return;
        mutation=game.progress().revision();posts=game.quests.postsDone();map=game.map().id;
        gateOverride=game.lab!=null&&game.lab.gates;
        source=pos;destination=target;
        guide=obj==null?null:plan(obj,target);
        runs++;
    }
    private Guide plan(QuestTracker.Objective obj,Vec target) {
        Guide first=attempt(obj,obj,target,"");
        if(first.route()!=null||first.exploring()||tracker.selected().equals("main")) return first;
        if(!first.required().isEmpty()) {
            var prerequisite=tracker.prerequisite(first.required());
            if(prerequisite!=null&&!prerequisite.equals(obj)) {
                Guide prior=attempt(obj,prerequisite,tracker.locate(prerequisite).orElse(null),
                    first.error()+" Trước hết: "+prerequisite.action()+".");
                if(prior.route()!=null||prior.exploring()) return prior;
            }
        }
        QuestTracker.Objective main=tracker.main();
        if(main!=null&&!main.equals(obj)&&!first.required().isEmpty()) {
            Guide prior=attempt(obj,main,tracker.locate(main).orElse(null),first.error()+" Trước hết: "+main.action()+".");
            if(prior.route()!=null) return prior;
        }
        return first;
    }
    private Guide attempt(QuestTracker.Objective outer,QuestTracker.Objective task,Vec goal,String context) {
        if(goal==null) return new Guide(outer,task,null,null,"Chưa thấy mục tiêu ở khu vực này.",false,"");
        if(task.id().isEmpty()&&task.map().equals(game.map().id))
            return new Guide(outer,task,null,null,context,true,"");
        double radius=switch(task.kind()) {
            case FIGHT, OBSERVE -> 25;
            default -> 18;
        };
        var graph=game.data.navigationGraph();
        var route=graph.route(game,task.map(),goal,radius);
        if(route.isPresent()) {
            var path=route.get();
            Vec marker=path.gates().isEmpty()?goal:path.gates().getFirst().site().position();
            return new Guide(outer,task,path,marker,context,false,"");
        }
        var closed=graph.route(game,task.map(),goal,radius,true).stream().flatMap(r->r.gates().stream())
            .filter(g->!graph.open(game,g)).findFirst();
        if(closed.isPresent()) {
            var gate=closed.get();
            String reason=game.quests.blocked(gate.site());
            return new Guide(outer,task,null,null,"Lối khóa · "+(reason.isEmpty()?"Đường tắt chưa mở.":reason),
                false,game.quests.requirement(gate.site()));
        }
        String error=game.map().id.equals("training")?"Sân tập không nối với thế giới.":"Không tìm được lối đi hợp lệ từ vị trí này.";
        return new Guide(outer,task,null,null,error,false,"");
    }
}
