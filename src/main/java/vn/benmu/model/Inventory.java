package vn.benmu.model;

import java.util.*;

public final class Inventory {
    private final Set<String> treasures=new LinkedHashSet<>();
    private final Set<String> bonusWeapons=new LinkedHashSet<>();
    private int coins,rations;
    private String weapon="sword";
    public int coins() { return coins; }
    public int rations() { return rations; }
    public String weapon() { return weapon; }
    public Set<String> treasures() { return Collections.unmodifiableSet(treasures); }
    public Set<String> bonusWeapons() { return Collections.unmodifiableSet(bonusWeapons); }
    public void addCoins(int amount) { coins=(int)Math.clamp((long)coins+amount,0,99999); }
    public void addRations(int amount) { rations=(int)Math.clamp((long)rations+amount,0,5); }
    public boolean spend(int cost) {
        if(cost<0 || coins<cost) return false;
        coins-=cost;
        return true;
    }
    public boolean consumeRation() {
        if(rations==0) return false;
        rations--;
        return true;
    }
    public void equip(String id) { weapon=Objects.requireNonNull(id); }
    public void treasure(String id) { treasures.add(id); }
    public void grantWeapon(String id) { bonusWeapons.add(id); }
}
