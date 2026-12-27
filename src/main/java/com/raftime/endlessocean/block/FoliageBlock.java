package com.raftime.endlessocean.block;

import net.minecraft.core.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.*;

/** Leaves with a colour of their own: the game tints its own leaves by the place they grow in, so none of them can be golden or red. Otherwise leaves like any other. */
public class FoliageBlock extends LeavesBlock {
    public FoliageBlock(Properties p) { super(p); }
    public static Properties like(MapColor c) {
        return Properties.of().mapColor(c).strength(0.2f).randomTicks().sound(SoundType.GRASS).noOcclusion().ignitedByLava().pushReaction(PushReaction.DESTROY).isRedstoneConductor((s, l, p) -> false)
                .isValidSpawn((s, l, p, e) -> e == EntityType.OCELOT || e == EntityType.PARROT).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false);
    }
    @Override public int getFlammability(BlockState s, BlockGetter l, BlockPos p, Direction d) { return s.getValue(WATERLOGGED) ? 0 : 60; }
    @Override public int getFireSpreadSpeed(BlockState s, BlockGetter l, BlockPos p, Direction d) { return s.getValue(WATERLOGGED) ? 0 : 30; }
}
