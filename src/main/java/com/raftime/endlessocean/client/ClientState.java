package com.raftime.endlessocean.client;

import com.raftime.endlessocean.net.Net;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.ship.Ships;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

/** What this client knows about the voyage. Values between packets are eased, never predicted. */
public final class ClientState {
    private ClientState() {}
    /** One ship in sight, eased between packets. */
    public static final class Seen {
        public Net.Ship is; public float rudder, rudderOld, anchor, anchorOld, speed;
        private ClientSubLevel seen;
        /** Whether all of its blocks are on the screen yet, asked anew whenever the structure is sent again. Until then the sea is not cut open for it and nothing is said about it. */
        public boolean drawn() {
            ClientSubLevel s = sub(); if (s == null) return false; if (s == seen) return true; var r = s.getRenderData(); var b = s.getPlot().getBoundingBox(); if (r == null || b == null) return false;
            for (int x = b.minX() >> 4; x <= b.maxX() >> 4; x++) for (int y = b.minY() >> 4; y <= b.maxY() >> 4; y++) for (int z = b.minZ() >> 4; z <= b.maxZ() >> 4; z++) if (!r.isSectionCompiled(x, y, z)) return false;
            seen = s; return true;
        }
        void step() { rudderOld = rudder; rudder += net.minecraft.util.Mth.clamp((is.rudder() - rudder) * 0.35f, -0.048f, 0.048f); anchorOld = anchor; anchor += (is.anchor() - anchor) * 0.35f; speed += (is.speed() - speed) * 0.2f; }
        public ClientSubLevel sub() { var l = Minecraft.getInstance().level; return l != null && Ships.byId(l, is.id()) instanceof ClientSubLevel c ? c : null; }
        public net.minecraft.core.Direction facing() { return net.minecraft.core.Direction.from3DDataValue(is.facing()); }
    }
    public static final Map<UUID, Seen> FLEET = new HashMap<>();
    /** The ship a structure or a block belongs to, or null. */
    public static Seen of(SubLevel s) { return s == null ? null : FLEET.get(s.getUniqueId()); }
    public static Seen at(BlockPos p) { var l = Minecraft.getInstance().level; return l == null ? null : of(Ships.containing(l, p)); }
    /** The ship this player stands on. */
    public static Seen mine() { var p = Minecraft.getInstance().player; return p == null ? null : of(Ships.under(p)); }
    public static BlockPos station; public static boolean fire;
    private static WaveState target = new WaveState();

    public static void receive(Net.Sea p) {
        Ocean o = Ocean.client();
        boolean first = !o.active;
        o.active = p.active(); target = p.s();
        if (first) { o.state = target.copy(); }
    }
    public static void receive(Net.InSight p) {
        Set<UUID> now = new HashSet<>();
        for (Net.Ship s : p.ships()) {
            now.add(s.id()); Seen o = FLEET.get(s.id());
            if (o == null) { o = new Seen(); o.rudder = o.rudderOld = s.rudder(); o.anchor = o.anchorOld = s.anchor(); o.speed = s.speed(); FLEET.put(s.id(), o); }
            o.is = s; Ships.leaks(s.id(), s.holes(), s.flood());
        }
        FLEET.keySet().retainAll(now);
    }
    /** Every crew member at a station, this player included. */
    public static final Map<UUID, BlockPos> CREW = new HashMap<>();
    public static void receive(Net.StationState p) {
        if (p.on()) CREW.put(p.who(), p.pos()); else CREW.remove(p.who(), p.pos());
        var me = Minecraft.getInstance().player;
        if (me != null && me.getUUID().equals(p.who())) { station = p.on() ? p.pos() : null; fire = false; }
    }

    public static void reset() { FLEET.clear(); station = null; fire = false; CREW.clear(); target = new WaveState(); Ocean.client().reset(); Ships.clear(true); }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        FLEET.values().forEach(Seen::step);
        Ocean o = Ocean.client();
        if (o.active) {
            WaveState s = target.copy(), c = o.state;
            s.waveHeight = c.waveHeight + (target.waveHeight - c.waveHeight) * 0.25; s.storm = c.storm + (target.storm - c.storm) * 0.25;
            s.currentX = c.currentX + (target.currentX - c.currentX) * 0.25; s.currentZ = c.currentZ + (target.currentZ - c.currentZ) * 0.25;
            o.state = s;
            // the current carries swimmers; each client moves its own player, like every other movement
            var p = mc.player;
            if (p.isInWater() && !p.getAbilities().flying && !p.isPassenger() && Ships.under(p) == null && o.isSeaColumn(mc.level, p.getX(), p.getZ()))
                p.setDeltaMovement(p.getDeltaMovement().add(s.currentX / 20 * 0.12, 0, s.currentZ / 20 * 0.12));
        }
        CrewPoses.tick(mc);
        if (station != null) {
            PacketDistributor.sendToServer(new Net.Input(mc.options.keyLeft.isDown(), mc.options.keyRight.isDown(), fire, mc.options.keyShift.isDown(), mc.player.getYRot(), mc.player.getXRot()));
            fire = false;
        }
    }
}
