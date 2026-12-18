package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.world.landmark.LandmarkPlacement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;

/**
 * A floating island whose ground spreads to the islands near it (docs/places/fortress-of-solitude.md, "The
 * malignance"; Ian, 2026-12-17: "the malignance spreads out to neighboring island"). An island kind whose JSON carries
 * {@code malignance} is a source: every other floating island that starts within its reach is drawn as itself and then
 * taken over in blotches by the source's own palette ({@link MalignancePiece}), all of it near the source and less
 * with distance ({@link Taint}); an island taken by half or more is painted with the source's biome as well, so its
 * air, spawns and growth go with its ground.
 *
 * <p>It is decided once, when an island starts, from the world seed alone, and saved with the island: nothing ticks,
 * nothing spreads afterwards, and nothing past the reach is ever touched. A source has to stand by a
 * {@link LandmarkPlacement} that nothing steers, since that is the one placement whose spots a structure start can
 * know without the generator's state.
 */
public final class Malignance {
    /**
     * What a source's JSON says: how far its malignance is whole and how far it reaches, in blocks, and how far from
     * its middle the source keeps for itself ({@code clear}, 0 for none): no other island starts with its rim inside
     * that, so what the source builds past its own island (the fortress's castles on their islets) always has room.
     */
    public record Spec(int core, int reach, int clear) {
        public static final Codec<Spec> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, 1024).fieldOf("core").forGetter(Spec::core),
                Codec.intRange(16, 1024).fieldOf("reach").forGetter(Spec::reach),
                Codec.intRange(0, 256).optionalFieldOf("clear", 0).forGetter(Spec::clear)
        ).apply(i, Spec::new));
    }

    /** How far over or under a source's level an island still counts as beside it (the Welkin and the overworld share columns). */
    private static final int BESIDE = 128;

    /**
     * One island's share of a source: where the source is and how far it reaches, the blocks it turns the island's
     * ground to, and the biome it paints an island it rules with.
     */
    public record Blight(Taint taint, IslandSpec.Palette palette, Optional<ResourceKey<Biome>> biome) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putIntArray("at", new int[] {taint.x(), taint.z(), taint.core(), taint.reach()});
            t.put("top", NbtUtils.writeBlockState(palette.top()));
            t.put("filler", NbtUtils.writeBlockState(palette.filler()));
            t.put("body", NbtUtils.writeBlockState(palette.body()));
            ListTag strata = new ListTag();
            for (BlockState b : palette.strata()) {
                strata.add(NbtUtils.writeBlockState(b));
            }
            t.put("strata", strata);
            biome.ifPresent(b -> t.putString("biome", b.location().toString()));
            return t;
        }

        static Blight load(CompoundTag t) {
            var blocks = BuiltInRegistries.BLOCK.asLookup();
            int[] at = t.getIntArray("at");
            List<BlockState> strata = new ArrayList<>();
            for (Tag b : t.getList("strata", Tag.TAG_COMPOUND)) {
                strata.add(NbtUtils.readBlockState(blocks, (CompoundTag) b));
            }
            IslandSpec.Palette palette = new IslandSpec.Palette(Optional.empty(),
                    NbtUtils.readBlockState(blocks, t.getCompound("top")),
                    NbtUtils.readBlockState(blocks, t.getCompound("filler")),
                    NbtUtils.readBlockState(blocks, t.getCompound("body")), List.copyOf(strata), false, List.of());
            Optional<ResourceKey<Biome>> biome = t.contains("biome", Tag.TAG_STRING)
                    ? Optional.of(ResourceKey.create(Registries.BIOME, ResourceLocation.parse(t.getString("biome"))))
                    : Optional.empty();
            return new Blight(new Taint(at[0], at[1], at[2], at[3]), palette, biome);
        }

        /** The biome this blight paints an island centred here with, if it rules it and the dimension paints it. */
        Optional<Holder<Biome>> paints(BlockPos origin, HolderSet<Biome> painted) {
            if (biome.isEmpty() || !taint.rules(origin.getX(), origin.getZ())) {
                return Optional.empty();
            }
            for (Holder<Biome> h : painted) {
                if (h.is(biome.get())) {
                    return Optional.of(h);
                }
            }
            return Optional.empty();
        }
    }

    /** A source as the world's data and seed lay it: its centre and the island kind that stands there. */
    private record Source(int x, int z, int level, IslandSpec spec) {
    }

    private record Sources(long seed, List<Source> list) {
    }

    /** Each world's sources, found once (its registries are its identity; the seed is checked in case one is reused). */
    private static final Map<RegistryAccess, Sources> FOUND = new WeakHashMap<>();

    private Malignance() {
    }

    /**
     * The blight an island starting at a column takes: the nearest source's whose reach holds the column, or null
     * (most islands). An island that is itself a source takes none.
     */
    static Blight over(Structure.GenerationContext ctx, IslandSpec self, int x, int z) {
        if (self.malignance().isPresent()) {
            return null;
        }
        Source nearest = null;
        double best = Double.MAX_VALUE;
        for (Source s : sources(ctx)) {
            double d = Math.hypot(x - s.x(), z - s.z());
            if (d < s.spec().malignance().get().reach() && d < best) {
                best = d;
                nearest = s;
            }
        }
        if (nearest == null) {
            return null;
        }
        Spec m = nearest.spec().malignance().get();
        return new Blight(new Taint(nearest.x(), nearest.z(), m.core(), m.reach()), nearest.spec().palette(),
                nearest.spec().biome().flatMap(Holder::unwrapKey));
    }

    /**
     * Whether an island that would start at a column, reaching {@code extent} from it at {@code level}, would stand in
     * ground a source keeps clear for itself. An island that is itself a source never does.
     */
    static boolean crowds(Structure.GenerationContext ctx, IslandSpec self, int x, int z, int extent, int level) {
        if (self.malignance().isPresent()) {
            return false;
        }
        for (Source s : sources(ctx)) {
            if (crowds(s.spec().malignance().get().clear(), Math.hypot(x - s.x(), z - s.z()), extent, level - s.level())) {
                return true;
            }
        }
        return false;
    }

    /** The rule of {@link #crowds}: a source that keeps {@code clear}, an island {@code away} from it, {@code over} its level. */
    static boolean crowds(int clear, double away, int extent, int over) {
        return clear > 0 && away < clear + extent && Math.abs(over) < BESIDE;
    }

    private static List<Source> sources(Structure.GenerationContext ctx) {
        synchronized (FOUND) {
            Sources found = FOUND.get(ctx.registryAccess());
            if (found == null || found.seed() != ctx.seed()) {
                found = new Sources(ctx.seed(), find(ctx.registryAccess(), ctx.seed()));
                FOUND.put(ctx.registryAccess(), found);
            }
            return found.list();
        }
    }

    /** Every source in the world: each guaranteed spot of each unsteered landmark set that holds a source island. */
    private static List<Source> find(RegistryAccess registries, long seed) {
        List<Source> out = new ArrayList<>();
        for (StructureSet set : registries.registryOrThrow(Registries.STRUCTURE_SET)) {
            if (!(set.placement() instanceof LandmarkPlacement placement) || !placement.unsteered()) {
                continue;
            }
            for (StructureSet.StructureSelectionEntry entry : set.structures()) {
                if (entry.structure().value() instanceof SkyIslandStructure island
                        && island.spec.malignance().isPresent()) {
                    for (ChunkPos chunk : placement.spread(seed)) {
                        int[] at = island.spot(seed, chunk);
                        out.add(new Source(at[0], at[1], at[2], island.spec));
                    }
                }
            }
        }
        return List.copyOf(out);
    }
}
