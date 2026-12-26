package net.minecraft.util;
/** Same draws as the game's own (LegacyRandomSource is java.util.Random's generator), so charts made without Minecraft are the real ones. PlaceTest checks that on a server. */
public class RandomSource {
    private final java.util.Random r; private RandomSource(long s) { r = new java.util.Random(s); } public static RandomSource create(long s) { return new RandomSource(s); }
    public double nextDouble() { return r.nextDouble(); } public int nextInt(int n) { return r.nextInt(n); } public float nextFloat() { return r.nextFloat(); } public boolean nextBoolean() { return r.nextBoolean(); } public long nextLong() { return r.nextLong(); } public double nextGaussian() { return r.nextGaussian(); }
}
