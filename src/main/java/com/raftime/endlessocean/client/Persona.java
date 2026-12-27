package com.raftime.endlessocean.client;

import com.raftime.endlessocean.echo.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.util.*;

/** One of our people as this client sees them: a villager with the looks of one of the sixty, weapon put away, busy with what the server says. */
final class Persona implements Performer {
    private static final Map<Integer, Persona> ALL = new HashMap<>();
    static void clear() { ALL.clear(); }
    static void seen(People.Seen s) { Persona p = ALL.computeIfAbsent(s.entity(), k -> new Persona()); p.who = s.who(); if (!s.move().isEmpty()) { p.move = s.move(); p.ticks = s.ticks(); p.start = -1; } if (ALL.size() > 2000 && Minecraft.getInstance().level != null) ALL.keySet().removeIf(i -> Minecraft.getInstance().level.getEntity(i) == null); }
    /** Whom this entity shows, or null. */
    static Persona of(Entity e) { return e instanceof Villager v && !v.isBaby() ? ALL.get(e.getId()) : null; }
    /** Drawn in place of the villager. */
    static void draw(RenderLivingEvent.Pre<?, ?> e) {
        if (EchoRenderer.people == null || !(of(e.getEntity()) instanceof Persona p)) return; p.run(e.getEntity()); e.setCanceled(true); EchoRenderer.people.draw(e.getEntity(), p, e.getEntity().getYRot(), e.getPartialTick(), e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight());
    }

    private String who = "", move = ""; private int ticks, start, last; private float hands, before; private boolean asleep;
    private void run(LivingEntity e) {
        if (start < 0) start = e.tickCount; asleep = e.isSleeping(); if (e.tickCount - last > 20 || e.tickCount < last) last = e.tickCount - 1;
        for (; last < e.tickCount; last++) { before = hands; hands = Math.clamp(hands + (last - start < ticks && !asleep && e.walkAnimation.speed() < 0.1f ? 0.15f : -0.15f), 0, 1); }
    }
    @Override public String who() { return who; }
    @Override public String move() { return ""; }
    @Override public int moveTicks() { return 0; }
    @Override public float moveTime(float partial) { return 1; }
    @Override public float raised(float partial) { return 0; }
    @Override public String work() { return move; }
    @Override public float working(float partial) { return before + (hands - before) * partial; }
    @Override public boolean civil() { return true; }
    @Override public String duty() { return ""; }
    @Override public Vec3 hauling() { return null; }
    @Override public void pastime(net.minecraft.util.RandomSource r) {}
}
