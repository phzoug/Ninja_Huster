package vn.benmu.world;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class Tables {
    private Tables() {}
    public static InputStream open(String file) throws IOException {
        InputStream stream = Tables.class.getResourceAsStream("/" + file);
        if (stream == null) throw new FileNotFoundException("Thiếu tài nguyên: " + file);
        return stream;
    }
    public static List<String[]> read(String name) throws IOException {
        return readFile(name + ".tsv");
    }
    public static List<String[]> readFile(String file) throws IOException {
        try (var reader = new BufferedReader(new InputStreamReader(open(file), StandardCharsets.UTF_8))) {
            return reader.lines().map(line -> line.split("\\t", -1)).toList();
        }
    }
    public static int integer(String s) { return s.isEmpty() ? 0 : Integer.parseInt(s); }
    public static double number(String s) { return s.isEmpty() ? 0 : Double.parseDouble(s); }
}
