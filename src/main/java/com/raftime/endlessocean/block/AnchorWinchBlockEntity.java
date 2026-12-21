package com.raftime.endlessocean.block;

import com.raftime.endlessocean.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class AnchorWinchBlockEntity extends SyncedBlockEntity {
    public AnchorWinchBlockEntity(BlockPos p, BlockState s) { super(Reg.WINCH_BE.get(), p, s); }
}
