package com.cybersicilian.exile_commons.law.watch;

import com.cybersicilian.exile.rules.crime.RealmLaw;
import com.cybersicilian.exile.rules.crime.Standing;
import com.cybersicilian.exile.rules.lockpick.LockTier;
import com.cybersicilian.exile_commons.law.Courts;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.hints.HintTip;
import com.cybersicilian.exile_core.lockpick.LockRecord;
import com.cybersicilian.exile_core.lockpick.Locks;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * A court's dungeon (docs/crime/realm.md): under its seat town, dug the first time the court takes someone. One cell
 * behind an iron door, deepslate all round, with a bed and a soul lantern; past the door a short passage and a ladder
 * shaft up to an iron hatch in the seat's ground. Outlaws and long sentences are served here ({@link RealmLaw#toDungeon}):
 * a watch's "Come along" or a court's bounty hunter brings them. Served, the warrants are clear; picking the door and
 * climbing out is breaking out of the realm's dungeon, which the court remembers.
 */
public final class Dungeon {
    /** How far under the seat's ground the cell's floor lies. */
    static final int DEPTH = 16;
    private static final int FADE_TICKS = 60;

    private Dungeon() {}

    /**
     * The court whose dungeon a "Come along" from {@code town}'s watch leads to, when the stop calls for one: an outlaw,
     * or a sentence too long for a town cell. Empty: the town cell as before.
     */
    static Optional<Courts.Court> owed(ServerPlayer p, UUID town, Standing st) {
        if (!RealmLaw.toDungeon(st.band(), Jail.sentenceFor(p, st))) return Optional.empty();
        return Law.dungeonCourt(p.serverLevel(), town, Characters.id(p));
    }

    /** What {@code p} would serve in a court's dungeon for {@code town}'s standing, in real seconds. */
    static int seconds(ServerPlayer p, Standing st) {
        return RealmLaw.dungeonSeconds(Jail.sentenceFor(p, st));
    }

    /**
     * Takes {@code p} to {@code court}'s dungeon for their standing with {@code town} (the town whose watch or land they
     * were taken in): its marked goods taken, a moment's dark, the cell, the door locked, the sentence begun. False when
     * the court keeps no dungeon (no seat town, or nowhere to dig one).
     */
    public static boolean take(ServerPlayer p, @Nullable LivingEntity captor, UUID town, Courts.Court court) {
        SettlementData towns = SettlementData.get(p.getServer());
        SettlementData.Town seat = court.seat().flatMap(towns::town).orElse(null);
        ServerLevel at = seat == null ? null : level(p, seat.dimension);
        Optional<Cells.Cell> found = at == null ? Optional.empty() : of(at, seat);
        if (found.isEmpty()) return false;
        Cells.Cell cell = found.get();
        ServerLevel here = p.serverLevel();
        UUID who = Characters.id(p);
        Standing st = Law.standing(here, town, who);
        towns.town(town).ifPresent(t -> Jail.confiscate(here, p, t));
        if (captor != null) Cue.say(captor, Component.translatable("exile_commons.watch.dungeon", court.name()));
        p.stopRiding();
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, FADE_TICKS, 0, false, false));
        BlockPos in = cell.inside();
        p.teleportTo(at, in.getX() + 0.5, in.getY(), in.getZ() + 0.5, p.getYRot(), p.getXRot());
        UUID keeper = seat.settlement.id;
        for (BlockPos d : cell.doors()) {
            Jail.swing(at, d, false);
            Locks.fit(at, d, new LockRecord(keeper, LockTier.STEEL, false, false, at.random.nextLong()));
        }
        at.playSound(null, cell.doors().get(0), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1f, 0.6f);
        WatchData.Sentence s = new WatchData.Sentence(town, seat.dimension, in, cell.min(), cell.max(), cell.doors(),
                seconds(p, st), st.heat());
        s.keeper = keeper;
        s.court = court.id();
        WatchData.get(p.getServer()).jail(who, s);
        Watch.unhunt(town, who);
        BlockPos door = cell.doors().get(0);
        ExileHints.fire(p, Watch.HINT, "dungeon", HintTip.Where.of(at.getBlockState(door), door));
        return true;
    }

    /** Whether {@code who} (a character id) is serving a sentence now, in a town cell or a court's dungeon. */
    public static boolean serving(net.minecraft.server.MinecraftServer server, UUID who) {
        return WatchData.get(server).sentence(who).isPresent();
    }

    /** The seat's dungeon: the one dug before if its door still stands, else a new one dug now. */
    static Optional<Cells.Cell> of(ServerLevel level, SettlementData.Town seat) {
        WatchData data = WatchData.get(level.getServer());
        Optional<Cells.Cell> known = data.dungeon(seat.settlement.id);
        if (known.isPresent()) {
            BlockPos door = known.get().doors().get(0);
            level.getChunk(door);   // load it: the seat may be far from anyone
            if (level.getBlockState(door).is(Blocks.IRON_DOOR)) return known;
        }
        Optional<Cells.Cell> dug = dig(level, seat.center);
        dug.ifPresent(c -> data.dungeon(seat.settlement.id, c));
        return dug;
    }

    /**
     * Digs the dungeon {@link #DEPTH} blocks under {@code centre}: a cell three wide, four long and three high (inside),
     * its door on the south, a passage of three south of it and a ladder shaft to an iron hatch at the ground.
     */
    private static Optional<Cells.Cell> dig(ServerLevel level, BlockPos centre) {
        int cx = centre.getX(), cz = centre.getZ();
        for (int x = cx - 2; x <= cx + 2; x += 4) for (int z = cz - 2; z <= cz + 7; z += 9) level.getChunk(new BlockPos(x, 0, z));
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz + 6);
        int y0 = Math.max(level.getMinBuildHeight() + 6, ground - DEPTH);
        if (ground - y0 < 6) return Optional.empty();   // no ground to dig under (a sky island, the void)
        BlockState wall = Blocks.DEEPSLATE_BRICKS.defaultBlockState(), floor = Blocks.DEEPSLATE_TILES.defaultBlockState();
        // The cell: a shell of brick round air, tiled underfoot.
        box(level, cx - 2, y0 - 1, cz - 2, cx + 2, y0 + 3, cz + 3, wall);
        box(level, cx - 1, y0 - 1, cz - 1, cx + 1, y0 - 1, cz + 2, floor);
        box(level, cx - 1, y0, cz - 1, cx + 1, y0 + 2, cz + 2, Blocks.AIR.defaultBlockState());
        // The passage and the shaft beyond the door.
        box(level, cx - 1, y0 - 1, cz + 4, cx + 1, y0 + 2, cz + 7, wall);
        box(level, cx, y0, cz + 4, cx, y0 + 1, cz + 6, Blocks.AIR.defaultBlockState());
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
        for (int y = y0; y <= ground - 2; y++) {
            if (y > y0 + 1) {
                set(level, cx - 1, y, cz + 6, wall);
                set(level, cx + 1, y, cz + 6, wall);
                set(level, cx, y, cz + 5, wall);
                set(level, cx, y, cz + 7, wall);
            }
            set(level, cx, y, cz + 6, ladder);
        }
        set(level, cx, ground - 1, cz + 6, Blocks.IRON_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.HALF, Half.TOP).setValue(TrapDoorBlock.FACING, Direction.NORTH));
        // The door, a barred grate either side of it, a cot and a lantern.
        BlockPos door = new BlockPos(cx, y0, cz + 3);
        BlockState iron = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        level.setBlock(door, iron.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2);
        level.setBlock(door.above(), iron.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2);
        set(level, cx - 1, y0 + 1, cz + 3, Blocks.IRON_BARS.defaultBlockState());
        set(level, cx + 1, y0 + 1, cz + 3, Blocks.IRON_BARS.defaultBlockState());
        BlockState bed = Blocks.BROWN_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        set(level, cx - 1, y0, cz, bed.setValue(BedBlock.PART, BedPart.FOOT));
        set(level, cx - 1, y0, cz - 1, bed.setValue(BedBlock.PART, BedPart.HEAD));
        set(level, cx + 1, y0, cz - 1, Blocks.SOUL_LANTERN.defaultBlockState());
        set(level, cx, y0, cz + 4, Blocks.SOUL_LANTERN.defaultBlockState());
        return Optional.of(new Cells.Cell(RoomType.CELL, new BlockPos(cx, y0, cz + 1), new BlockPos(cx - 1, y0, cz - 1),
                new BlockPos(cx + 1, y0 + 2, cz + 2), List.of(door)));
    }

    private static void box(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) set(level, x, y, z, state);
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, 2);
    }

    @Nullable
    private static ServerLevel level(ServerPlayer p, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        return id == null ? null : p.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }
}
