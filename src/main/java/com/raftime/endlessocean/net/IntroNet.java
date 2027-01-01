package com.raftime.endlessocean.net;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.session.Intro;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The few words server and client exchange about the opening film. The film itself lies in the jar on both sides and is never sent. */
public final class IntroNet {
    private IntroNet() {}
    /** The server asks for the film, or takes that back because the time is up. */
    public record Show(boolean on) implements CustomPacketPayload {
        public static final Type<Show> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "intro_show")); public static final StreamCodec<ByteBuf, Show> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Show::on, Show::new);
        @Override public Type<Show> type() { return TYPE; }
    }
    /** What the player's game reports: the film runs, it has ended or was skipped, the world is in sight again. */
    public record Said(int what) implements CustomPacketPayload {
        public static final int RUNS = 1, ENDED = 2, DONE = 3;
        public static final Type<Said> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "intro_said")); public static final StreamCodec<ByteBuf, Said> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Said::what, Said::new);
        @Override public Type<Said> type() { return TYPE; }
    }
    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1"); r.playToClient(Show.TYPE, Show.CODEC, (p, c) -> com.raftime.endlessocean.client.intro.Opening.receive(p));
        r.playToServer(Said.TYPE, Said.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer s) Intro.said(s, p.what()); });
    }
}
