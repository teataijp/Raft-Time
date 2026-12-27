package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.isles.*;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.structures.BuriedTreasurePieces;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game digs down until it meets plain stone, which the ground of our islands often has none of: then the chest lies far too deep or nowhere. In our ocean it lies four blocks under the ground. */
@Mixin(BuriedTreasurePieces.BuriedTreasurePiece.class)
public abstract class TreasureMixin extends StructurePiece {
    protected TreasureMixin(StructurePieceType t, int depth, BoundingBox b) { super(t, depth, b); }

    @Inject(method = "postProcess", at = @At("HEAD"), cancellable = true)
    private void eo$shallow(WorldGenLevel l, StructureManager m, ChunkGenerator g, RandomSource r, BoundingBox box, ChunkPos c, BlockPos at, CallbackInfo ci) {
        Atlas a = Isles.of(l.getLevel()); if (a == null || a.sea.allSurface()) return; int x0 = boundingBox.minX(), z0 = boundingBox.minZ();
        // where the middle is rock or masonry that has to stay, the chest goes a few steps beside it: the cross on a map is wider than that. If all of it is, the chest goes into the rock beside the houses, and at last under them: somebody was promised it
        for (int pass = 0; pass < 3; pass++) for (int far = 0; far <= 5; far++) for (int i = -far; i <= far; i++) for (int k = -far; k <= far; k += Math.abs(i) == far ? 1 : 2 * far) {
            int x = x0 + i, z = z0 + k, top = l.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z); if (!box.isInside(new BlockPos(x, box.minY(), z)) || pass == 1 && Isles.drawn(a, x, z)) continue;
            for (int deep = 4; deep <= 8; deep++) { BlockPos p = new BlockPos(x, top - deep, z); BlockState at0 = l.getBlockState(p); if (pass == 0 && a.kept(x, p.getY(), z) || a.way(x, p.getY(), z) || !at0.getFluidState().isEmpty() || at0.isAir() || at0.hasBlockEntity()) continue; boundingBox = new BoundingBox(p); if (pass > 0) Isles.digging(true);
                try { if (!createChest(l, box, r, p, BuiltInLootTables.BURIED_TREASURE, null) || !l.getBlockState(p).hasBlockEntity()) continue; } finally { Isles.digging(false); }
                for (Direction d : Direction.values()) { BlockPos q = p.relative(d); BlockState s = l.getBlockState(q); if (s.isAir() || !s.getFluidState().isEmpty()) l.setBlock(q, Blocks.SAND.defaultBlockState(), 3); } ci.cancel(); return; }
        }
    }
}
