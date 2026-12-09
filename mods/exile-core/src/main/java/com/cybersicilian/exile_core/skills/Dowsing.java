package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Mining's Dowsing (#2421, #1818): the ground a loose rock is read from (Float's survey, {@link MiningSense}) also gives
 * up its fluid pockets. Pick up a loose rock and a bucket of each fluid pooled under that chunk of ground (water, lava)
 * stands over it, and the nearest pocket of each drips from where it lies, so you hear which way and how deep. A pocket
 * is a still source below the solid ground's surface; open lakes and seas don't count. Shown to the holder alone.
 */
public final class Dowsing {
    public static final String DOWSING = "mining.dowsing";
    /** The least time between two readings, as Float's. */
    static final long EVERY = MiningSense.FLOAT_EVERY;

    /** One fluid dowsed for: its tag, the icon shown and the drip heard from its nearest pocket. */
    record Kind(TagKey<Fluid> fluid, ItemStack icon, SoundEvent drip) {}

    static final List<Kind> KINDS = List.of(
            new Kind(FluidTags.WATER, new ItemStack(Items.WATER_BUCKET), SoundEvents.POINTED_DRIPSTONE_DRIP_WATER),
            new Kind(FluidTags.LAVA, new ItemStack(Items.LAVA_BUCKET), SoundEvents.POINTED_DRIPSTONE_DRIP_LAVA));

    private Dowsing() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(Dowsing::onBreak);
    }

    private static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p) || !new ItemStack(e.getState().getBlock()).is(MiningSense.LOOSE_ROCKS)
                || !ExileSkills.has(p, DOWSING) || !NicheActs.rationed(p, "dowsing", EVERY)) return;
        ServerLevel level = p.serverLevel();
        BlockPos at = e.getPos();
        BlockPos[] nearest = pockets(level, at);
        List<ItemStack> shown = new ArrayList<>();
        for (int i = 0; i < KINDS.size(); i++) {
            BlockPos pocket = nearest[i];
            if (pocket == null) continue;
            Kind k = KINDS.get(i);
            shown.add(k.icon());
            p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(k.drip()), SoundSource.BLOCKS,
                    pocket.getX() + 0.5, pocket.getY() + 0.5, pocket.getZ() + 0.5, 2.0F, 0.9F, p.getRandom().nextLong()));
        }
        if (!shown.isEmpty()) Cue.show(p, at.above(), shown.toArray(ItemStack[]::new));
    }

    /**
     * The nearest pocket of each {@link #KINDS} entry in {@code at}'s chunk below it, by index (null where none lies): a
     * source block under the solid ground's surface of its column.
     */
    static BlockPos[] pockets(ServerLevel level, BlockPos at) {
        BlockPos[] nearest = new BlockPos[KINDS.size()];
        double[] best = new double[KINDS.size()];
        LevelChunk chunk = level.getChunkAt(at);
        LevelChunkSection[] sections = chunk.getSections();
        int bx = chunk.getPos().getMinBlockX(), bz = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(s -> !s.getFluidState().isEmpty())) continue;
            int by = SectionPos.sectionToBlockCoord(level.getSectionYFromSectionIndex(i));
            if (by > at.getY()) continue;
            for (int y = 0; y < 16 && by + y <= at.getY(); y++) {
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        FluidState f = section.getFluidState(x, y, z);
                        if (f.isEmpty() || !f.isSource()) continue;
                        if (by + y >= chunk.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z)) continue;   // open water, not a pocket
                        m.set(bx + x, by + y, bz + z);
                        double d = m.distSqr(at);
                        for (int k = 0; k < KINDS.size(); k++) {
                            if (!f.is(KINDS.get(k).fluid()) || nearest[k] != null && d >= best[k]) continue;
                            nearest[k] = m.immutable();
                            best[k] = d;
                        }
                    }
                }
            }
        }
        return nearest;
    }
}
