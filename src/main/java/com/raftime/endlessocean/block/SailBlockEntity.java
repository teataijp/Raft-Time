package com.raftime.endlessocean.block;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.ship.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class SailBlockEntity extends SyncedBlockEntity {
    private boolean open;
    /** Client animation, 0 furled to 1 full. */
    public float shown = -1, shownOld;
    public SailBlockEntity(BlockPos p, BlockState s) { super(Reg.SAIL_BE.get(), p, s); }
    public boolean isOpen() { return open; }

    public void setOpen(boolean v) {
        if (open == v) return;
        open = v; sync();
        if (level != null) { Vec3 w = Ships.worldCenter(level, worldPosition.above(2)); level.playSound(null, w.x, w.y, w.z, Reg.SOUND_SAIL.get(), SoundSource.BLOCKS, 1.2f, v ? 1f : 0.85f); }
    }

    public void clientTick() {
        float t = open ? 1 : 0;
        if (shown < 0) shown = t;
        shownOld = shown;
        shown += Math.max(-0.05f, Math.min(0.05f, t - shown));
    }
    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider p) { super.saveAdditional(t, p); t.putBoolean("Open", open); }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider p) { super.loadAdditional(t, p); open = t.getBoolean("Open"); }
}
