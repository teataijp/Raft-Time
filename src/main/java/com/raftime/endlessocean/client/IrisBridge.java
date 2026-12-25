package com.raftime.endlessocean.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;

import java.lang.invoke.*;

/** What the sea needs to know from Iris, an optional mod: whether a shader pack runs, and how to tell it that a surface is water. */
final class IrisBridge {
    private IrisBridge() {}
    private static final MethodHandle PACK, SHADOW, BEGIN, END; private static final Object SETTINGS; private static final java.lang.reflect.Method IDS;
    private static final boolean HERE;
    static {
        MethodHandle pack = null, shadow = null, begin = null, end = null; Object settings = null; java.lang.reflect.Method ids = null; boolean here = ModList.get().isLoaded("iris");
        if (here) try {
            var l = MethodHandles.publicLookup(); Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi"); Object it = api.getMethod("getInstance").invoke(null);
            pack = l.unreflect(api.getMethod("isShaderPackInUse")).bindTo(it).asType(MethodType.methodType(boolean.class)); shadow = l.unreflect(api.getMethod("isRenderingShadowPass")).bindTo(it).asType(MethodType.methodType(boolean.class));
            Class<?> b = Class.forName("net.irisshaders.iris.vertices.BlockSensitiveBufferBuilder"), w = Class.forName("net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings");
            begin = l.unreflect(b.getMethod("beginBlock", int.class, byte.class, byte.class, int.class, int.class, int.class)).asType(MethodType.methodType(void.class, Object.class, int.class, byte.class, byte.class, int.class, int.class, int.class));
            end = l.unreflect(b.getMethod("endBlock")).asType(MethodType.methodType(void.class, Object.class)); settings = w.getField("INSTANCE").get(null); ids = w.getMethod("getBlockStateIds");
        } catch (Throwable t) { com.mojang.logging.LogUtils.getLogger().warn("This version of Iris is not known; with a shader pack the sea will lie still", t); begin = null; }
        HERE = here; PACK = pack; SHADOW = shadow; BEGIN = begin; END = end; SETTINGS = settings; IDS = ids;
    }
    static boolean pack() { try { return PACK != null && (boolean) PACK.invokeExact(); } catch (Throwable t) { return false; } }
    static boolean shadow() { try { return SHADOW != null && (boolean) SHADOW.invokeExact(); } catch (Throwable t) { return false; } }
    /** False when a pack may run whose water program could not be told what it draws. */
    static boolean usable() { return !HERE || PACK != null && (!pack() || BEGIN != null); }
    static int id(BlockState s) { try { return IDS != null && IDS.invoke(SETTINGS) instanceof Object2IntMap<?> m ? m.getInt(s) : -1; } catch (Throwable t) { return -1; } }
    /** Everything added from now on belongs to the fluid at this place, in the coordinates of the vertices. */
    static void begin(BufferBuilder b, int id, int light, int x, int y, int z) { try { BEGIN.invokeExact((Object) b, id, (byte) 1, (byte) light, x, y, z); } catch (Throwable t) { throw new IllegalStateException(t); } }
    static void end(BufferBuilder b) { try { END.invokeExact((Object) b); } catch (Throwable t) { throw new IllegalStateException(t); } }
}
