package com.raftime.endlessocean.isles.build;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Builds a design without Minecraft and writes it to a file for tools/isles/preview.py: java ...build.Preview DesignClass seed out.vol */
public final class Preview {
    public static void main(String[] a) throws Exception {
        String n = a[0]; long t = System.nanoTime();
        Volume v = Audit.design(n).build(Long.parseLong(a[1])); long ms = (System.nanoTime() - t) / 1000000;
        StringBuilder s = new StringBuilder(); s.append(v.nx).append(' ').append(v.nz).append(' ').append(v.ny).append(' ').append(v.sea).append(' ').append(v.yaw).append(' ').append(v.pitch).append(' ').append(v.zoom).append(' ').append(v.atX).append(' ').append(v.atY).append(' ').append(v.atZ).append(' ').append(v.light).append(' ').append(v.pal.replace(' ', '_')).append('\n');
        for (Anchor q : v.anchors) s.append(q.kind()).append('|').append(q.x()).append('|').append(q.y()).append('|').append(q.z()).append('|').append(q.arg()).append('\n');
        s.append("climate=").append(v.temp).append(' ').append(v.humid).append('\n');
        v.looks.forEach((m, l) -> s.append("look=").append(m.name()).append('>').append(l).append('\n'));
        try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(a[2])))) { byte[] b = s.toString().getBytes(StandardCharsets.UTF_8); o.writeInt(b.length); o.write(b); o.write(v.v); o.write(v.tag); o.writeInt(v.blocks.size()); for (Map.Entry<Integer, String> e : v.blocks.entrySet()) { o.writeInt(e.getKey()); o.writeUTF(e.getValue()); } }
        System.out.println(n + " seed " + a[1] + ": built in " + ms + " ms, checks " + Check.problems(v));
    }
}
