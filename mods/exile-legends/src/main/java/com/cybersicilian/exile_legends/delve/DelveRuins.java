package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile.rules.story.facts.SiteTexts;
import com.cybersicilian.exile_commons.town.TownGround;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.memorial.MemorialBlock;
import com.cybersicilian.exile_legends.memorial.MemorialBlockEntity;
import com.cybersicilian.exile_legends.memorial.MemorialInit;
import com.cybersicilian.exile_legends.realm.RealmData;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.Tags;

/**
 * A town that fell in play, brought to its ruin where it stands (#2328, docs/emergent-dungeons.md § A place that falls
 * in play). The live turn razes or ravages a standing settlement after its chunks generated, so nothing generates it
 * as a ruin: its site gains a delve ({@link DelveSeasons}), and the Commons town over it is the delve's shell. This
 * breaks that town by the delve's scar and its decay, a chunk at a time as its chunks are loaded and never while a
 * player stands on the town's ground:
 *
 * <ul>
 *   <li>every wound takes doors, shutters, glass, beds, cloth and lights, a share that grows with the decay;</li>
 *   <li>a burnt place ({@code BURNT}, {@code STARFALL}) loses what burns, and what is left of it is charred, with soot
 *   on its stone;</li>
 *   <li>a ravaged place has its timber and walls breached and its masonry cracked;</li>
 *   <li>a place left, cleared or emptied by plague or flood only stands open, and grows moss with the years.</li>
 * </ul>
 *
 * The ground itself is never touched (the scan of a column stops at earth, stone, sand or water), nor is anything that
 * holds something or bears words (a block entity other than a bed), so what the townsfolk left lies where it lay. The
 * delve's mouth is set at the town's gate, the threshold, and its story stone at the town's square, carved with the
 * loudest line its story room tells. Every choice is a hash of the site and the block, so a ruin laid in two sittings
 * is the ruin it would have been in one. The town's record is rewritten as the ruin starts ({@link DelveFallen}; Ian,
 * 2026-12-13): its people die or take the road, its stores go, and it takes nobody in for a spell. The ruin is laid
 * over the ground the town had when it fell ({@link DelveFallen#ground}), not the hamlet its emptied roll shrinks to.
 */
final class DelveRuins {
    /** Ticks between looks at the towns still to ruin, and the chunks laid in one look at most. */
    private static final int EVERY = 40, CHUNKS = 8;
    /** How far under a column's top the ruin reaches: a tall building's height. */
    private static final int DEPTH = 28;
    /** Set without neighbour or shape updates, as the delve builder sets: nothing laid falls or flows. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private enum Way { FIRE, FORCE, NEGLECT }

    private DelveRuins() {}

    /** A site gained its first delve: if a town stands over it, the town is to be brought to ruin. */
    static void fell(MinecraftServer server, DelvePlanned next) {
        if (town(server.overworld(), next).isPresent()) DelveData.get(server).ruin(next.site());
    }

    /** The Commons town whose ground the site's spot lies on. */
    static Optional<SettlementData.Town> town(ServerLevel overworld, DelvePlanned p) {
        return SettlementData.get(overworld.getServer()).townAt(overworld, new BlockPos(p.x(), 0, p.z()));
    }

    /** Lays what can be laid of each town still to ruin: its loaded chunks, while no player stands on its ground. */
    static void look(ServerLevel overworld) {
        if (overworld.getGameTime() % EVERY != 0) return;
        DelveData data = DelveData.get(overworld.getServer());
        for (int site : data.ruining()) {
            Optional<DelvePlanned> planned = data.delve(site);
            Optional<SettlementData.Town> town = planned.flatMap(p -> town(overworld, p));
            if (town.isEmpty()) {
                data.ruinDone(site);   // no town there any more: the mouth is set at the site's spot, as any other
                continue;
            }
            if (occupied(overworld, town.get())) continue;   // never while a player is inside its bounds
            DelveFallen.record(overworld.getServer(), town.get(), planned.get());   // once: the ledger falls with the walls
            if (lay(overworld, town.get(), planned.get(), CHUNKS)) {
                data.ruinDone(site);
                ExileLegends.LOG.info("The town over site {} lies in ruin", site);
            }
        }
    }

    private static boolean occupied(ServerLevel level, SettlementData.Town town) {
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !level.dimension().location().toString().equals(town.dimension)) continue;
            if (TownGround.inColumn(town.center.getX(), town.center.getZ(), p.blockPosition().getX(), p.blockPosition().getZ(),
                    DelveFallen.ground(town))) return true;
        }
        return false;
    }

    /**
     * Lays up to {@code most} more chunks of the town's ground, loaded ones only; true once every chunk of it is laid.
     * The chunk that holds the gate also gets the mouth, and the one that holds the square the story stone.
     */
    static boolean lay(ServerLevel level, SettlementData.Town town, DelvePlanned planned, int most) {
        DelveData data = DelveData.get(level.getServer());
        int site = planned.site();
        Set<Long> done = data.ruined(site);
        int r = DelveFallen.ground(town), cx = town.center.getX(), cz = town.center.getZ();
        BlockPos gate = town.gate(), square = town.square();
        boolean whole = true;
        int laid = 0;
        for (int x = (cx - r) >> 4; x <= (cx + r) >> 4; x++) {
            for (int z = (cz - r) >> 4; z <= (cz + r) >> 4; z++) {
                long key = ChunkPos.asLong(x, z);
                if (done.contains(key)) continue;
                if (laid >= most || !level.hasChunk(x, z)) {
                    whole = false;
                    continue;
                }
                chunk(level, town, planned, x, z);
                if (gate.getX() >> 4 == x && gate.getZ() >> 4 == z) {
                    data.mouth(site, DelveMouths.hatch(level, gate.getX(), gate.getZ(), site));
                }
                if (square.getX() >> 4 == x && square.getZ() >> 4 == z) stone(level, square, planned);
                data.ruined(site, key);
                laid++;
            }
        }
        return whole;
    }

    /** One chunk of the town's ground: every column on it, from its top down to the ground. */
    private static void chunk(ServerLevel level, SettlementData.Town town, DelvePlanned planned, int chunkX, int chunkZ) {
        int cx = town.center.getX(), cz = town.center.getZ(), r = DelveFallen.ground(town);
        for (int x = chunkX << 4; x < (chunkX << 4) + 16; x++) {
            for (int z = chunkZ << 4; z < (chunkZ << 4) + 16; z++) {
                if (TownGround.inColumn(cx, cz, x, z, r)) column(level, planned, x, z);
            }
        }
    }

    /** One column of a fallen town, from its top down to the ground it stands on. */
    static void column(ServerLevel level, DelvePlanned planned, int x, int z) {
        Delve d = planned.delve();
        Way way = way(d);
        double strength = strength(d.decay());
        double moss = switch (d.decay()) {
            case FRESH -> 0;
            case WORN -> 0.05;
            case OLD -> 0.12;
            case ANCIENT -> 0.22;
        };
        boolean starfall = d.contents().stream().anyMatch(c -> c instanceof Content.Scar s && s.wound() == Delve.Wound.STARFALL);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
        // What stands in the open on top of the column and stops nothing (a torch on the ground or a wall's top, a
        // lantern, a carpet, a crop) is above that heightmap: the scan below never met it, so a ruin's street torches
        // stayed lit (aBurntTownReadsAsItsDelve, 2026-12-14: "an ancient ruin's lights are out"). Only the fragile
        // is taken up there; grass and flowers are left to the land.
        int open = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        for (int y = open; y > top; y--) {
            p.set(x, y, z);
            BlockState state = level.getBlockState(p);
            if (!state.isAir() && fragile(state)) wreck(level, p, state, planned.site(), way, strength, moss, starfall);
        }
        for (int y = top; y > top - DEPTH && y >= level.getMinBuildHeight(); y--) {
            p.set(x, y, z);
            BlockState state = level.getBlockState(p);
            if (state.isAir()) continue;
            if (ground(state)) break;
            wreck(level, p, state, planned.site(), way, strength, moss, starfall);
        }
    }

    /** What the place's scar did to it; a place with no scar was only left. */
    private static Way way(Delve d) {
        Way way = Way.NEGLECT;
        for (Content c : d.contents()) {
            if (!(c instanceof Content.Scar s)) continue;
            switch (s.wound()) {
                case BURNT, STARFALL -> way = Way.FIRE;
                case RAVAGED -> {
                    if (way != Way.FIRE) way = Way.FORCE;
                }
                case ABANDONED, CLEARED, PLAGUE, FLOOD -> { }
            }
        }
        return way;
    }

    /** The share of what breaks that is broken: more the longer the place has lain. */
    private static double strength(Delve.Decay decay) {
        return switch (decay) {
            case FRESH -> 0.35;
            case WORN -> 0.5;
            case OLD -> 0.65;
            case ANCIENT -> 0.8;
        };
    }

    /** The land a town stands on: where a column's scan stops, and what a ruin never changes. */
    private static boolean ground(BlockState s) {
        return !s.getFluidState().isEmpty() || s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD)
                || s.is(BlockTags.SAND) || s.is(BlockTags.SNOW) || s.is(BlockTags.ICE) || s.is(BlockTags.TERRACOTTA)
                || s.is(Tags.Blocks.ORES) || s.is(Tags.Blocks.GRAVELS) || s.is(Blocks.CLAY) || s.is(Blocks.DIRT_PATH)
                || s.is(Blocks.FARMLAND) || s.is(Blocks.BEDROCK);
    }

    /** What stands open or goes out when a place falls, whatever felled it. */
    private static boolean fragile(BlockState s) {
        return s.is(BlockTags.DOORS) || s.is(BlockTags.TRAPDOORS) || s.is(Tags.Blocks.GLASS_BLOCKS)
                || s.is(Tags.Blocks.GLASS_PANES) || s.is(BlockTags.BEDS) || s.is(BlockTags.WOOL)
                || s.is(BlockTags.WOOL_CARPETS) || s.is(BlockTags.CANDLES) || s.is(BlockTags.FLOWER_POTS)
                || s.is(BlockTags.CROPS) || s.is(BlockTags.FENCE_GATES) || light(s);
    }

    private static boolean light(BlockState s) {
        return s.getBlock() instanceof TorchBlock || s.getBlock() instanceof LanternBlock || s.is(BlockTags.CANDLES);
    }

    private static void wreck(ServerLevel level, BlockPos p, BlockState state, int site, Way way, double strength,
                              double moss, boolean starfall) {
        boolean bed = state.getBlock() instanceof BedBlock;
        if (state.hasBlockEntity() && !bed) return;   // what holds something or bears words stays as it was left
        double u = roll(site, p, 1), v = roll(site, p, 2);
        if (fragile(state)) {
            double share = light(state) ? Math.min(1, strength + 0.35) : way == Way.NEGLECT ? strength * 0.6 : strength;
            if (u < share) clear(level, p, state);
            return;
        }
        boolean cube = state.isCollisionShapeFullBlock(level, p);
        boolean burns = state.isFlammable(level, p, Direction.UP);
        switch (way) {
            case FIRE -> {
                if (burns) {
                    if (u < strength) clear(level, p, state);
                    else if (cube) level.setBlock(p, (v < 0.12 ? Blocks.COAL_BLOCK : Blocks.BLACKSTONE).defaultBlockState(), QUIET);
                } else if (cube) {
                    if (starfall && v < 0.03) level.setBlock(p, Blocks.OBSIDIAN.defaultBlockState(), QUIET);
                    else if (v < 0.18) level.setBlock(p, Blocks.BLACKSTONE.defaultBlockState(), QUIET);
                }
            }
            case FORCE -> {
                if (burns) {
                    if (u < strength * 0.6) clear(level, p, state);
                } else if (cube) {
                    Block cracked = DelvePalette.cracked(state.getBlock());
                    if (u < strength * 0.2) clear(level, p, state);
                    else if (v < 0.25 && cracked != state.getBlock()) level.setBlock(p, cracked.defaultBlockState(), QUIET);
                }
            }
            case NEGLECT -> { }
        }
        if (!burns && cube && moss > 0 && roll(site, p, 3) < moss && level.getBlockState(p) == state) {
            Block mossy = DelvePalette.mossy(state.getBlock());
            if (mossy != state.getBlock()) level.setBlock(p, mossy.defaultBlockState(), QUIET);
        }
    }

    /** Takes a block away with nothing dropped; a door or a bed takes its other half with it. */
    private static void clear(ServerLevel level, BlockPos p, BlockState state) {
        boolean paired = state.getBlock() instanceof DoorBlock || state.getBlock() instanceof BedBlock;
        level.setBlock(p, Blocks.AIR.defaultBlockState(), paired ? Block.UPDATE_ALL : QUIET);
    }

    /** A number in [0, 1) that is the same for the same site, block and {@code salt}. */
    private static double roll(int site, BlockPos p, int salt) {
        long h = site * 0x9E3779B97F4A7C15L ^ p.asLong() * 0xBF58476D1CE4E5B9L ^ salt * 0x94D049BB133111EBL;
        h ^= h >>> 30;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 27;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }

    /**
     * The story stone at the square: a carved memorial stone with the loudest line the delve's story room tells, or
     * the site's own account when the Chronicle had no words for it. No line at all leaves no stone.
     */
    static void stone(ServerLevel level, BlockPos square, DelvePlanned planned) {
        Optional<SiteAccount> account = RealmData.siteAccount(level.getServer(), planned.site());
        Optional<String> text = told(planned).or(() -> account.flatMap(SiteTexts::memorialStone));
        if (text.isEmpty()) return;
        String by = account.flatMap(SiteAccount::house).orElse("the chroniclers");
        for (int ring = 1; ring <= 3; ring++) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos spot = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, square.relative(dir, ring));
                BlockPos under = spot.below();
                if (!level.getBlockState(spot).canBeReplaced() || !level.getBlockState(under).isSolid()
                        || !level.getFluidState(under).isEmpty() || level.getBlockState(under).is(BlockTags.TRAPDOORS)) continue;
                BlockState stone = MemorialInit.MEMORIAL_STONE.get().defaultBlockState()
                        .setValue(MemorialBlock.FACING, dir.getOpposite())
                        .setValue(MemorialBlock.CARVED, true);
                if (!level.setBlockAndUpdate(spot, stone)) continue;
                if (level.getBlockEntity(spot) instanceof MemorialBlockEntity be) be.carve(-(long) planned.site() - 1L, text.get(), by);
                return;
            }
        }
    }

    /** The first line the story room's telling has words for, loudest event first. */
    static Optional<String> told(DelvePlanned planned) {
        for (Content c : planned.delve().contents()) {
            if (!(c instanceof Content.Telling t)) continue;
            for (long event : t.events()) {
                String line = planned.lines().get(event);
                if (line != null && !line.isBlank()) return Optional.of(line.strip());
            }
        }
        return Optional.empty();
    }
}
