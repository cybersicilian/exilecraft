package com.cybersicilian.exile_frontier.boss.omen;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A boss omen (docs/bosses/README.md § Boss omens): a set piece that shows a boss rising where it stands, as an
 * environmental cue: the boss's hill, court or hall, a ruin that warns what waits below. It names the boss it shows
 * ({@code boss}, an entity type id), and each client draws that boss through the boss's own renderer
 * ({@code client/BossOmenDisplay}): held on the summon clip's first frame until a player comes near, then on into the
 * summon and its idle. A redstone pulse plays the summon again ({@link #REPLAY}). Nothing of the boss exists on the
 * server: no AI, no hitbox, no music, no loot.
 *
 * <p>Its saved data is the contract for builders in other mods, which place it by id: {@code boss} (the entity type
 * id) and {@code stand} (an int array x, y, z: where the boss is drawn, in blocks from the omen's block, for a boss
 * that rises where no block can be, such as the Gale Orrery 14 blocks over its lightning rod). A builder in this mod
 * calls {@link #show}.
 */
@KeepsState.Exempt("A builder's set piece, unbreakable in survival: its boss comes on the creative tab's stack or in a "
        + "structure, and pick-block copies it.")
public class BossOmenBlockEntity extends BlockEntity {
    /** Block event: the summon plays again from its first frame. */
    public static final int REPLAY = 0;
    static final String BOSS = "boss";
    static final String STAND = "stand";

    /** The client's drawing of an omen. The server has none. */
    public interface Display {
        /** A client tick: it wakes as this client's player comes near and starts over once they are out of sight. */
        void tick();

        /** The summon from its first frame, now. */
        void replay();
    }

    private static final Display NONE = new Display() {
        @Override
        public void tick() {}

        @Override
        public void replay() {}
    };

    /** Set by the client init: makes an omen's display. Server code never calls it. */
    public static volatile Function<BossOmenBlockEntity, Display> displays = omen -> NONE;

    private @Nullable ResourceLocation boss;
    private Vec3i stand = Vec3i.ZERO;
    private @Nullable Display display;

    public BossOmenBlockEntity(BlockPos pos, BlockState state) {
        super(FrontierRegistries.BOSS_OMEN_ENTITY.get(), pos, state);
    }

    /** The boss this omen shows, or null when it names none (or one no longer registered). */
    public @Nullable EntityType<?> boss() {
        return boss == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(boss).orElse(null);
    }

    /** Where the boss is drawn, in blocks from this omen's block. */
    public Vec3i stand() {
        return stand;
    }

    /** A builder's call: this omen shows {@code type}, drawn {@code stand} blocks from its block. */
    public void show(EntityType<?> type, Vec3i stand) {
        boss = EntityType.getKey(type);
        this.stand = stand;
        display = null;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Client: this omen's drawing, made on first use and again whenever its boss changes. */
    public Display display() {
        if (display == null) display = displays.apply(this);
        return display;
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, BossOmenBlockEntity omen) {
        omen.display().tick();
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id != REPLAY) return super.triggerEvent(id, param);
        if (level != null && level.isClientSide) display().replay();
        return true;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        display = null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (boss != null) tag.putString(BOSS, boss.toString());
        if (!stand.equals(Vec3i.ZERO)) tag.putIntArray(STAND, new int[]{stand.getX(), stand.getY(), stand.getZ()});
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ResourceLocation named = tag.contains(BOSS) ? ResourceLocation.tryParse(tag.getString(BOSS)) : null;
        int[] at = tag.getIntArray(STAND);
        Vec3i read = at.length == 3 ? new Vec3i(at[0], at[1], at[2]) : Vec3i.ZERO;
        if ((named == null ? boss != null : !named.equals(boss)) || !read.equals(stand)) display = null;
        boss = named;
        stand = read;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
