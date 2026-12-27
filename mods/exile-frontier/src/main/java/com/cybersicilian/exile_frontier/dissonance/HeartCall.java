package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The Splinter Matriarch's call (docs/bosses/03-splinter-matriarch.md § Summon and arena, #3004): a world count of the
 * Discord Hearts broken since she last fell, saved with the overworld. The {@link #CALLS_AT third} calls her to the
 * hollow it sat in: a rising chord there at once, and {@link #ARRIVES_IN} ticks later she comes down her silk line onto
 * the spot the heart left (her reveal strings her web round it). Her death sets the count back to nothing
 * ({@link #fell}). Hearts broken while a call waits, or while she is out, call no one else.
 *
 * <p>The heart hollow itself is the Dissonance's worldgen (#3003); until it lands a heart stands wherever one is set
 * with {@code /setblock}, and her egg and {@code /summon} still work for testing.
 */
public final class HeartCall extends SavedData {
    private static final String NAME = "exile_frontier_discord_hearts";
    /** The heart that calls her: the third broken since she last fell. */
    public static final int CALLS_AT = 3;
    /** Ticks from the third heart to her arrival. */
    static final int ARRIVES_IN = 100;
    /** Its sounds (tools/sounds/discord_heart_sounds.py): a sour bell, a chord breaking, the call's rising chord. */
    static final SoundEvent CHIME = BossSound.event("block.discord_heart.chime"),
            BREAK = BossSound.event("block.discord_heart.break"), CALL = BossSound.event("block.discord_heart.call");

    /** A call on its way: her hollow and when she comes. */
    record Call(ResourceKey<Level> dimension, BlockPos at, long due) {
    }

    private int broken;
    private @Nullable Call pending;

    public static HeartCall get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(HeartCall::new, HeartCall::load, null), NAME);
    }

    /** Hearts broken since she last fell. */
    public int broken() {
        return broken;
    }

    /** A grown heart was broken at {@code pos}: counted; the third calls her to it. */
    static void heartBroken(ServerLevel level, BlockPos pos) {
        HeartCall data = get(level.getServer());
        level.playSound(null, pos, BREAK, SoundSource.BLOCKS, 2.0F, 1.0F);
        data.broken++;
        data.setDirty();
        if (data.broken != CALLS_AT || data.pending != null) return;
        data.pending = new Call(level.dimension(), pos.immutable(), level.getGameTime() + ARRIVES_IN);
        level.playSound(null, pos, CALL, SoundSource.HOSTILE, 4.0F, 1.0F);
    }

    /** She fell: the count starts again (her death, {@code SplinterMatriarchEntity.die}). */
    public static void fell(MinecraftServer server) {
        HeartCall data = get(server);
        data.broken = 0;
        data.pending = null;
        data.setDirty();
    }

    /**
     * She left her hollow alone and unfought ({@code SplinterMatriarchEntity.leave}, #2049): the count drops to one short
     * of her call, so the next heart broken calls her again.
     */
    public static void left(MinecraftServer server) {
        HeartCall data = get(server);
        data.broken = CALLS_AT - 1;
        data.pending = null;
        data.setDirty();
    }

    /** Server, twice a second: a call whose time has come brings her down, once its hollow's chunk is loaded. */
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 10 != 0) return;
        HeartCall data = get(server);
        Call call = data.pending;
        if (call == null) return;
        ServerLevel level = server.getLevel(call.dimension());
        if (level == null) {
            left(server);
            return;
        }
        if (level.getGameTime() < call.due() || !level.isLoaded(call.at())) return;
        data.pending = null;
        data.setDirty();
        SplinterMatriarchEntity matriarch = FrontierRegistries.SPLINTER_MATRIARCH.get().create(level);
        if (matriarch == null) {
            left(server);
            return;
        }
        Vec3 floor = Vec3.atBottomCenterOf(call.at());
        matriarch.moveTo(floor.x, floor.y, floor.z, level.random.nextFloat() * 360.0F, 0.0F);
        // A cancelled join must leave the next natural heart able to call her.
        if (!level.addFreshEntity(matriarch)) left(server);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Broken", broken);
        if (pending != null) {
            CompoundTag call = new CompoundTag();
            call.putString("Dimension", pending.dimension().location().toString());
            call.putLong("At", pending.at().asLong());
            call.putLong("Due", pending.due());
            tag.put("Call", call);
        }
        return tag;
    }

    private static HeartCall load(CompoundTag tag, HolderLookup.Provider registries) {
        HeartCall data = new HeartCall();
        data.broken = tag.getInt("Broken");
        if (tag.contains("Call")) {
            CompoundTag call = tag.getCompound("Call");
            ResourceLocation dim = ResourceLocation.tryParse(call.getString("Dimension"));
            if (dim != null) {
                data.pending = new Call(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(call.getLong("At")),
                        call.getLong("Due"));
            }
        }
        return data;
    }
}
