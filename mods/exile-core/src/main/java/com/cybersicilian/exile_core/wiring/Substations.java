package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.skills.BuilderPlans;
import com.cybersicilian.exile_core.skills.EngineeringWavePerks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import javax.annotation.Nullable;

/** A copper transformer beneath one terminal joins matching strands. Only the ordinary grid moves power. */
public final class Substations {
    private static final String PEER = "exile_substation_peer";
    private static final String BASE = "exile_substation_base";
    private record Start(ResourceKey<Level> dimension, BlockPos pos, long until) {}
    private static final Map<ServerPlayer, Start> pending = new WeakHashMap<>();

    private Substations() {}

    public static boolean use(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        if (!(level.getBlockEntity(pos) instanceof WireBundleBlockEntity wire) || wire.isSignal()
                || !level.mayInteract(player, pos)) return false;
        var tag = wire.getPersistentData();
        Start first = pending.remove(player);
        if (tag.contains(PEER)) {
            BlockPos peer = BlockPos.of(tag.getLong(PEER));
            if (level.isLoaded(peer) && level.getBlockEntity(peer) instanceof WireBundleBlockEntity other
                    && pointsTo(other, pos)) {
                if (!BuilderPlans.mayEdit(player, peer)) {
                    Cue.no(player, pos);
                    return true;
                }
                clear(other);
            }
            clear(wire);
            Cue.done(level, pos);
            return true;
        }
        if (first == null || first.dimension() != level.dimension() || first.until() < level.getGameTime()) {
            if (!level.getBlockState(pos.below()).is(Blocks.COPPER_BLOCK)) {
                Cue.want(player, pos.below(), Blocks.COPPER_BLOCK);
                return true;
            }
            int window = ExileSkills.has(player, EngineeringWavePerks.SUBSTATIONS) ? 12000 : 6000;
            pending.put(player, new Start(level.dimension(), pos.immutable(), level.getGameTime() + window));
            Cue.mark(player, pos);
            return true;
        }
        BlockPos start = first.pos();
        if (start.equals(pos) || !level.isLoaded(start) || !BuilderPlans.mayEdit(player, start)
                || !(level.getBlockEntity(start) instanceof WireBundleBlockEntity source) || source.isSignal()
                || source.getPersistentData().contains(PEER) || !level.getBlockState(start.below()).is(Blocks.COPPER_BLOCK)) return true;
        bind(source, pos, true);
        bind(wire, start, false);
        if (!player.getAbilities().instabuild) player.getMainHandItem().shrink(1);
        Cue.done(level, pos);
        return true;
    }

    static void bind(WireBundleBlockEntity wire, BlockPos peer, boolean base) {
        var tag = wire.getPersistentData();
        tag.putLong(PEER, peer.asLong());
        tag.putBoolean(BASE, base);
        wire.setChanged();
        WireGrid.bump(wire.getLevel(), wire.getBlockPos());
    }

    private static void clear(WireBundleBlockEntity wire) {
        var tag = wire.getPersistentData();
        tag.remove(PEER);
        tag.remove(BASE);
        wire.setChanged();
        WireGrid.bump(wire.getLevel(), wire.getBlockPos());
    }

    private static boolean pointsTo(WireBundleBlockEntity wire, BlockPos pos) {
        var tag = wire.getPersistentData();
        return tag.contains(PEER) && tag.getLong(PEER) == pos.asLong();
    }

    /** Called on a network walk, never on the hot transfer path. */
    @Nullable
    static BlockPos peer(Level level, WireBundleBlockEntity wire, WireColour colour) {
        if (wire.isSignal() || !wire.has(colour)) return null;
        var tag = wire.getPersistentData();
        if (!tag.contains(PEER)) return null;
        BlockPos peer = BlockPos.of(tag.getLong(PEER));
        if (!level.isLoaded(peer) || !(level.getBlockEntity(peer) instanceof WireBundleBlockEntity other)
                || other.isSignal() || !other.has(colour) || !pointsTo(other, wire.getBlockPos())) return null;
        BlockPos base = tag.getBoolean(BASE) ? wire.getBlockPos() : peer;
        return level.getBlockState(base.below()).is(Blocks.COPPER_BLOCK) ? peer : null;
    }

    static void invalidate(WireBundleBlockEntity wire) {
        var tag = wire.getPersistentData();
        if (tag.contains(PEER)) {
            Level level = wire.getLevel();
            WireGrid.bump(level, wire.getBlockPos());
            WireGrid.bump(level, BlockPos.of(tag.getLong(PEER)));
        }
    }
}
