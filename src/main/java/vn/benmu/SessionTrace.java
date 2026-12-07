package vn.benmu;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.List;

/** Bounded trace kept per session, so developer actions do not pollute the campaign log. */
final class SessionTrace {
    private final ArrayDeque<String> events=new ArrayDeque<>();
    private String failure="";
    long aiNanos,updateNanos,renderNanos;
    void add(String text) {
        if(events.size()==80) events.removeFirst();
        events.addLast(LocalTime.now().withNano(0)+"  "+text);
    }
    List<String> recent() { return List.copyOf(events); }
    String failure() { return failure; }
    void fault(String context,RuntimeException error) {
        var out=new StringWriter();
        error.printStackTrace(new PrintWriter(out));
        failure=context+"\n"+out;
        add("Lỗi · "+context+" · "+error.getClass().getSimpleName());
    }
    String performance() {
        final long MB=1024L*1024;
        Runtime rt=Runtime.getRuntime();
        return String.format(java.util.Locale.ROOT,"Tick %.2f ms · AI %.2f ms · render %.2f ms · heap %d MB",
            updateNanos/1e6,aiNanos/1e6,renderNanos/1e6,(rt.totalMemory()-rt.freeMemory())/MB);
    }
}
