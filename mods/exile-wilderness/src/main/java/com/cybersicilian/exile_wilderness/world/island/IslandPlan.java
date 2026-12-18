package com.cybersicilian.exile_wilderness.world.island;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * One island as decided when its structure starts: where it floats, its size and seed, its blocks, its lake, its
 * building and its islets. Saved whole with the piece, so every chunk of it, then or after a restart, draws the same
 * island even if the data that chose it has changed since.
 *
 * @param origin the centre of the island's top (its level)
 */
public record IslandPlan(BlockPos origin, int radius, int depth, long seed, IslandSpec.Palette palette,
                         IslandShape.Lake lake, BlockState bed, Hut hut, List<Islet> islets) {

    /** The island's building: its kind, its spot from the island's centre, which way it faces, its chest's loot. */
    public record Hut(int dx, int dz, Direction facing, ResourceKey<LootTable> loot, IslandBuilding kind) {
        /** The level ground a padded kind stands on: its eaves and a block round them (none for the others). */
        IslandShape.Pad pad() {
            return kind.siting == IslandBuilding.Siting.PAD || kind.siting == IslandBuilding.Siting.CROWN
                    ? new IslandShape.Pad(dx, dz, kind.half + 1) : null;
        }
    }

    /** A small island floating near the big one: its centre from the island's, radius, seed, and a bridge to it. */
    public record Islet(int dx, int dy, int dz, int radius, long seed, boolean bridge) {
        /** A chunk of rock, deeper for its size than the island it broke from. */
        IslandShape shape(float depth) {
            return new IslandShape(seed, radius, Math.max(3, Math.round(radius * Math.max(1.2f, depth * 1.6f))));
        }
    }

    /** The island's form with its lake and its building's pad. */
    public IslandShape shape() {
        return new IslandShape(seed, radius, depth).with(lake, hut == null ? null : hut.pad());
    }

    IslandShape isletShape(Islet islet) {
        return islet.shape((float) depth / radius);
    }

    /** Draws the island's lake, building and islets for a spot already chosen (radius, depth and level). */
    static IslandPlan draw(IslandSpec spec, BlockPos origin, int radius, int depth, IslandSpec.Palette palette,
                           RandomSource rnd) {
        long seed = rnd.nextLong();
        IslandShape shape = new IslandShape(seed, radius, depth);
        IslandShape.Lake lake = null;
        BlockState bed = null;
        if (spec.lake().isPresent() && rnd.nextFloat() < spec.lake().get().chance()) {
            IslandSpec.LakeSpec ls = spec.lake().get();
            lake = lake(shape, ls, radius, rnd);
            bed = ls.bed();
        }
        Hut hut = null;
        if (spec.hut().isPresent() && rnd.nextFloat() < spec.hut().get().chance()) {
            IslandSpec.HutSpec hs = spec.hut().get();
            IslandShape wet = shape.with(lake, null);
            for (IslandBuilding kind : hs.order(rnd)) {
                hut = site(wet, lake, kind, hs, rnd);
                if (hut != null) {
                    break;
                }
            }
        }
        // Islets hang off the rim, most a little lower, as if broken from it.
        List<Islet> islets = new ArrayList<>();
        int count = spec.satellites().sample(rnd);
        for (int i = 0; i < count; i++) {
            int r = 3 + rnd.nextInt(Math.max(1, radius / 5));
            double a = rnd.nextDouble() * Math.PI * 2;
            double d = shape.rim(a) + r + 2 + rnd.nextInt(10);
            islets.add(new Islet((int) Math.round(Math.cos(a) * d), rnd.nextInt(19) - 14,
                    (int) Math.round(Math.sin(a) * d), r, rnd.nextLong(), rnd.nextFloat() < spec.bridges()));
        }
        return new IslandPlan(origin, radius, depth, seed, palette, lake, bed, hut, List.copyOf(islets));
    }

    /** A lake near the centre, shrunk until it keeps a bank all round; it spills on the side it leans to. */
    private static IslandShape.Lake lake(IslandShape shape, IslandSpec.LakeSpec ls, int radius, RandomSource rnd) {
        int r = Math.max(2, Math.round(radius * ls.size().sample(rnd)));
        double a = rnd.nextDouble() * Math.PI * 2;
        double off = radius * ls.offset() * rnd.nextDouble();
        int cx = (int) Math.round(Math.cos(a) * off);
        int cz = (int) Math.round(Math.sin(a) * off);
        while (r >= 2 && !IslandShape.Lake.fits(shape, cx, cz, r)) {
            r--;
        }
        if (r < 2) {
            return null;
        }
        // The stream leaves on the side the lake leans to (degrees, 0 along +x, 90 along +z).
        int spill = ls.spill() ? Math.floorMod((int) Math.round(Math.toDegrees(a)), 360) : -1;
        return new IslandShape.Lake(cx, cz, r, ls.depth().sample(rnd), spill);
    }

    /** Where a kind stands on this island, or null when the island has no room for it. */
    private static Hut site(IslandShape shape, IslandShape.Lake lake, IslandBuilding kind, IslandSpec.HutSpec hs,
                            RandomSource rnd) {
        return switch (kind.siting) {
            case PAD -> pad(shape, lake, kind, hs, rnd);
            case CROWN -> new Hut(0, 0, Direction.from2DDataValue(rnd.nextInt(4)), hs.loot(), kind);
            case SHORE -> shore(shape, lake, kind, hs, rnd);
            case LAKE_BED -> bed(shape, lake, kind, hs);
        };
    }

    /** A pad away from the lake and its stream, well inside the rim, its door to the lake (or anywhere). */
    private static Hut pad(IslandShape shape, IslandShape.Lake lake, IslandBuilding kind, IslandSpec.HutSpec hs,
                           RandomSource rnd) {
        double away = lake == null || (lake.cx() == 0 && lake.cz() == 0)
                ? rnd.nextDouble() * Math.PI * 2 : Math.atan2(-lake.cz(), -lake.cx());
        for (double share : new double[] {0.35, 0.25, 0.15, 0}) {
            int hx = (int) Math.round(Math.cos(away) * shape.radius * share);
            int hz = (int) Math.round(Math.sin(away) * shape.radius * share);
            if (clear(shape, hx, hz, kind.half)) {
                Direction door = lake == null ? Direction.from2DDataValue(rnd.nextInt(4))
                        : Direction.fromYRot(Math.toDegrees(Math.atan2(lake.cz() - hz, lake.cx() - hx)) - 90);
                return new Hut(hx, hz, door, hs.loot(), kind);
            }
        }
        return null;
    }

    /**
     * Over the water near the shore, on the side away from the stream, facing the shore: the building's local
     * footprint (x within its half, z from -half-1 to 1) all water at least 2 deep.
     */
    private static Hut shore(IslandShape shape, IslandShape.Lake lake, IslandBuilding kind, IslandSpec.HutSpec hs,
                             RandomSource rnd) {
        if (lake == null || lake.radius() < 6) {
            return null;
        }
        double back = Math.toRadians(lake.spill() < 0 ? rnd.nextInt(360) : lake.spill() + 180);
        for (double turn : new double[] {0, 0.6, -0.6, 1.2, -1.2}) {
            double a = back + turn + (rnd.nextDouble() - 0.5) * 0.3;
            int bx = lake.cx() + (int) Math.round(Math.cos(a) * (lake.radius() - kind.half));
            int bz = lake.cz() + (int) Math.round(Math.sin(a) * (lake.radius() - kind.half));
            Direction out = Direction.fromYRot(Math.toDegrees(a) - 90);
            if (wet(shape, bx, bz, out, kind.half)) {
                return new Hut(bx, bz, out, hs.loot(), kind);
            }
        }
        return null;
    }

    private static boolean wet(IslandShape shape, int bx, int bz, Direction out, int half) {
        for (int x = -half + 1; x <= half - 1; x++) {
            for (int z = -half - 1; z <= 0; z++) {
                // local (x, z) to island columns, as the Placer turns them
                int wx = switch (out) {
                    case NORTH -> -x;
                    case EAST -> z;
                    case WEST -> -z;
                    default -> x;
                };
                int wz = switch (out) {
                    case NORTH -> -z;
                    case EAST -> -x;
                    case WEST -> x;
                    default -> z;
                };
                if (!shape.inside(bx + wx, bz + wz) || shape.water(bx + wx, bz + wz) < 2) {
                    return false;
                }
            }
        }
        return true;
    }

    /** On the lake's bed at its middle, where the water is at least 4 deep across the building. */
    private static Hut bed(IslandShape shape, IslandShape.Lake lake, IslandBuilding kind, IslandSpec.HutSpec hs) {
        if (lake == null) {
            return null;
        }
        for (int x = -kind.half; x <= kind.half; x++) {
            for (int z = -kind.half; z <= kind.half; z++) {
                if (!shape.inside(lake.cx() + x, lake.cz() + z) || shape.water(lake.cx() + x, lake.cz() + z) < 4) {
                    return null;
                }
            }
        }
        return new Hut(lake.cx(), lake.cz(), Direction.SOUTH, hs.loot(), kind);
    }

    /** Whether a pad of this half and the ground blending into it lie inside the rim and clear of water. */
    private static boolean clear(IslandShape shape, int hx, int hz, int half) {
        int r = half + 1 + IslandShape.Pad.BLEND;
        for (int x = hx - r; x <= hx + r; x++) {
            for (int z = hz - r; z <= hz + r; z++) {
                if (shape.reach(x, z) >= 0.85 || shape.water(x, z) > 0) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Everything the island, its building and islets can touch (a rim building reaches down past it). */
    public BoundingBox box() {
        IslandShape s = shape();
        int e = Math.max(s.extent(), hut == null ? 0 : hut.kind().reach) + 2;
        int above = s.maxAbove() + (hut == null ? 0 : hut.kind().height);
        BoundingBox box = new BoundingBox(origin.getX() - e, origin.getY() - s.maxBelow(), origin.getZ() - e,
                origin.getX() + e, origin.getY() + above, origin.getZ() + e);
        for (Islet i : islets) {
            IslandShape is = isletShape(i);
            int ie = is.extent();
            BlockPos c = origin.offset(i.dx(), i.dy(), i.dz());
            box.encapsulate(new BoundingBox(c.getX() - ie, c.getY() - is.maxBelow(), c.getZ() - ie,
                    c.getX() + ie, c.getY() + is.maxAbove(), c.getZ() + ie));
        }
        return box;
    }

    // ------------------------------------------------------------------------------------------------ saving

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putLong("origin", origin.asLong());
        t.putInt("radius", radius);
        t.putInt("depth", depth);
        t.putLong("seed", seed);
        t.put("top", NbtUtils.writeBlockState(palette.top()));
        t.put("filler", NbtUtils.writeBlockState(palette.filler()));
        t.put("body", NbtUtils.writeBlockState(palette.body()));
        ListTag strata = new ListTag();
        for (BlockState b : palette.strata()) {
            strata.add(NbtUtils.writeBlockState(b));
        }
        t.put("strata", strata);
        t.putBoolean("overgrown", palette.overgrown());
        ListTag wild = new ListTag();
        for (BlockState b : palette.wild()) {
            wild.add(NbtUtils.writeBlockState(b));
        }
        t.put("wild", wild);
        if (lake != null) {
            t.putIntArray("lake", new int[] {lake.cx(), lake.cz(), lake.radius(), lake.depth(), lake.spill()});
            t.put("bed", NbtUtils.writeBlockState(bed));
        }
        if (hut != null) {
            t.putIntArray("hut", new int[] {hut.dx(), hut.dz(), hut.facing().get2DDataValue()});
            t.putString("loot", hut.loot().location().toString());
            t.putString("building", hut.kind().getSerializedName());
        }
        ListTag list = new ListTag();
        for (Islet i : islets) {
            CompoundTag it = new CompoundTag();
            it.putIntArray("at", new int[] {i.dx(), i.dy(), i.dz(), i.radius()});
            it.putLong("seed", i.seed());
            it.putBoolean("bridge", i.bridge());
            list.add(it);
        }
        t.put("islets", list);
        return t;
    }

    /** The palette's wild plants; none on an island saved before they grew (docs/sky-life.md). */
    private static List<BlockState> wild(net.minecraft.core.HolderGetter<net.minecraft.world.level.block.Block> blocks,
                                         CompoundTag t) {
        List<BlockState> out = new ArrayList<>();
        for (Tag b : t.getList("wild", Tag.TAG_COMPOUND)) {
            out.add(NbtUtils.readBlockState(blocks, (CompoundTag) b));
        }
        return List.copyOf(out);
    }

    static IslandPlan load(CompoundTag t) {
        var blocks = BuiltInRegistries.BLOCK.asLookup();
        List<BlockState> strata = new ArrayList<>();
        for (Tag b : t.getList("strata", Tag.TAG_COMPOUND)) {
            strata.add(NbtUtils.readBlockState(blocks, (CompoundTag) b));
        }
        IslandSpec.Palette palette = new IslandSpec.Palette(java.util.Optional.empty(),
                NbtUtils.readBlockState(blocks, t.getCompound("top")),
                NbtUtils.readBlockState(blocks, t.getCompound("filler")),
                NbtUtils.readBlockState(blocks, t.getCompound("body")), List.copyOf(strata), t.getBoolean("overgrown"),
                wild(blocks, t));
        IslandShape.Lake lake = null;
        BlockState bed = null;
        if (t.contains("lake", Tag.TAG_INT_ARRAY)) {
            int[] l = t.getIntArray("lake");
            lake = new IslandShape.Lake(l[0], l[1], l[2], l[3], l[4]);
            bed = NbtUtils.readBlockState(blocks, t.getCompound("bed"));
        }
        Hut hut = null;
        IslandBuilding kind = IslandBuilding.byId(t.getString("building"));
        if (t.contains("hut", Tag.TAG_INT_ARRAY) && kind != null) {
            int[] h = t.getIntArray("hut");
            hut = new Hut(h[0], h[1], Direction.from2DDataValue(h[2]),
                    ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(t.getString("loot"))), kind);
        }
        List<Islet> islets = new ArrayList<>();
        for (Tag e : t.getList("islets", Tag.TAG_COMPOUND)) {
            CompoundTag it = (CompoundTag) e;
            int[] a = it.getIntArray("at");
            islets.add(new Islet(a[0], a[1], a[2], a[3], it.getLong("seed"), it.getBoolean("bridge")));
        }
        return new IslandPlan(BlockPos.of(t.getLong("origin")), t.getInt("radius"), t.getInt("depth"), t.getLong("seed"),
                palette, lake, bed, hut, List.copyOf(islets));
    }
}
