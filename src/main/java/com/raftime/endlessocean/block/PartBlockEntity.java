package com.raftime.endlessocean.block;

import com.raftime.endlessocean.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Wheels only need a block entity so their moving part can be drawn. Their angle comes from the ship itself. */
public class PartBlockEntity extends SyncedBlockEntity {
    public PartBlockEntity(BlockPos p, BlockState s) { super(Reg.WHEEL_BE.get(), p, s); }
}
