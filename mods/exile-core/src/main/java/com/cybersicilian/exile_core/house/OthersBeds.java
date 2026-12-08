package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.BedRights;
import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileAttachments;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;

/**
 * The beds that aren't the players' (Ian, 2 Dec 2026: a townsperson's bed or one the world was made with doesn't make
 * a home, broken and put back or not; docs/houses.md, "Whose house"). Each chunk remembers where its beds stood when it
 * was made and where townsfolk sleep; {@link BedRights} says what that keeps from being a home.
 */
public final class OthersBeds {
    /** Buildings people of the world live in: a bed put in one is in their building, whether or not it had one. */
    private static final TagKey<Structure> LIVED_IN = TagKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "lived_in"));

    private OthersBeds() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> {
            if (e.isNewChunk() && e.getLevel() instanceof ServerLevel && e.getChunk() instanceof LevelChunk c) remember(c);
        });
    }

    /** Notes every bed of a chunk just made. */
    private static void remember(LevelChunk chunk) {
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(OthersBeds::head)) continue;
            BlockPos from = SectionPos.of(chunk.getPos(), chunk.getSectionYFromSectionIndex(i)).origin();
            for (BlockPos p : BlockPos.betweenClosed(0, 0, 0, 15, 15, 15)) {
                if (head(section.getBlockState(p.getX(), p.getY(), p.getZ()))) {
                    chunk.getData(ExileAttachments.OTHERS_BEDS).put(from.offset(p).asLong(), BedRights.ALWAYS);
                }
            }
        }
    }

    private static boolean head(BlockState s) {
        return s.is(BlockTags.BEDS) && (!s.hasProperty(BedBlock.PART) || s.getValue(BedBlock.PART) == BedPart.HEAD);
    }

    /**
     * A townsperson lies down in this bed for the night: it is theirs for a while. A bed the world was made with keeps
     * that mark, and the night is kept on the block over it, in its room (#2784; {@link BedRights#slept}).
     */
    public static void sleptIn(ServerLevel level, BlockPos bed) {
        LevelChunk chunk = level.getChunkAt(bed);
        Long2LongOpenHashMap beds = chunk.getData(ExileAttachments.OTHERS_BEDS);
        long until = today(level) + BedRights.SLEPT_DAYS;
        long at = beds.get(bed.asLong()) == BedRights.ALWAYS ? bed.above().asLong() : bed.asLong();
        if (beds.get(at) >= until) return;
        beds.put(at, until);
        chunk.setUnsaved(true);
    }

    /**
     * A bed a town laid for itself, as a cavern room its growth dug or reopened (#2789): the town's, as one the world was
     * made with is, so lettable and never a player's home. A night kept on the bed's own block moves above it.
     */
    public static void townMade(ServerLevel level, BlockPos bed) {
        LevelChunk chunk = level.getChunkAt(bed);
        Long2LongOpenHashMap beds = chunk.getData(ExileAttachments.OTHERS_BEDS);
        long was = beds.put(bed.asLong(), BedRights.ALWAYS);
        if (was == BedRights.ALWAYS) return;
        if (was > beds.get(bed.above().asLong())) beds.put(bed.above().asLong(), was);
        chunk.setUnsaved(true);
    }

    /** Whether the house around {@code bed} is the world's or someone else's, and so never {@code who}'s home. */
    static boolean theirs(ServerLevel level, BlockPos bed, HouseScan.House house, @Nullable ServerPlayer who) {
        if (BedRights.worldMade(house, pos(bed), around(level, bed, house)) || livedIn(level, bed)) return true;
        for (RoomScan.Room room : house.rooms()) {
            Pos p = room.interior().iterator().next();
            if (livedIn(level, new BlockPos(p.x(), p.y(), p.z()))) return true;
        }
        // A housemate's building is the house's: a member may make a home in it (docs/companies.md § The house).
        return who != null && ExileServices.crimes().ownerOf(level, bed)
                .filter(o -> !Characters.is(who, o) && !com.cybersicilian.exile_core.company.Fellows.housemate(who, o)).isPresent();
    }

    /** Whether a townsperson sleeps in the bed's room, so it can't be claimed now. */
    static boolean slept(ServerLevel level, BlockPos bed, HouseScan.House house, Set<Pos> room) {
        return BedRights.slept(room, pos(bed), around(level, bed, house), today(level));
    }

    private static boolean livedIn(ServerLevel level, BlockPos at) {
        return level.structureManager().getStructureWithPieceAt(at, LIVED_IN).isValid();
    }

    /** The remembered beds of the loaded chunks the house (or the bed, without one) stands in. */
    private static Map<Pos, Long> around(ServerLevel level, BlockPos bed, HouseScan.House house) {
        int[] b = house.valid() ? house.bounds() : new int[] {bed.getX(), 0, bed.getZ(), bed.getX(), 0, bed.getZ()};
        Map<Pos, Long> out = new HashMap<>();
        for (int cx = (b[0] - 1) >> 4; cx <= (b[3] + 1) >> 4; cx++) for (int cz = (b[2] - 1) >> 4; cz <= (b[5] + 1) >> 4; cz++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null || !chunk.hasData(ExileAttachments.OTHERS_BEDS)) continue;
            for (Long2LongMap.Entry e : chunk.getData(ExileAttachments.OTHERS_BEDS).long2LongEntrySet()) {
                out.put(pos(BlockPos.of(e.getLongKey())), e.getLongValue());
            }
        }
        return out;
    }

    static Pos pos(BlockPos p) { return new Pos(p.getX(), p.getY(), p.getZ()); }

    static long today(ServerLevel level) { return level.getServer().overworld().getDayTime() / 24_000L; }
}
