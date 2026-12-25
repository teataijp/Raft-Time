package com.raftime.endlessocean.crew;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.*;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.*;

/** What clients need to point at ships, and the pointing itself. */
public final class CrewNet {
    private CrewNet() {}
    /** The player points at a ship. */
    public record Point(UUID ship) implements CustomPacketPayload {
        public static final Type<Point> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "point"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Point> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Point::ship, Point::new);
        @Override public Type<Point> type() { return TYPE; }
    }
    /** Ships in sight that can be marked, those of the own team, and the marked one with its name. */
    public record Sight(List<UUID> foes, List<UUID> own, Optional<UUID> mark, Component name) implements CustomPacketPayload {
        public static final Type<Sight> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "sight"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sight> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(256)), Sight::foes, UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(256)), Sight::own, ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Sight::mark, ComponentSerialization.STREAM_CODEC, Sight::name, Sight::new);
        @Override public Type<Sight> type() { return TYPE; }
    }
    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1"); r.playToClient(Sight.TYPE, Sight.CODEC, (p, c) -> CrewClient.receive(p)); r.playToServer(Point.TYPE, Point.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer s) Crews.point(s, p.ship()); });
    }
    private static final Map<UUID, Sight> SENT = new HashMap<>();
    static void clear() { SENT.clear(); }
    static void sync(ServerLevel l, Fleet f) {
        SENT.keySet().removeIf(id -> l.getServer().getPlayerList().getPlayer(id) == null);
        for (ServerPlayer p : l.players()) {
            List<UUID> foes = new ArrayList<>(), own = new ArrayList<>(); UUID mark = null;
            for (Vessel v : f.all()) { if (foes.size() + own.size() > 250) break; if (v.at.distanceToSqr(p.position()) > 180 * 180 || !v.loaded(l)) continue; if (Rules.target(l, p.getUUID(), v)) foes.add(v.id); else if (Diplomacy.owns(v, p.getUUID())) { own.add(v.id); Company c = Crews.company(v.id); if (c != null && c.mark != null) mark = c.mark; } }
            Vessel m = f.get(mark); Sight now = new Sight(foes, own, Optional.ofNullable(m == null ? null : mark), m == null ? Component.empty() : Fleet.title(m)); if (now.equals(SENT.put(p.getUUID(), now))) continue; PacketDistributor.sendToPlayer(p, now);
        }
    }
}
