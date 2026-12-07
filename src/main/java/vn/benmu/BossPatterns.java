package vn.benmu;

import java.util.*;
import vn.benmu.model.Vec;
import vn.benmu.combat.Projectile.Art;
import vn.benmu.Enemy.Pattern;
import vn.benmu.Enemy.Cue;

final class BossPatterns {
    private BossPatterns() {}
    static Map<String,List<Pattern>> all() {
        return Map.ofEntries(
            Map.entry("bamboo",List.of(zone("stomp",54,.58,1.22,28,"stone"),fan("thorn",113,.68,1.0,Art.THORN,3,.22))),
            Map.entry("frog",List.of(leap("leap",82,.64,1.15,23,"water"),fan("spray",112,.74,1.13,Art.ORB,5,.25))),
            Map.entry("squid",List.of(fan("wash",126,.8,.95,Art.ORB,5,.18),cross("pools",117,.73,1.10,18,"water"))),
            Map.entry("samurai",List.of(rush("slash",84,.70,1.1,39),zone("guard",35,.8,1.2,18,"stone"))),
            Map.entry("tengu",List.of(fan("gust",123,.61,1.13,Art.FEATHER,5,.20),cross("cross",119,.66,.97,22,"frost"))),
            Map.entry("raccoonBoss",List.of(cross("decoy",99,.78,.88,16,"bloom"),rush("pounce",60,.48,1.04,26))),
            Map.entry("cyclops",List.of(fan("ray",139,.65,1.15,Art.ICE,3,.13),zone("stamp",48,.68,1.3,28,"stone"))),
            Map.entry("slimeBoss",List.of(leap("jump",89,.8,1.25,27,"water"),
                new Pattern("split",108,.7,1.1,(e,g)->g.summon(e,"slime",e.attackStage())))),
            Map.entry("flameBoss",List.of(cross("embers",122,.74,1.15,22,"flame"),fan("flare",115,.65,1.04,Art.FIRE,5,.22))),
            Map.entry("spiritBoss",List.of(cross("haunt",120,.57,1.1,18,"ghost"),fan("apparitions",111,.72,1.2,Art.GHOST,3,.34))),
            Map.entry("dragonBoss",List.of(
                new Pattern("orbit",146,.77,1.27,(e,g)->{
                    var cues=orbit(e);
                    for(Cue cue:cues) if(cue.radius()==0)
                        g.enemyShot(cue.from(),cue.to().sub(cue.from()).unit(),Art.ICE,127);
                    g.hazard(e.target(),23,.38,"frost",2,e);
                },(e,g)->orbit(e)),cross("gale",138,.69,1.1,23,"frost"))));
    }
    static Map<String,Pattern> regular() {
        return Map.ofEntries(
            Map.entry("pounce",rush("pounce",35,.38,.5,19)),
            Map.entry("flank",leap("dive",45,.35,.48,14,"wind")),
            Map.entry("beam",fan("ray",92,.49,.55,Art.ORB,1,0)),
            Map.entry("coil",rush("coil",48,.48,.68,33)),
            Map.entry("tank",zone("slam",32,.58,.66,19,"stone")),
            Map.entry("pollen",cross("pollen",54,.58,.64,12,"bloom")),
            Map.entry("bounce",leap("bounce",53,.49,.59,14,"water")),
            Map.entry("kite",fan("volley",99,.44,.61,Art.ARROW,2,.21)),
            Map.entry("current",fan("water",82,.46,.51,Art.ORB,2,.23)),
            Map.entry("thief",rush("snatch",44,.32,.53,21)),
            Map.entry("support",new Pattern("chant",71,.46,.60,(e,g)->{
                for(Enemy ally:g.enemies()) if(ally!=e&&ally.alive()&&ally.position().distance(e.position())<52) ally.heal(.75);
                g.hazard(e.target(),13,.32,"ghost",1,e);
            })));
    }
    private static List<Cue> orbit(Enemy e) {
        List<Cue> result=new ArrayList<>();
        for(int i=0;i<5+e.attackStage();i++) {
            Vec p=e.target().add(Vec.polar(i*Math.PI*2/(5+e.attackStage())).mul(40));
            result.add(Cue.ray(p,e.target()));
        }
        result.add(Cue.area(e.target(),23));
        return result;
    }
    private static List<Cue> fanCues(Enemy e,int count,double gap) {
        List<Cue> cues=new ArrayList<>();
        int shots=count+(e.attackStage()==3?2:0);
        for(int i=0;i<shots;i++) {
            Vec dir=Vec.polar(e.aim().angle()+(i-(shots-1)/2.0)*gap);
            Vec origin=e.position().add(dir.mul(e.radius()+2));
            cues.add(Cue.ray(origin,origin.add(dir.mul((112+12*e.attackStage())*1.05))));
        }
        return cues;
    }
    private static Pattern fan(String name,double reach,double tell,double recovery,Art art,int count,double gap) {
        return new Pattern(name,reach,tell,recovery,(e,g)->{
            for(Cue cue:fanCues(e,count,gap)) g.enemyShot(cue.from(),cue.to().sub(cue.from()).unit(),art,112+12*e.attackStage());
        },(e,g)->fanCues(e,count,gap));
    }
    private static Pattern zone(String name,double reach,double tell,double recovery,double radius,String effect) {
        return new Pattern(name,reach,tell,recovery,(e,g)->g.hazard(e.position(),radius+2*e.attackStage(),.14,effect,e.definition.boss()?2:1,e),
            (e,g)->List.of(Cue.area(e.position(),radius+2*e.attackStage())));
    }
    private static List<Cue> crossCues(Enemy e,double radius) {
        List<Cue> cues=new ArrayList<>();
        cues.add(Cue.area(e.target(),radius));
        if(e.definition.boss()) for(int i=0;i<e.attackStage()+1;i++) {
            Vec offset=Vec.polar(e.aim().angle()+Math.PI/2+i*Math.PI).mul(radius*1.7+i*4);
            cues.add(Cue.area(e.target().add(offset),radius*.82));
        }
        return cues;
    }
    private static Pattern cross(String name,double reach,double tell,double recovery,double radius,String effect) {
        return new Pattern(name,reach,tell,recovery,(e,g)->{
            var cues=crossCues(e,radius);
            for(int i=0;i<cues.size();i++) {
                var cue=cues.get(i);
                g.hazard(cue.from(),cue.radius(),i==0?.32:.42+i*.09,effect,i==0&&e.definition.boss()?2:1,e);
            }
        },(e,g)->crossCues(e,radius));
    }
    private static Vec rushTo(Enemy e,GameSession g,double length) {
        return g.map().slide(e.position(),e.aim().mul(length),e.radius(),e.definition.air(),false);
    }
    private static Pattern rush(String name,double reach,double tell,double rest,double length) {
        return new Pattern(name,reach,tell,rest,(e,g)->{
            Vec origin=e.position(),landing=rushTo(e,g,length);
            e.moveTo(landing);
            for(int i=1;i<=3;i++) g.hazard(origin.add(landing.sub(origin).mul(i/3.0)),10,.06,"stone",e.definition.boss()?2:1,e);
        },(e,g)->{
            Vec origin=e.position(),span=rushTo(e,g,length).sub(origin);
            return List.of(Cue.area(origin.add(span.mul(1.0/3)),10),Cue.area(origin.add(span.mul(2.0/3)),10),Cue.area(origin.add(span),10));
        });
    }
    private static Vec leapTo(Enemy e,GameSession g,double reach) {
        Vec delta=e.target().sub(e.position());
        return g.map().slide(e.position(),delta.mul(Math.min(1,reach/Math.max(1,delta.length()))),e.radius(),e.definition.air(),false);
    }
    private static Pattern leap(String name,double reach,double tell,double rest,double radius,String effect) {
        return new Pattern(name,reach,tell,rest,(e,g)->{
            e.moveTo(leapTo(e,g,reach));
            g.hazard(e.position(),radius,.12,effect,1,e);
        },(e,g)->List.of(Cue.area(leapTo(e,g,reach),radius)));
    }
}
