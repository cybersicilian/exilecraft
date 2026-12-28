package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.vitals.PodFitting;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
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
 * keeps the last sleeper's name and Iteration (how many times they've woken here) for the panel over the door, with
 * the Heart Containers fitted into their pattern (#1176).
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
    /** Heart Containers fitted into the shown sleeper's pattern ({@link PodFitting}). */
    private int hearts;
    /** What ended the sleeper's previous Iteration, shown on the pod's inner panel on wake (#3243). */
    private com.cybersicilian.exile_core.bestiary.LastIteration lastDeath =
            com.cybersicilian.exile_core.bestiary.LastIteration.EMPTY;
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

    public int hearts() {
        return hearts;
    }

    public com.cybersicilian.exile_core.bestiary.LastIteration lastDeath() {
        return lastDeath;
    }

    boolean busy() {
        return cycle >= 0;
    }

    boolean waking(ServerPlayer player) {
        return busy() && player.getUUID().equals(sleeper);
    }

    Direction facing() {
        return getBlockState().getValue(CryopodBlock.FACING);
    }

    /** Puts a player in the pod, shuts it, and starts the wake cycle. */
    void wake(ServerPlayer player, int iteration, boolean afterDeath) {
        ServerLevel level = (ServerLevel) this.level;
        this.sleeper = player.getUUID();
        this.sleeperName = com.cybersicilian.exile_core.character.Characters.name(player);
        this.iteration = iteration;
        this.hearts = PodFitting.fitted(player);
        this.lastDeath = afterDeath
                ? com.cybersicilian.exile_core.bestiary.Bestiary.lastDeath(player)
                : com.cybersicilian.exile_core.bestiary.LastIteration.EMPTY;
        this.cycle = 0;
        CryopodBlock.setOpen(level, worldPosition, false);
        Direction out = facing();
        player.teleportTo(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.07, worldPosition.getZ() + 0.5,
                out.toYRot(), 8.0F);
        player.setDeltaMovement(0, 0, 0);
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, UNSEAL, 0, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DONE + 40, 2, false, false));
        // No title card (#247): the dark, the hiss and the frost are the wake; the Iteration is on the panel.
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    /**
     * Runs the wake cycle with nobody inside (the Cold Room's pods, docs/bosses/22-archon.md): shut, hiss, frost,
     * unseal, the door swings open. The panel reads {@code name} and {@code iteration}.
     */
    void cycleEmpty(String name, int iteration) {
        this.sleeper = null;
        this.sleeperName = name;
        this.iteration = iteration;
        this.hearts = 0;
        this.lastDeath = com.cybersicilian.exile_core.bestiary.LastIteration.EMPTY;
        this.cycle = 0;
        if (level != null) {
            CryopodBlock.setOpen(level, worldPosition, false);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        setChanged();
    }

    /**
     * Lights the panel with a name and an Iteration and nobody inside (the Cold Room's wall pods in the Archon's
     * second phase, docs/bosses/22-archon.md): no cycle runs and the door stays as it is.
     */
    void label(String name, int iteration) {
        this.sleeper = null;
        this.sleeperName = name;
        this.iteration = iteration;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    /** A Heart Container was fitted here: the panel shows this sleeper, their Iteration and their hearts. */
    void fitted(ServerPlayer player) {
        this.sleeper = player.getUUID();
        this.sleeperName = com.cybersicilian.exile_core.character.Characters.name(player);
        int now = CryoData.get(player.server).iteration(com.cybersicilian.exile_core.character.Characters.id(player));
        if (now > 0) this.iteration = now;
        this.hearts = PodFitting.fitted(player);
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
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
                // The walk through the hall (barrels, the way out, the stair) is first-steps hint data:
                // data/exile_frontier/exile/hints/wake.json, matched on the Iteration, and written into the Ledger's Notes.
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
        tag.putInt("Hearts", hearts);
        if (!lastDeath.empty()) {
            tag.put("LastDeath", lastDeath.write());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sleeper = tag.hasUUID("Sleeper") ? tag.getUUID("Sleeper") : null;
        sleeperName = tag.getString("SleeperName");
        iteration = tag.getInt("Iteration");
        hearts = tag.getInt("Hearts");
        lastDeath = com.cybersicilian.exile_core.bestiary.LastIteration.read(tag.getCompound("LastDeath"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("SleeperName", sleeperName);
        tag.putInt("Iteration", iteration);
        tag.putInt("Hearts", hearts);
        if (!lastDeath.empty()) {
            tag.put("LastDeath", lastDeath.write());
        }
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
