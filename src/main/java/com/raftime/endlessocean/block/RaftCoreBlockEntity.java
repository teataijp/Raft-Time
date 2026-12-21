package com.raftime.endlessocean.block;

import com.raftime.endlessocean.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

public class RaftCoreBlockEntity extends SyncedBlockEntity {
    public String name = "";
    public RaftCoreBlockEntity(BlockPos p, BlockState s) { super(Reg.CORE_BE.get(), p, s); }
    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider p) { super.saveAdditional(t, p); t.putString("ShipName", name); }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider p) { super.loadAdditional(t, p); name = t.getString("ShipName"); }
}
