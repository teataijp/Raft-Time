package com.raftime.endlessocean.isles;
import com.raftime.endlessocean.isles.build.*;
import java.io.*; import java.nio.file.*; import java.util.*; import java.util.zip.*;
/** dump DIR SEEDS: every design as this code draws it, before and after Escape.free. diff OLDDIR NEWDIR: one line for each drawing that is not the same. See tools/isles/drawdiff.sh */
public final class DrawDiff {
    public static void main(String[] a) throws Exception {
        if (a[0].equals("dump")) { Path d = Files.createDirectories(Path.of(a[1])); for (Layout l : Layouts.game().all()) { if (l.gen() == 1 || l.no() == 0) continue; for (String s : a[2].split(",")) { String n = String.format("%03d_%s_%s", l.no(), l.key().replace('/', '-'), s); try { Volume v = l.design().build(Long.parseLong(s)); write(d.resolve(n + ".raw"), v); Rim.fade(v); Escape.free(v); write(d.resolve(n + ".end"), v); } catch (RuntimeException x) { Files.writeString(d.resolve(n + ".fail"), x.toString()); } } } return; }
        Path o = Path.of(a[1]), n = Path.of(a[2]); List<String> names; try (var f = Files.list(n)) { names = f.map(p -> p.getFileName().toString()).filter(p -> p.endsWith(".raw")).map(p -> p.substring(0, p.length() - 4)).sorted().toList(); }
        for (String k : names) { if (!Files.exists(o.resolve(k + ".raw"))) { System.out.println(k + "\tNEW"); continue; } String raw = diff(o.resolve(k + ".raw"), n.resolve(k + ".raw")); if (raw != null) System.out.println(k + "\tDESIGN\t" + raw); else { String end = diff(o.resolve(k + ".end"), n.resolve(k + ".end")); System.out.println(k + (end == null ? "\tsame" : "\tescape only\t" + end)); } }
    }
    private static void write(Path p, Volume v) throws IOException { try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(p))))) { o.writeInt(v.nx); o.writeInt(v.nz); o.writeInt(v.ny); o.writeInt(v.sea); o.write(v.v); var b = new TreeMap<>(v.blocks); o.writeInt(b.size()); for (var e : b.entrySet()) { o.writeInt(e.getKey()); o.writeUTF(e.getValue()); } } }
    private record Vol(int nx, int nz, int ny, int sea, byte[] v, Map<Integer, String> blocks) {}
    private static Vol read(Path p) throws IOException { try (DataInputStream i = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(p))))) { int x = i.readInt(), z = i.readInt(), y = i.readInt(), s = i.readInt(); byte[] v = i.readNBytes(x * z * y); Map<Integer, String> b = new HashMap<>(); for (int k = i.readInt(); k > 0; k--) b.put(i.readInt(), i.readUTF()); return new Vol(x, z, y, s, v, b); } }
    private static String diff(Path p, Path q) throws IOException {
        Vol a = read(p), b = read(q); if (a.nx != b.nx || a.nz != b.nz || a.ny != b.ny) return "size " + a.nx + "x" + a.nz + "x" + a.ny + " -> " + b.nx + "x" + b.nz + "x" + b.ny;
        int cells = 0, x0 = 9999, x1 = -9999, y0 = 9999, y1 = -9999, z0 = 9999, z1 = -9999; Map<String, Integer> what = new HashMap<>(); Map<String, Integer> where = new HashMap<>(); Mat[] m = Mat.values();
        for (int i = 0; i < a.v.length; i++) { String s = a.blocks.get(i), t = b.blocks.get(i); if (a.v[i] == b.v[i] && Objects.equals(s, t)) continue; cells++; int y = i % a.ny - a.sea, c = i / a.ny, x = c % a.nx - a.nx / 2, z = c / a.nx - a.nz / 2; x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y); z0 = Math.min(z0, z); z1 = Math.max(z1, z); what.merge(m[a.v[i] & 255] + ">" + m[b.v[i] & 255], 1, Integer::sum); where.merge(Math.floorDiv(x, 16) * 16 + 8 + " " + (Math.floorDiv(z, 16) * 16 + 8), 1, Integer::sum); }
        if (cells == 0) return null; return cells + " cells\tx " + x0 + ".." + x1 + " y " + y0 + ".." + y1 + " z " + z0 + ".." + z1 + "\t" + top(what, 5) + "\tmost near (x z) " + top(where, 3);
    }
    private static String top(Map<String, Integer> m, int n) { StringBuilder b = new StringBuilder(); m.entrySet().stream().sorted((p, q) -> q.getValue() - p.getValue()).limit(n).forEach(e -> b.append(b.isEmpty() ? "" : ", ").append(e.getKey()).append(' ').append(e.getValue())); return b.toString(); }
}
