package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.process.hub.Carry;
import com.cybersicilian.exile_core.process.hub.Courier;
import com.cybersicilian.exile_core.process.hub.HubBoard;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The breeding hub's board (#2678): a row per cross on the greenhouse's Jobs band, a chip per step: the two parents
 * carried and planted, growing (the slower parent's stage, the time left read from the pace the crops have kept so
 * far), the seed carried to the plate, read, the best line replanted, the rest carried to a chest, done. Server side.
 */
public final class CrossBoard {
    /**
     * A crop stage's expected ticks before a crop has shown its pace: one random tick per block every
     * 4096 / randomTickSpeed ticks, and about one in six of them grows a wet, well-laid bed (vanilla's crop odds).
     */
    static final int GROWTH_ODDS = 6;

    private CrossBoard() {}

    /** A row's key: the cross, and the station it stands at now. */
    public record Row(GreenhouseCross cross, BlockPos at) {}

    /** Every cross as a job, its stage and time left as it stands. */
    public static List<StageBoard.Entry<Row>> entries(FormedMachine house) {
        if (!(house.level() instanceof ServerLevel level)) return List.of();
        List<GreenhouseCross> crosses = GreenhouseCross.all(house.data(), level.registryAccess());
        Optional<Carry> carry = Carry.read(house.data(), GreenhouseBreeding.CARRY, level.registryAccess());
        BlockPos plate = house.controllerPos();
        List<StageBoard.Entry<Row>> out = new ArrayList<>();
        for (GreenhouseCross c : crosses) {
            Optional<Carry> mine = carry.filter(k -> k.kind().endsWith(":" + c.id));
            BlockPos bed = c.bedA == null ? plate : c.bedA;
            int toBed = Courier.ticks(plate, bed);
            Grow g = grow(level, c);
            int i = c.step.ordinal();
            List<ProcessJob.Stage> stages = List.of(
                    carry("plant_a", i == 0 ? mine : Optional.empty(), toBed),
                    carry("plant_b", i == 1 ? mine : Optional.empty(), toBed),
                    ProcessJob.Stage.work("grow", g.total()),
                    carry("seed", i == 3 ? mine : Optional.empty(), toBed),
                    ProcessJob.Stage.work("read", 1),
                    carry("replant", i == 5 ? mine : Optional.empty(), toBed),
                    carry("store", i == 6 ? mine : Optional.empty(), ProcessJob.MIN_CARRY_TICKS),
                    ProcessJob.Stage.collect());
            int left = mine.map(Carry::left).orElse(i == 2 ? g.left() : stages.get(i).ticks());
            BlockPos at = switch (c.step) {
                case PLANT_B -> c.bedB == null ? plate : c.bedB;
                case PLANT_A, GROW, REPLANT -> bed;
                default -> plate;
            };
            out.add(new StageBoard.Entry<>(new Row(c, at), ProcessJob.restore(stages, i, left, c.why)));
        }
        return out;
    }

    private static ProcessJob.Stage carry(String what, Optional<Carry> under, int ticks) {
        return new ProcessJob.Stage(ProcessJob.Kind.CARRY, what, under.map(Carry::total).orElse(Math.max(ProcessJob.MIN_CARRY_TICKS, ticks)));
    }

    /** The growing step's whole time and time left, in ticks. */
    record Grow(int total, int left) {}

    /**
     * The slower parent's stage as time: its stages to go at the pace the two have kept since planting (the time taken
     * over the stages grown), or at the expected pace before they have grown one. The stage itself ends only when both
     * crops are ripe on their own clock.
     */
    static Grow grow(ServerLevel level, GreenhouseCross c) {
        CropBlock crop = GreenhouseBreeding.crop(c.species());
        if (crop == null) return new Grow(1, 1);
        int max = crop.getMaxAge();
        int perAge = expected(level);
        int age = 0;
        if (c.step == GreenhouseCross.Step.GROW && c.bedA != null && c.bedB != null) {
            age = Math.min(age(level, c.bedA, crop), age(level, c.bedB, crop));
            long since = level.getGameTime() - c.plantedAt;
            if (age > 0 && since > 0) perAge = (int) Math.min(Integer.MAX_VALUE / Math.max(1, max), since / age);
        } else if (c.step.ordinal() > GreenhouseCross.Step.GROW.ordinal()) {
            age = max;
        }
        int total = Math.max(1, max * perAge);
        return new Grow(total, Math.max(0, (max - age) * perAge));
    }

    private static int age(ServerLevel level, BlockPos pos, CropBlock crop) {
        BlockState s = level.getBlockState(pos);
        return s.is(crop) ? crop.getAge(s) : 0;
    }

    static int expected(ServerLevel level) {
        int speed = Math.max(1, level.getGameRules().getInt(GameRules.RULE_RANDOMTICKING));
        return 4096 / speed * GROWTH_ODDS;
    }

    /** Each chip's icon: the parent's seed for its planting, the crop growing, the loupe reading, the best line, a chest. */
    private static final HubBoard.Lookups<Row> LOOKUPS = new HubBoard.Lookups<>(
            r -> r.cross().best.isEmpty() ? r.cross().a.copy() : r.cross().best.copy(), Row::at, (r, chip) -> switch (chip.what()) {
                case "plant_a", "grow" -> r.cross().a.copy();
                case "plant_b" -> r.cross().b.copy();
                case "seed" -> r.cross().harvest.isEmpty() ? r.cross().a.copy() : r.cross().harvest.get(0).copy();
                case "read" -> new ItemStack(ExileGenomics.BREEDERS_LOUPE.get());
                case "replant" -> r.cross().best.isEmpty() ? r.cross().a.copy() : r.cross().best.copy();
                default -> new ItemStack(Items.CHEST);
            });

    /** The Jobs band: a row per cross, stopped first. */
    public static List<MachinePanel.Job> jobs(FormedMachine house) {
        return HubBoard.jobs(entries(house), LOOKUPS);
    }

    /** The plate's jobs gauge, only while the house has crosses. */
    static List<MachinePanel.Gauge> gauges(FormedMachine house) {
        List<StageBoard.Entry<Row>> e = entries(house);
        return e.isEmpty() ? List.of() : List.of(HubBoard.gauge(e));
    }

    /** The first stopped cross as the State band says it, pointing at where it stands. */
    static MachinePanel.State stopped(FormedMachine house) {
        StageBoard.Row<Row> row = HubBoard.firstStopped(entries(house));
        return row == null ? null : MachinePanel.State.of(MachinePanel.Kind.STARVED, HubBoard.why(row)).pointing(row.key().at(), ItemStack.EMPTY);
    }
}
