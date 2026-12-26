package dev.xpotato.mc.materials;

import java.io.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;

/** Immutable numeric subset of a validated catalog. Unknown values stay absent. */
public record Catalog(long revision, Map<String, Spec> specs) {
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_]*:[a-z][a-z0-9_]*");

    public record Value(BigDecimal number, String unit, String condition, String source) {}
    public record Spec(String material, Map<String, Value> properties) {
        public Spec { properties = Map.copyOf(properties); }
    }

    public Catalog {
        if (revision < 1 || specs.isEmpty()) throw new IllegalArgumentException("invalid catalog");
        specs = Map.copyOf(specs);
    }

    public Optional<Value> lookup(String spec, String property) {
        return Optional.ofNullable(specs.get(spec)).map(s -> s.properties().get(property));
    }

    public static Catalog readFixture(Reader reader) throws IOException {
        var lines = new BufferedReader(reader);
        String header = lines.readLine();
        if (header == null || !header.matches("test-v1\\t[1-9][0-9]*"))
            throw new IOException("expected test-v1");
        var owners = new HashMap<String, String>();
        var values = new HashMap<String, Map<String, Value>>();
        var units = new HashMap<String, String>();
        int line = 1;
        for (String row; (row = lines.readLine()) != null;) {
            line++;
            String[] f = row.split("\t", -1);
            if (f.length != 7 || f[4].isBlank()) throw new IOException("bad row " + line);
            for (int i : new int[]{0,1,2,5,6})
                if (!ID.matcher(f[i]).matches()) throw new IOException("bad id at " + line);
            if (!owners.computeIfAbsent(f[0], k -> f[1]).equals(f[1])
                    || !units.computeIfAbsent(f[2], k -> f[4]).equals(f[4]))
                throw new IOException("conflict at " + line);
            Value v = new Value(new BigDecimal(f[3]), f[4], f[5], f[6]);
            if (values.computeIfAbsent(f[0], k -> new HashMap<>()).putIfAbsent(f[2], v) != null)
                throw new IOException("duplicate at " + line);
        }
        var result = new HashMap<String, Spec>();
        values.forEach((k,v) -> result.put(k, new Spec(owners.get(k), v)));
        return new Catalog(Long.parseLong(header.split("\t")[1]), result);
    }
}
