package com.raftime.endlessocean.grapple;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.entity.HookEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.*;

/** Riding a hook's rope: what each hook can do, who is on a rope, and what a landing after it costs. */
public final class Grapple {
    private Grapple() {}
    /** The player of this game, set by the client. */
    public static volatile Rider mine;
    /** Players moved by a test on the server. */
    public static final Map<UUID, Rider> TEST = new HashMap<>();
    public static Rider of(LivingEntity e) {
        if (!(e instanceof Player)) return null;
        if (e.level().isClientSide) { Rider r = mine; return r != null && r.p == e ? r : null; }
        Rider r = TEST.isEmpty() ? null : TEST.get(e.getUUID()); return r != null && r.p == e ? r : null;
    }

    /** Wooden, iron, diamond, and the Long Arm. */
    private static final double[] REACH = {26, 36, 46, 62}, REEL = {0.55, 0.72, 0.9, 1.15}, SWING = {0.028, 0.034, 0.04, 0.048};
    public static Swing.Rig rig(int tier) { int t = Math.clamp(tier, 0, 3); return new Swing.Rig(REACH[t] * EOConfig.HOOK_REACH.get(), REEL[t] * EOConfig.HOOK_REEL.get(), SWING[t] * EOConfig.HOOK_SWING.get()); }

    /** The rope as its owner has it. The server only passes it on, and takes the hook down when it is let go. */
    public record Rope(int hook, float length, boolean over) implements CustomPacketPayload {
        public static final Type<Rope> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "rope"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Rope> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Rope::hook, ByteBufCodecs.FLOAT, Rope::length, ByteBufCodecs.BOOL, Rope::over, Rope::new);
        @Override public Type<Rope> type() { return TYPE; }
    }

    @EventBusSubscriber(modid = EndlessOcean.ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Wire {
        @SubscribeEvent public static void register(RegisterPayloadHandlersEvent e) { e.registrar("1").playToServer(Rope.TYPE, Rope.CODEC, (r, c) -> { if (c.player() instanceof ServerPlayer p) { HookEntity h = HookEntity.of(p); if (h != null && h.getId() == r.hook()) h.told(p, r.length(), r.over()); } }); }
    }

    /** Ticks after letting go in which a landing still counts as part of the swing. */
    private static final int SOFT = 60;
    private record Leap(long at, Vec3 from) {}
    private static final Map<UUID, Leap> LEAPS = new HashMap<>();
    public static void soften(ServerPlayer p) { LEAPS.put(p.getUUID(), new Leap(p.serverLevel().getGameTime(), p.position())); }
    private static long since(ServerPlayer p) { Leap f = LEAPS.get(p.getUUID()); return f == null ? 1 << 30 : p.serverLevel().getGameTime() - f.at; }
    /** Whether a rope, or the leap from it, can have taken this player there. */
    public static boolean allows(ServerPlayer p, double x, double y, double z) {
        HookEntity h = HookEntity.of(p); Vec3 a = h == null || !h.held() ? null : h.anchor(); if (a != null) return a.distanceToSqr(x, y, z) < Math.pow(h.rig().reach() + 12, 2);
        long t = since(p); return t >= 0 && t <= SOFT && LEAPS.get(p.getUUID()).from.distanceToSqr(x, y, z) < Math.pow(2.5 * (t + 10), 2);
    }

    @EventBusSubscriber(modid = EndlessOcean.ID)
    public static final class Falls {
        /** Half the fall on the rope and for three seconds after it. HookEntity has counted only the speed they really had. */
        @SubscribeEvent public static void land(LivingFallEvent e) {
            if (!(e.getEntity() instanceof ServerPlayer p)) return; HookEntity h = HookEntity.of(p); long t = since(p); LEAPS.remove(p.getUUID());
            if (h != null && h.held() || t >= 0 && t <= SOFT) e.setDistance(e.getDistance() * 0.5f);
        }
        @SubscribeEvent public static void gone(PlayerEvent.PlayerLoggedOutEvent e) { LEAPS.remove(e.getEntity().getUUID()); }
        /** On the way up from a leap one looks like a flier; a game that hangs just then must not get its player thrown out. */
        @SubscribeEvent public static void up(PlayerTickEvent.Post e) { if (!LEAPS.isEmpty() && e.getEntity() instanceof ServerPlayer p && p.connection != null) { long t = since(p); if (t >= 0 && t <= SOFT) p.connection.clientIsFloating = false; } }
    }
}
