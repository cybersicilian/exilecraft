package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A cryopod's machinery. It runs the wake cycle (shut, hiss, frost venting, unseal, the door swings open) and
 * keeps the last sleeper's name and Iteration (how many times they've woken here) for the panel over the door.
 */
@KeepsState.Exempt("An unbreakable Wake Hall fixture with no item.")
public class CryopodBlockEntity extends BlockEntity {
    /** Block event id: the door starts to open. */
    static final int EVENT_OPEN = 1;
    /** Ticks of the cycle: hiss at the start, venting at {@link #VENT}, unseal and door at {@link #UNSEAL}. */
    static final int VENT = 22;
    static final int UNSEAL = 46;
    static final int DONE = 70;

    @Nullable
    private UUID sleeper;
    private String sleeperName = "";
    private int iteration;
    private int cycle = -1;
    /** Client only: the game time the door began to open, for the animation. */
    long openedAt = Long.MIN_VALUE;

    /** Client only: the game time the door began to open, or Long.MIN_VALUE if it has not. */
    public long openedAt() {
        return openedAt;
    }

    public CryopodBlockEntity(BlockPos pos, BlockState state) {
        super(FrontierRegistries.CRYOPOD_ENTITY.get(), pos, state);
    }

    public int iteration() {
        return iteration;
    }

    public String sleeperName() {
        return sleeperName;
    }

    boolean busy() {
        return cycle >= 0;
    }

    Direction facing() {
        return getBlockState().getValue(CryopodBlock.FACING);
    }

    /** Puts a player in the pod, shuts it, and starts the wake cycle. */
    void wake(ServerPlayer player, int iteration) {
        ServerLevel level = (ServerLevel) this.level;
        this.sleeper = player.getUUID();
        this.sleeperName = player.getGameProfile().getName();
        this.iteration = iteration;
        this.cycle = 0;
        CryopodBlock.setOpen(level, worldPosition, false);
        Direction out = facing();
        player.teleportTo(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.07, worldPosition.getZ() + 0.5,
                out.toYRot(), 8.0F);
        player.setDeltaMovement(0, 0, 0);
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, UNSEAL, 0, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DONE + 40, 2, false, false));
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 30));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable(
                "exile_frontier.cryo.subtitle." + Math.floorMod(iteration - 1, 4))));
        player.connection.send(new ClientboundSetTitleTextPacket(
                Component.translatable("exile_frontier.cryo.iteration", iteration)));
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CryopodBlockEntity pod) {
        if (pod.cycle < 0) {
            return;
        }
        ServerLevel server = (ServerLevel) level;
        int t = pod.cycle++;
        Direction out = state.getValue(CryopodBlock.FACING);
        double fx = pos.getX() + 0.5 + out.getStepX() * 0.55;
        double fz = pos.getZ() + 0.5 + out.getStepZ() * 0.55;
        if (t == 0) {
            level.playSound(null, pos, FrontierRegistries.CRYOPOD_HISS.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        if (t == 3 && pod.sleeper != null) {
            // A fresh login can land with the client's own view angle; face the sleeper out of the door again.
            ServerPlayer sleeper = server.getServer().getPlayerList().getPlayer(pod.sleeper);
            if (sleeper != null && sleeper.blockPosition().equals(pos)) {
                sleeper.teleportTo(server, pos.getX() + 0.5, pos.getY() + 0.07, pos.getZ() + 0.5, out.toYRot(), 8.0F);
            }
        }
        if (t < UNSEAL && t % 4 == 0) {
            // Frost creeping on the glass.
            server.sendParticles(ParticleTypes.SNOWFLAKE, fx, pos.getY() + 1.0, fz, 3, 0.25, 0.6, 0.25, 0.0);
        }
        if (t == VENT) {
            level.playSound(null, pos, FrontierRegistries.CRYOPOD_VENT.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        if (t >= VENT && t < UNSEAL && t % 2 == 0) {
            // Frost venting from the seams down both sides of the door.
            Direction side = out.getClockWise();
            for (int s : new int[]{-1, 1}) {
                server.sendParticles(ParticleTypes.CLOUD, fx + side.getStepX() * 0.45 * s, pos.getY() + 0.2,
                        fz + side.getStepZ() * 0.45 * s, 2, 0.05, 0.05, 0.05, 0.02);
            }
        }
        if (t == UNSEAL) {
            level.playSound(null, pos, FrontierRegistries.CRYOPOD_UNSEAL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            CryopodBlock.setOpen(level, pos, true);
            level.blockEvent(pos, state.getBlock(), EVENT_OPEN, 0);
            server.sendParticles(ParticleTypes.CLOUD, fx + out.getStepX() * 0.5, pos.getY() + 0.8,
                    fz + out.getStepZ() * 0.5, 24, 0.3, 0.6, 0.3, 0.04);
        }
        if (t >= DONE) {
            boolean first = pod.iteration == 1;
            ServerPlayer player = pod.sleeper == null ? null : server.getServer().getPlayerList().getPlayer(pod.sleeper);
            if (player != null) {
                player.displayClientMessage(Component.translatable(
                        first ? "exile_frontier.cryo.open.first" : "exile_frontier.cryo.open"), true);
                // The walk through the hall (barrels, the way out, the stair) is first-steps hint data:
                // data/exile_frontier/exile/hints/wake.json, matched on the Iteration.
                ExileHints.fire(player, "exile_frontier:wake", String.valueOf(pod.iteration));
            }
            pod.cycle = -1;
            pod.setChanged();
        }
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == EVENT_OPEN) {
            if (level != null && level.isClientSide) {
                openedAt = level.getGameTime();
            }
            return true;
        }
        return super.triggerEvent(id, param);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (sleeper != null) {
            tag.putUUID("Sleeper", sleeper);
        }
        tag.putString("SleeperName", sleeperName);
        tag.putInt("Iteration", iteration);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sleeper = tag.hasUUID("Sleeper") ? tag.getUUID("Sleeper") : null;
        sleeperName = tag.getString("SleeperName");
        iteration = tag.getInt("Iteration");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("SleeperName", sleeperName);
        tag.putInt("Iteration", iteration);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
