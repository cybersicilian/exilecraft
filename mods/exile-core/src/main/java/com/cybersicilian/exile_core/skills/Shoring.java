package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Mining's Shoring (#2421, #2233): a log its holder sets upright under a ceiling becomes a prop, and the loose blocks
 * of that ceiling (sand, gravel, anything that falls) within {@link #SPAN} of it and up to {@link #HOLD} above its top
 * stay put when the rock under them is cut away; the prop creaks as it takes the weight. Props are kept per level in
 * saved data, so a mine stays shored across restarts; a prop that is no longer a log is forgotten when next asked.
 * {@code mixin.ShoringFallMixin} asks {@link #holds} before a falling block drops. Shoring by hand only: a prop set by
 * a machine doesn't count. Once a prop is gone, what it held falls at its next disturbance.
 */
public final class Shoring extends SavedData {
    public static final String SHORING = "mining.shoring";
    static final String NAME = "exile_core_shoring";
    /** How far sideways a prop holds the ceiling, and how high above its top. */
    static final int SPAN = 2, HOLD = 3;
    /** Props a level remembers; the oldest are forgotten first. */
    static final int MAX_PROPS = 4096;

    private final Set<Long> props = new LinkedHashSet<>();

    private Shoring() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(Shoring::onPlace);
        NeoForge.EVENT_BUS.addListener(Shoring::onBreak);
    }

    static Shoring get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Shoring::new, Shoring::load, null), NAME);
    }

    /** A log set upright, by hand, right under a ceiling, by a holder of the perk becomes a prop. */
    private static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockState placed = e.getPlacedBlock();
        if (!upright(placed)) return;
        BlockPos pos = e.getPos();
        BlockState above = level.getBlockState(pos.above());
        if (above.isAir() || !above.isFaceSturdy(level, pos.above(), Direction.DOWN) || !ExileSkills.has(p, SHORING)) return;
        Shoring s = get(level);
        s.props.remove(pos.asLong());
        s.props.add(pos.asLong());
        while (s.props.size() > MAX_PROPS) s.props.remove(s.props.iterator().next());
        s.setDirty();
        creak(level, pos);
    }

    private static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !e.getState().is(BlockTags.LOGS)) return;
        Shoring s = get(level);
        if (s.props.remove(e.getPos().asLong())) s.setDirty();
    }

    private static boolean upright(BlockState s) {
        return s.is(BlockTags.LOGS) && (!s.hasProperty(RotatedPillarBlock.AXIS) || s.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y);
    }

    /**
     * Mixin hook: whether a prop holds the loose block at {@code loose} up. A prop lies up to {@link #HOLD} below it and
     * {@link #SPAN} to either side; the first found creaks.
     */
    public static boolean holds(ServerLevel level, BlockPos loose) {
        Shoring s = get(level);
        if (s.props.isEmpty()) return false;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int d = 1; d <= HOLD; d++) {
            for (int dx = -SPAN; dx <= SPAN; dx++) {
                for (int dz = -SPAN; dz <= SPAN; dz++) {
                    m.set(loose.getX() + dx, loose.getY() - d, loose.getZ() + dz);
                    long key = m.asLong();
                    if (!s.props.contains(key)) continue;
                    if (!level.getBlockState(m).is(BlockTags.LOGS)) {   // burnt, pushed or swapped since: no longer a prop
                        s.props.remove(key);
                        s.setDirty();
                        continue;
                    }
                    creak(level, m);
                    return true;
                }
            }
        }
        return false;
    }

    /** The prop takes the weight: a low creak of wood. */
    static void creak(ServerLevel level, BlockPos prop) {
        level.playSound(null, prop, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.5F, 0.55F + level.random.nextFloat() * 0.1F);
    }

    static Shoring load(CompoundTag tag, HolderLookup.Provider registries) {
        Shoring s = new Shoring();
        for (long p : tag.getLongArray("props")) s.props.add(p);
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("props", props.stream().mapToLong(Long::longValue).toArray());
        return tag;
    }
}
