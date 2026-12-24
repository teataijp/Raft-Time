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
    public SailBlock.Size size() { return getBlockState().getBlock() instanceof SailBlock b ? b.size : SailBlock.Size.SMALL; }

    public void setOpen(boolean v) {
        if (open == v) return;
        open = v; sync();
        if (level != null) { Vec3 w = Ships.worldCenter(level, worldPosition.above(size().height / 2)); level.playSound(null, w.x, w.y, w.z, Reg.SOUND_SAIL.get(), SoundSource.BLOCKS, 1.2f + size().ordinal() * 0.4f, (v ? 1f : 0.85f) - size().ordinal() * 0.08f); }
    }

    /** Big canvas takes longer to set. */
    private float pace() { return 0.05f / (1 + size().ordinal() * 0.6f); }
    public void clientTick() {
        float t = open ? 1 : 0;
        if (shown < 0) shown = t;
        shownOld = shown;
        shown += Math.max(-pace(), Math.min(pace(), t - shown));
    }
    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider p) { super.saveAdditional(t, p); t.putBoolean("Open", open); }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider p) { super.loadAdditional(t, p); open = t.getBoolean("Open"); }
}
