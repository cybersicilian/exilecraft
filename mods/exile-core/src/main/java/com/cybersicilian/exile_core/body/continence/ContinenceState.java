package com.cybersicilian.exile_core.body.continence;

import com.cybersicilian.exile.rules.body.Continence;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * A player's continence meter and the stage last told to them (so each warning shows once per rise). Not kept
 * through death: a respawn starts empty.
 */
public final class ContinenceState implements INBTSerializable<CompoundTag> {
    Continence meter = new Continence();
    Continence.Stage told = Continence.Stage.FINE;
    /** The fill last sent to the client's HUD. */
    float synced = -1;

    public Continence meter() { return meter; }

    public void set(double fill) { meter = new Continence(fill); }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("fill", meter.fill());
        tag.putString("told", told.name());
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        meter = new Continence(tag.getDouble("fill"));
        try {
            told = Continence.Stage.valueOf(tag.getString("told"));
        } catch (IllegalArgumentException e) {
            told = Continence.Stage.FINE;
        }
    }
}
