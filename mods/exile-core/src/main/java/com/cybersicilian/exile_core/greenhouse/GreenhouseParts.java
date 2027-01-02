package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.world.item.ItemStack;
import com.cybersicilian.exile.rules.CleanRoom;
import com.cybersicilian.exile.rules.GrowRoom.Test;
import com.cybersicilian.exile.rules.GrowRoom.Verdict;
import com.cybersicilian.exile.rules.GrowRoom;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlockEntity;
import com.cybersicilian.exile_core.alchemy.WaterSupply;
import com.cybersicilian.exile_core.multiblock.form.ControlPart;
import com.cybersicilian.exile_core.multiblock.form.Fittings;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.service.ServiceWork;
import com.cybersicilian.exile_core.world.CleanRooms;
import com.cybersicilian.exile_core.world.GrowRooms;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The formed greenhouse's parts past glass and stove (#2381), read from the house itself rather than the room scan:
 * <ul>
 *   <li><b>Cistern</b> (Act 3): the kept cauldron in the front wall. While it holds water, farmland in the beds that has
 *   all but dried out (moisture under {@link #WET_BELOW}) is wetted; {@link #WETS_PER_LEVEL} wettings spend one level
 *   of the cauldron, filled by bucket. It waters the soil only: the held humidity is the glass's (Greenhouse.hold),
 *   so one part keeps one verb (#2611).</li>
 *   <li><b>Lit stove cue</b>: smoke rises at the stove's face while its burn lasts ({@code burns_until}).</li>
 *   <li><b>Ladder rungs</b> ({@link #judge}, installed into {@link GrowRooms#installFormed}): Act 6 LIT, lit grow
 *   lights ({@code #exile_core:grow_lights}) in the beds, one per {@code floor_per_lamp} bed columns; Act 7 SEALED,
 *   its door and vent shut; FILTERED, air filters (the clean room's {@code filter_materials}, an encased fan) standing
 *   in the beds, one per {@code volume_per_filter} bed cells. The room scan can't judge a formed house fairly: a
 *   two-block door and the roof vent count three doors, over the clean room's two.</li>
 * </ul>
 */
final class GreenhouseParts {
    static final String CISTERN = "cistern";
    private static final String ORIGIN = "cistern_origin";
    /** How often {@link #tick} runs: the smoke; the cistern every {@link #WATER_EVERY}th time. */
    static final int TICKS = 20, WATER_EVERY = 5;
    /**
     * Farmland wettings one cauldron level pays for, and the moisture under which a bed is wetted (#2611). Farmland
     * loses a step about every 68 s (random ticks), so a cell wetted only once it is nearly dry (under 2) asks for
     * water about every 7 minutes: a 7x7 bed about 7 wettings a minute. 48 a level makes a bucket (three levels, 144
     * wettings) last about a day (20 minutes) for a 7x7 bed, three days for the starter 3x3. Wetting at every step, as
     * the first draft did with 16 a level, emptied a bucket in about a minute.
     */
    static final int WETS_PER_LEVEL = 48, WET_BELOW = 2;
    /** Wettings paid but not yet drawn from the cistern, and whether the last pass found dry soil with no water. */
    static final String OWED = "cistern_owed", THIRSTY = "cistern_thirsty";

    private GreenhouseParts() {}

    /** The master's slow tick: smoke from a lit stove, and the cistern now and then. */
    static void tick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (now < m.data().getLong(GreenhouseBehaviour.BURNS_UNTIL)) smoke(m, level);
        if (WaterSupply.ready(m)) cell(m, CISTERN).ifPresent(pos -> WaterSupply.refill(m, pos));
        if (Math.floorMod(now / TICKS, WATER_EVERY) == 0 && MachineSettings.running(m)) water(m, level);
        BedWork.climate(m, level);
    }

    /** Smoke at the stove's front face, where the player sees it from outside. */
    private static void smoke(FormedMachine m, ServerLevel level) {
        Direction face = ControlPart.of(m).map(c -> c.worldFace(m.rotation())).orElse(Direction.SOUTH);
        BlockPos at = m.controllerPos().relative(face);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.getX() + 0.5, at.getY() + 0.7, at.getZ() + 0.5, 1, 0.15, 0.05, 0.15, 0.01);
        level.sendParticles(ParticleTypes.SMALL_FLAME, at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, 2, 0.2, 0.05, 0.2, 0.0);
    }

    /**
     * Wets the dry farmland in the beds from the cistern; returns how many were wetted. Each wetting is owed to the
     * cistern, paid a level at a time; with the cistern dry nothing is wetted and the house reads thirsty.
     */
    static int water(FormedMachine m, ServerLevel level) {
        Optional<BlockPos> cistern = cell(m, CISTERN);
        var actual = new BedWork(m);
        long origin = m.data().getLong(ORIGIN);
        boolean known = m.data().getInt(OWED) > 0 && m.data().contains(ORIGIN, net.minecraft.nbt.Tag.TAG_LONG);
        boolean charged = false;
        int perLevel = 0;
        int wetted = 0, owed = m.data().getInt(OWED);
        boolean thirsty = false;
        for (MultiblockPattern.Cell c : m.layout().interior()) {
            BlockPos p = at(m, c);
            if (!level.isLoaded(p)) continue;
            BlockState s = level.getBlockState(p);
            if (!s.is(Blocks.FARMLAND) || s.getValue(FarmBlock.MOISTURE) >= WET_BELOW) continue;
            if (owed <= 0) {
                // Draw roof water first. A full cauldron supplies exactly three paid charges.
                var supplier = Fittings.fitted(m, "gutter").map(Fittings.Site::at);
                if (!draw(level, supplier)) {
                    if (!draw(level, cistern)) { thirsty = true; break; }
                    supplier = cistern;
                }
                var inlet = supplier.orElseThrow();
                known = charged = true;
                origin = BedWork.cell(m, inlet);
                MachineActivity.emit(m, "cistern_draw", TICKS, inlet, null, ItemStack.EMPTY, 1, -1, 0);
                if (perLevel == 0) perLevel = (int) Math.round(WETS_PER_LEVEL / ServiceWork.costFactor(m));
                owed += perLevel;
            }
            if (level.getBlockState(p) != s || !level.setBlock(p,
                    s.setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE), Block.UPDATE_CLIENTS)) continue;
            actual.wet(p, origin, known);
            owed--;
            wetted++;
        }
        if (charged || owed != m.data().getInt(OWED) || thirsty != m.data().getBoolean(THIRSTY)) {
            if (owed > 0 && known) m.data().putLong(ORIGIN, origin);
            else m.data().remove(ORIGIN);
            m.data().putInt(OWED, owed);
            m.data().putBoolean(THIRSTY, thirsty);
            m.changed();
        }
        actual.watered();
        if (wetted > 0) com.cybersicilian.exile_core.progress.OperatorCredit.produced(m);
        return wetted;
    }

    /** Takes one level from the cistern if it holds water. */
    private static boolean draw(ServerLevel level, Optional<BlockPos> cistern) {
        if (cistern.isEmpty() || !level.isLoaded(cistern.get())) return false;
        if (level.getBlockEntity(cistern.get()) instanceof AlchemistCauldronBlockEntity vat) {
            if (!vat.plainWater() || vat.waterLevels() <= 0) return false;
            int levels = vat.waterLevels();
            vat.drawWater();
            return vat.waterLevels() == levels - 1;
        }
        BlockState s = level.getBlockState(cistern.get());
        if (!s.is(Blocks.WATER_CAULDRON)) return false;
        LayeredCauldronBlock.lowerFillLevel(s, level, cistern.get());
        var after = level.getBlockState(cistern.get());
        int levels = s.getValue(LayeredCauldronBlock.LEVEL);
        return levels == 1 ? after.is(Blocks.CAULDRON)
                : after.is(Blocks.WATER_CAULDRON) && after.getValue(LayeredCauldronBlock.LEVEL) == levels - 1;
    }

    /** The cistern's water, 0 to 1 (a full cauldron is 1). */
    static float cisternShare(FormedMachine m) {
        Optional<BlockPos> c = cell(m, CISTERN);
        if (c.isEmpty()) return 0f;
        if (m.level().getBlockEntity(c.get()) instanceof AlchemistCauldronBlockEntity vat)
            return vat.plainWater() ? vat.waterLevels() / (float) AlchemistCauldronBlockEntity.WATER_FULL : 0f;
        BlockState s = m.level().getBlockState(c.get());
        return s.is(Blocks.WATER_CAULDRON) ? s.getValue(LayeredCauldronBlock.LEVEL) / (float) LayeredCauldronBlock.MAX_FILL_LEVEL : 0f;
    }

    static Optional<BlockPos> cell(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos);
    }

    /** The formed greenhouse over {@code pos} judges the grow room's tests itself; empty where none stands. */
    static Optional<Verdict> judge(ServerLevel level, BlockPos pos, Set<Test> needs) {
        GreenhouseIndex.House h = GreenhouseIndex.get(level).at(pos);
        if (h == null || !level.isLoaded(h.master()) || !(level.getBlockEntity(h.master()) instanceof FormedMachine m)) return Optional.empty();
        return Optional.of(verdict(m, level, needs, GrowRooms.INSTANCE.spec(), CleanRooms.INSTANCE.spec()));
    }

    /** The grow room's tests, in their order, read from the house's own parts and beds. */
    static Verdict verdict(FormedMachine m, ServerLevel level, Set<Test> needs, GrowRoom.Spec grow, CleanRoom.Spec clean) {
        int lamps = 0, filters = 0, volume = 0;
        for (MultiblockPattern.Cell c : m.layout().interior()) {
            BlockState s = level.getBlockState(at(m, c));
            volume++;
            if (s.is(RoomClimates.GROW_LIGHTS) && GrowRooms.lit(s)) lamps++;
            if (clean.isFilter(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath())) filters++;
        }
        int lampsNeeded = GrowRoom.lampsNeeded(GreenhouseBehaviour.beds(m), grow);
        int filtersNeeded = Math.max(1, (volume + clean.volumePerFilter() - 1) / Math.max(1, clean.volumePerFilter()));
        for (Test t : Test.values()) {
            if (!needs.contains(t)) continue;
            boolean ok = switch (t) {
                case LIT -> lamps >= lampsNeeded;
                case SEALED -> shut(m, level);
                case FILTERED -> filters >= filtersNeeded;
            };
            if (!ok) return new Verdict(Optional.of(t), lamps, lampsNeeded);
        }
        return new Verdict(Optional.empty(), lamps, lampsNeeded);
    }

    /** Sealed: every door and vent of the house is there and shut (an open doorway or a lost trapdoor is a hole). */
    static boolean shut(FormedMachine m, ServerLevel level) {
        for (String part : new String[] {GreenhouseBehaviour.DOOR, GreenhouseBehaviour.VENT}) {
            for (FormLayout.PartCell cell : m.layout().cellsOf(part)) {
                BlockState s = level.getBlockState(m.worldPos(cell));
                if (!s.hasProperty(BlockStateProperties.OPEN) || s.getValue(BlockStateProperties.OPEN)) return false;
            }
        }
        return true;
    }

    private static BlockPos at(FormedMachine m, MultiblockPattern.Cell c) { return m.controllerPos().offset(c.dx(), c.dy(), c.dz()); }
}
