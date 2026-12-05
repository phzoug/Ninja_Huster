package vn.benmu.model;

import java.util.*;

public final class Progress {
    public static final Set<String> TRIALS=Set.of("trialGarden","trialRuins","trialWorks","trialKiln","trialCrypt","trialSky");
    private final Set<String> flags=new LinkedHashSet<>(), seen=new LinkedHashSet<>(), visited=new LinkedHashSet<>();
    private String verdict="";
    private String tracked="main";
    private long revision;
    public boolean has(String id) { return flags.contains(id); }
    public void mark(String id) { if(!id.isBlank()&&flags.add(id)) revision++; }
    public void clear(String id) { if(flags.remove(id)) revision++; }
    public void observe(String id) { if(seen.add(id)) revision++; }
    public void visit(String id) { if(visited.add(id)) revision++; }
    public Set<String> flags() { return Collections.unmodifiableSet(flags); }
    public Set<String> seen() { return Collections.unmodifiableSet(seen); }
    public Set<String> visited() { return Collections.unmodifiableSet(visited); }
    public String tracked() { return tracked; }
    public void track(String id) { if(!tracked.equals(id)) { tracked=id;revision++; } }
    public long revision() { return revision; }
    public void reopenVerdict() { if(!verdict.isEmpty()) { verdict="";revision++; } clear("atlasEnd"); }
    public String verdict() { return verdict; }
    public void decide(String id) {
        if(!Set.of("public","sealed").contains(id)) throw new IllegalArgumentException("Phán quyết không hợp lệ");
        if(!verdict.equals(id)) { verdict=id;revision++; } mark("atlasEnd");
    }
    public boolean allows(String gate) {
        return switch(gate) {
            case "" -> true;
            case "fiveTrials" -> has("counterfeit")&&has("trueOrder")
                    &&TRIALS.stream().filter(s->!s.equals("trialSky")).allMatch(this::has);
            case "allTrials" -> !verdict.isEmpty()&&TRIALS.stream().allMatch(this::has);
            default -> has(gate);
        };
    }
    public String goal() {
        if(has("atlasPrize")) return "finished";
        if(!verdict.isEmpty()) return "report";
        if(has("complete")) return "complete";
        if(has("ended")) {
            for(String flag:List.of("coast","cave","peak")) if(!has(flag)) return flag;
            return "windAltar";
        }
        for(String flag:List.of("letter","grove","marsh","tower")) if(!has(flag)) return flag;
        return "altar";
    }
}
