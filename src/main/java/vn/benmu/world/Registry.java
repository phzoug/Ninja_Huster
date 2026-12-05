package vn.benmu.world;

import java.util.*;
import java.util.function.Function;

/** Stores typed game definitions keyed by stable data IDs. */
public final class Registry<T> {
    private final Map<String, T> entries = new LinkedHashMap<>();
    public Registry(List<String[]> rows, Function<String[], T> reader) {
        for (String[] row : rows) {
            if (entries.putIfAbsent(row[0], reader.apply(row)) != null)
                throw new IllegalArgumentException("Trùng ID: " + row[0]);
        }
    }
    public T get(String id) {
        T value = entries.get(id);
        if (value == null) throw new IllegalArgumentException("ID không tồn tại: " + id);
        return value;
    }
    public boolean has(String id) { return entries.containsKey(id); }
    public Set<String> ids() { return Collections.unmodifiableSet(entries.keySet()); }
    public Collection<T> values() { return Collections.unmodifiableCollection(entries.values()); }
}
