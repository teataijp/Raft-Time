package com.raftime.film;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** One take: how long, what the stage does each tick, and where the camera is. Times count from the first saved picture; before that it is negative. */
abstract class Shot {
    final String name; final double length; /** Seconds the world runs unseen before the first picture, and frames a still picture gets to settle. */ double runup = 8; int settle = 14; UUID ship;
    /** Parts of the staging that a comparison leaves out. */
    static boolean without(String part) { return List.of(System.getProperty("endlessocean.filmoff", "").split("_")).contains(part); }
    private double yaw = Double.NaN;
    Shot(String name, double length) { this.name = name; this.length = Double.parseDouble(System.getProperty("endlessocean.filmlength", "" + length)); }
    void tick(MinecraftServer s, double t) { Stage.trim(); Stage.steer(speed(t), place(t)); }
    /** Whether the ground is dressed as a warm reef. */
    boolean reef() { return false; }
    /** By how much the plan itself changes her step from picture to picture. */
    double bump() { return 0; }
    double speed(double t) { return 9; }
    /** Way she has made since the first picture; before it, less than nothing. */
    double way(double t) { if (t <= 0) return speed(0) * t; double s = 0; int n = 300; for (int i = 0; i < n; i++) s += speed((i + .5) * t / n) * t / n; return s; }
    /** Where the plan has the middle of her core at a time. */
    Vec3 place(double t) { return Stage.start.add(Stage.ahead(way(t) + speed(0) * runup, 0)); }
    /** The heading she is drawn with. */
    double heading(double t) { return Stage.course; }
    void tock(MinecraftServer s) {}
    void frame(Minecraft mc, Reel.Hull h, double t, float pt) { gaze(mc, t); }
    /** The captain looks past the masts to the horizon. Echoes follow a player's gaze, and where it rests on a block of the ship they search a line to where she is stored, twenty million blocks off. */
    static void gaze(Minecraft mc, double t) { var p = mc.player; if (p == null) return; p.setYRot((float) (-Math.toDegrees(Stage.course) + 17 + 2 * Math.sin(t * .5))); p.setXRot((float) (-13 + Math.sin(t * .7))); p.yRotO = p.getYRot(); p.xRotO = p.getXRot(); }
    /** Time of day, wave height, and how many Echoes are signed on. */
    long daytime() { return 11800; } double waves() { return .5; }
    /** Our own Echoes who sign on, by their names, and where they are put before it begins. */
    String[] cast() { return new String[0]; } void places() {}
    double course() { return 0; } double shallow() { return 44; } double deepest() { return 20; }
    /** The course the script steers, for paths that must not follow the small swings of the bow. */
    static double line() { return Stage.course; }
    /** Once, when all else stands. */
    void set() {}
    /** A place from which all the land and sea of the shot is seen once before it begins, so that every piece of it is built. */
    double[] survey(Reel.Hull h) { return null; }
    /** 1 where this eye is under water, 0 where it is not, -1 to leave it to the game. */
    int wet(double[] eye) { return -1; }
    /** Seen through the player's own eyes, as in the game. */
    boolean own() { return false; }
    boolean cuts(int frame) { return false; }
    /** x, y, z, yaw, pitch, field of view, roll. */
    abstract double[] camera(Reel.Hull h, double t);
    /** Her heading without the small swings of the helm, so that the camera seems to have some weight. */
    double heading(Reel.Hull h) { if (Double.isNaN(yaw)) yaw = h.yaw(); double d = h.yaw() - yaw; while (d > Math.PI) d -= 2 * Math.PI; while (d < -Math.PI) d += 2 * Math.PI; return yaw += d / 24; }
    /** From an eye and a place to look at, with the least drift of a hand. */
    static double[] look(Vec3 eye, Vec3 to, double fov, double t, double hand) {
        Vec3 d = to.subtract(eye); double y = Math.toDegrees(Math.atan2(-d.x, d.z)), p = -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        double a = Math.sin(t * .83 + 1) + .5 * Math.sin(t * 1.71 + 4), b = Math.sin(t * .97 + 2) + .5 * Math.sin(t * 1.47), c = Math.sin(t * .61 + 5);
        return new double[]{eye.x + a * .02 * hand, eye.y + b * .02 * hand, eye.z, y + b * .09 * hand, p + a * .07 * hand, fov, c * .12 * hand};
    }
}
