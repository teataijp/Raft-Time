package com.raftime.endlessocean.block;

import com.raftime.endlessocean.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class RudderBlockEntity extends SyncedBlockEntity {
    public RudderBlockEntity(BlockPos p, BlockState s) { super(Reg.RUDDER_BE.get(), p, s); }
}
