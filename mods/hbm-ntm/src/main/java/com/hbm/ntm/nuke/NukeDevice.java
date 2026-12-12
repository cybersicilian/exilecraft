package com.hbm.ntm.nuke;

import com.hbm.ntm.api.StrikeGuard;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A device's state (#3400): its core loaded or not, the countdown once armed, who armed it, and the glowing outline
 * (a block display with the glowing flag, so it shows through walls to everyone in range). While counting down the
 * siren sounds every two seconds, heard within three crater radii; at zero the block goes, the crater engine takes the
 * spot, the mushroom cloud rises ({@link MushroomCloud}) and everyone in the dimension within the flash's reach sees it.
 */
public final class NukeDevice extends BlockEntity {
    /** Ticks from turning the key to the blast: 30 s. */
    public static final int COUNTDOWN = 600;
    /** Ticks between siren wails. */
    static final int SIREN_EVERY = 40;
    /** How far the flash is seen, in blocks. */
    public static final int FLASH_REACH = 1024;

    private boolean loaded;
    /** Ticks left; -1 while not armed. */
    int countdown = -1;
    private @Nullable UUID owner;
    private @Nullable UUID glow;
    /** A crater radius in place of the device's own (tests only; 0 takes the device's). */
    int radius;

    public NukeDevice(BlockPos pos, BlockState state) {
        super(NukeRegistry.DEVICE_BE.get(), pos, state);
    }

    NukeKind kind() { return getBlockState().getBlock() instanceof NukeBlock b ? b.kind : NukeKind.GUN_TYPE; }

    public boolean loaded() { return loaded; }

    public boolean armed() { return countdown >= 0; }

    int reach() { return 3 * (radius > 0 ? radius : kind().radius); }

    void load(ServerLevel level) {
        loaded = true;
        sync(level);
        level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1f, 0.6f);
    }

    void unload(ServerLevel level) {
        loaded = false;
        sync(level);
    }

    /** Turns the key: false where the guard forbids a crater here. */
    public boolean arm(ServerLevel level, @Nullable UUID by) {
        if (!loaded || armed() || StrikeGuard.get().forbids(level, worldPosition)) return false;
        owner = by;
        countdown = COUNTDOWN;
        sync(level);
        glow(level);
        level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1f, 0.5f);
        return true;
    }

    void disarm(ServerLevel level) {
        countdown = -1;
        sync(level);
        unglow(level);
        level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1f, 0.8f);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, NukeDevice d) {
        if (!d.armed() || !(level instanceof ServerLevel sl)) return;
        if (d.countdown % SIREN_EVERY == 0) {
            // a sound's reach is 16 blocks per unit of volume
            sl.playSound(null, pos, SoundEvents.RAID_HORN.value(), SoundSource.BLOCKS, d.reach() / 16f, 1.2f);
        } else if (d.countdown % 20 == 0) {
            sl.playSound(null, pos, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, 2f, 1.8f);
        }
        if (d.countdown-- > 0) return;
        d.detonate(sl);
    }

    /** Zero: the block goes, the crater starts, the cloud rises. A refused strike (the guard changed) fizzles. */
    void detonate(ServerLevel level) {
        BlockPos pos = worldPosition;
        NukeKind kind = kind();
        int r = radius > 0 ? radius : kind.radius;
        countdown = -1;
        unglow(level);
        level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        if (!strike(level, pos, kind, owner, r)) {
            Block.popResource(level, pos, new net.minecraft.world.item.ItemStack(NukeRegistry.core(kind)));
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1f, 0.5f);
        }
    }

    /**
     * A fission strike at {@code pos}: the crater starts, the cloud rises, the flash is seen. False (nothing happens)
     * where the guard forbids it. A device's countdown and a missile's nuclear warhead (#2528) both end here.
     */
    public static boolean strike(ServerLevel level, BlockPos pos, NukeKind kind, @Nullable UUID owner, int r) {
        if (!Craters.detonate(level, pos, kind, owner, r)) return false;
        MushroomCloud cloud = new MushroomCloud(NukeRegistry.MUSHROOM_CLOUD.get(), level);
        cloud.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        cloud.setRadius(r);
        level.addFreshEntity(cloud);
        double reach2 = (double) FLASH_REACH * FLASH_REACH;
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(pos.getX(), pos.getY(), pos.getZ()) > reach2) continue;
            level.sendParticles(p, ParticleTypes.FLASH, true, pos.getX() + 0.5, pos.getY() + r, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
            p.playNotifySound(SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 4f, 0.4f);
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new StrikeGlow(pos.getX(), pos.getZ(), r));   // the sky tint (#3412)
        }
        return true;
    }

    /** The outline that shows through walls: a glowing, full-bright block display of the device. */
    private void glow(ServerLevel level) {
        Display.BlockDisplay d = EntityType.BLOCK_DISPLAY.create(level);
        if (d == null) return;
        CompoundTag tag = new CompoundTag();
        tag.put("block_state", NbtUtils.writeBlockState(getBlockState()));
        tag.putBoolean("Glowing", true);
        tag.putInt("glow_color_override", 0xFF3020);
        CompoundTag bright = new CompoundTag();
        bright.putInt("block", 15);
        bright.putInt("sky", 15);
        tag.put("brightness", bright);
        d.load(tag);
        d.setPos(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
        level.addFreshEntity(d);
        glow = d.getUUID();
        setChanged();
    }

    void unglow(ServerLevel level) {
        if (glow == null) return;
        Entity e = level.getEntity(glow);
        if (e != null) e.discard();
        glow = null;
        setChanged();
    }

    private void sync(ServerLevel level) {
        setChanged();
        level.setBlock(worldPosition, NukeBlock.lit(getBlockState(), armed(), loaded), Block.UPDATE_ALL);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("loaded", loaded);
        tag.putInt("countdown", countdown);
        if (owner != null) tag.putUUID("owner", owner);
        if (glow != null) tag.putUUID("glow", glow);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        loaded = tag.getBoolean("loaded");
        countdown = tag.contains("countdown") ? tag.getInt("countdown") : -1;
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        glow = tag.hasUUID("glow") ? tag.getUUID("glow") : null;
    }
}
