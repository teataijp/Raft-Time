package com.raftime.endlessocean.ocean;

/** The small set of numbers that fully describes the sea at one moment. The server owns it and clients receive copies. */
public final class WaveState {
    /** Crest-to-trough height of the regular sea, in blocks. */
    public double waveHeight = 0.3;
    /** 0 = calm, 1 = full storm. Drives wavelength mix, sky, rain and foam. */
    public double storm;
    /** Regional current, blocks per second. */
    public double currentX, currentZ;
    public boolean rogueActive;
    public double rogueX, rogueZ, rogueDirX, rogueDirZ, rogueHeight, rogueStart;

    public WaveState copy() {
        WaveState c = new WaveState();
        c.waveHeight = waveHeight; c.storm = storm; c.currentX = currentX; c.currentZ = currentZ;
        c.rogueActive = rogueActive; c.rogueX = rogueX; c.rogueZ = rogueZ; c.rogueDirX = rogueDirX; c.rogueDirZ = rogueDirZ;
        c.rogueHeight = rogueHeight; c.rogueStart = rogueStart;
        return c;
    }
}
