package vn.benmu;

import java.util.LinkedHashMap;
import java.util.Map;

/** A dialog releases only its own input lock, even when it opened another dialog. */
final class UiGate {
    private final Map<Integer,String> owners=new LinkedHashMap<>();
    private int identifier;
    Lease hold(String owner) {
        int id=++identifier;
        owners.put(id,owner);
        return new Lease(id);
    }
    boolean locked() { return !owners.isEmpty(); }
    String reason() { return locked()?String.join(" → ",owners.values()):"Không khóa"; }
    final class Lease implements AutoCloseable {
        private final int id;
        private Lease(int id) { this.id=id; }
        @Override public void close() { owners.remove(id); }
    }
}
