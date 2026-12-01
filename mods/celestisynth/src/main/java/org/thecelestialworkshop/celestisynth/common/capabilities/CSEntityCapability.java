package org.thecelestialworkshop.celestisynth.common.capabilities;

import org.thecelestialworkshop.celestisynth.common.network.s2c.EntityStatePacket;
import org.thecelestialworkshop.celestisynth.manager.CSNetworkManager;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.util.INBTSerializable;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** An entity's Celestisynth state: a NeoForge data attachment, synced to trackers (upstream used CapabilitySyncer). */
public class CSEntityCapability implements CSCapabilityHelper, INBTSerializable<CompoundTag> {
    public static final String ID = "celestisynthEntityCapabilities";

    public static final String FROSTBOUND_ID = "cs.frostBound";
    public static final String TRUE_INVISIBILITY_ID = "cs.trueInvisibility";
    public static final String PHANTOM_TAG_SOURCE_ID = "cs.phantomTagSource";
    public static final String PHANTOM_TAG_TIME_ID = "cs.phantomTagTime";
    public static final String QUASAR_IMBUE_SOURCE_ID = "cs.quasarImbueSource";
    public static final String QUASAR_IMBUE_TIME_ID = "cs.quasarImbueTime";

    private int frostBound;
    private int trueInvisibility;
    private int bloodthirst;
    private @Nullable LivingEntity phantomTagSource;
    private int phantomTagTime;
    private @Nullable LivingEntity quasarImbueSource;
    private int quasarImbueTime;

    private final LivingEntity livingEntity;

    public CSEntityCapability(LivingEntity entity) {
        this.livingEntity = entity;
    }

    /** Sends the state to the entity and everyone tracking it; a no-op on the client. */
    public void updateTracking() {
        if (!livingEntity.level().isClientSide()) {
            CSNetworkManager.sendToPlayersNearbyAndSelf(new EntityStatePacket(livingEntity.getId(), write()), livingEntity);
        }
    }

    public void readSync(CompoundTag tag) {
        read(tag);
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        return write();
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag nbt) {
        read(nbt);
    }

    // FROSTBOUND

    public int getFrostbound() {
        return frostBound;
    }

    public void setFrostbound(int value) {
        if (this.frostBound < value) {
            this.frostBound = value;
            this.updateTracking();
        }
    }

    public void decreaseFrostbound(int value) {
        this.frostBound = Math.max(frostBound - value, 0);
        this.updateTracking();
    }

    public void decreaseFrostbound() {
       decreaseFrostbound(1);
    }

    // TRUE INVISIBILITY

    public int getTrueInvisibility() {
        return trueInvisibility;
    }

    public void setTrueInvisibility(int value) {
        if (this.trueInvisibility < value) {
            this.trueInvisibility = value;
            this.updateTracking();
        }
    }

    public void decreaseTrueInvisibility(int value) {
        this.trueInvisibility = Math.max(trueInvisibility - value, 0);
        this.updateTracking();
    }

    public void decreaseTrueInvisibility() {
        decreaseTrueInvisibility(1);
    }

    // PHANTOM TAG

    public void setPhantomTag(@Nonnull LivingEntity source, int time) {
        this.phantomTagSource = source;
        this.updateTracking();
        this.phantomTagTime = time;
    }

    public @Nullable LivingEntity getPhantomTagSource() {
        return phantomTagSource;
    }

    public int getPhantomTagTime() {
        return phantomTagTime;
    }

    public void clearPhantomTag() {
        if (phantomTagSource != null) {
            this.phantomTagSource = null;
            this.updateTracking();
        }
    }

    public void decreasePhantomTagTime() {
        this.phantomTagTime = Math.max(this.phantomTagTime - 1, 0);
    }

    // QUASAR IMBUE

    public void setQuasarImbue(@Nonnull LivingEntity source, int time) {
        this.quasarImbueSource = source;
        this.updateTracking();
        this.quasarImbueTime = time;
    }


    public @Nullable LivingEntity getQuasarImbueSource() {
        return quasarImbueSource;
    }

    public int getQuasarImbueTime() {
        return quasarImbueTime;
    }

    public void clearQuasarImbue() {
        if (quasarImbueSource != null) {
            this.quasarImbueSource = null;
            this.updateTracking();
        }
    }

    public void decreaseQuasarImbueTime() {
        if (quasarImbueTime > 0) {
            this.quasarImbueTime = this.quasarImbueTime - 1;
        }
    }

    private CompoundTag write() {
        CompoundTag nbt = new CompoundTag();

        nbt.putInt(FROSTBOUND_ID, this.frostBound);
        nbt.putInt(TRUE_INVISIBILITY_ID, this.trueInvisibility);

        nbt.putInt(PHANTOM_TAG_SOURCE_ID, this.phantomTagSource != null ? this.phantomTagSource.getId() : 0);
        nbt.putInt(PHANTOM_TAG_TIME_ID, this.phantomTagTime);

        nbt.putInt(QUASAR_IMBUE_SOURCE_ID, this.quasarImbueSource != null ? this.quasarImbueSource.getId() : 0);
        nbt.putInt(QUASAR_IMBUE_TIME_ID, this.quasarImbueTime);

        return nbt;
    }

    private void read(CompoundTag nbt) {
        if (nbt.contains(FROSTBOUND_ID, Tag.TAG_INT)) {
            this.frostBound = nbt.getInt(FROSTBOUND_ID);
        }

        if (nbt.contains(TRUE_INVISIBILITY_ID, Tag.TAG_INT)) {
            this.trueInvisibility = nbt.getInt(TRUE_INVISIBILITY_ID);
        }

        if (checkBoth(nbt, Tag.TAG_INT, PHANTOM_TAG_SOURCE_ID, PHANTOM_TAG_TIME_ID)) {
            this.phantomTagSource = getLivingFromWorld(livingEntity.level(), nbt.getInt(PHANTOM_TAG_SOURCE_ID));
            this.phantomTagTime = nbt.getInt(PHANTOM_TAG_TIME_ID);
        }

        if (checkBoth(nbt, Tag.TAG_INT, QUASAR_IMBUE_SOURCE_ID, QUASAR_IMBUE_TIME_ID)) {
            this.quasarImbueSource = getLivingFromWorld(livingEntity.level(), nbt.getInt(QUASAR_IMBUE_SOURCE_ID));
            this.quasarImbueTime = nbt.getInt(QUASAR_IMBUE_TIME_ID);
        }
    }
}
