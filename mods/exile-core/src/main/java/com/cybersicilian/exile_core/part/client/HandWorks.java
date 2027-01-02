package com.cybersicilian.exile_core.part.client;

import com.cybersicilian.exile_core.dressing.Arrastra;
import com.cybersicilian.exile_core.dressing.DressingRegistry;
import com.cybersicilian.exile_core.dressing.RockerBoxBlock;
import com.cybersicilian.exile_core.dressing.SpallingStoneBlock;
import com.cybersicilian.exile_core.fishing.RodHolderBlockEntity;
import com.cybersicilian.exile_core.fishing.Tackle;
import com.cybersicilian.exile_core.garbage.GarbageRegistry;
import com.cybersicilian.exile_core.garbage.LandfillBlockEntity;
import com.cybersicilian.exile_core.lumber.LumberRegistry;
import com.cybersicilian.exile_core.lumber.SawhorseBlock;
import com.cybersicilian.exile_core.part.client.Moving.Drive;
import com.cybersicilian.exile_core.part.client.Moving.Linkage;
import com.cybersicilian.exile_core.part.client.Moving.Motion;
import com.cybersicilian.exile_core.pollution.PollutionRegistry;
import com.cybersicilian.exile_core.pollution.ScrubberBlockEntity;
import com.cybersicilian.exile_core.quern.QuernRegistry;
import com.cybersicilian.exile_core.stock.BenchViseBlock;
import com.cybersicilian.exile_core.stock.StockRegistry;
import com.cybersicilian.exile_core.stoneworks.CrankStoneSawBlockEntity;
import com.cybersicilian.exile_core.stoneworks.StoneRegistry;
import com.cybersicilian.exile_core.workshop.SpinningWheelBlock;
import com.cybersicilian.exile_core.workshop.Workshops;
import com.cybersicilian.exile_core.work.HandStationBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;

import static com.cybersicilian.exile_core.work.CrankedBlockEntity.CRANK;
import static com.cybersicilian.exile_core.work.CrankedBlockEntity.CUT;
import static com.cybersicilian.exile_core.work.CrankedBlockEntity.TRAY;

/**
 * The hand stations' moving parts (models by tools/textures/works_hand.py, hinges in texels facing north). On a crank
 * station each part is geared to the one crank ({@link #TURN}), so nothing moves that the crank doesn't drive.
 */
final class HandWorks {
    /** The crank: it has weight, coasts, and runs on without a stop while it is kept in swing. */
    private static final Drive TURN = Drive.spin(0.4f);
    /** The work going down under the tool, and what gathers in a tray or under a bench. */
    private static final Drive WORK = Drive.forward(12), GATHER = Drive.ease(40);

    private HandWorks() {}

    private static Moving part(String block, String name, int part, Drive drive, Motion motion) {
        return Moving.of("exile_core", block, name, part, drive, motion);
    }

    /** Round an axle along x, at (y, z); {@code turns} to one of the crank's, backwards when negative. */
    private static Motion axle(float y, float z, float turns) { return Motion.turn(1, 0, 0, 8, y, z, 0, 360 * turns); }

    static final List<Moving> QUERN = List.of(
            part("quern", "runner", CRANK, TURN, Motion.turn(0, 1, 0, 8, 9, 9, 0, 360)),
            part("quern", "meal", TRAY, GATHER, Motion.grow(8, 1, 2).unlessNone()),
            part("quern", "ring", CUT, WORK, Motion.still().unlessNone()));

    /** A frame saw: the sash goes to and fro by the crank as it sinks through the piece, the cut open behind it. */
    private static List<Moving> saw(String block) {
        Moving sunk = part(block, "blade", CUT, WORK, Motion.raise(1.2f, -6.9f));
        return List.of(part(block, "crank", CRANK, TURN, axle(10, 9.5f, 1)),
                part(block, "blade", CRANK, TURN.through(Linkage.PITMAN), Motion.slide(0, 0, 2)).on(sunk),
                part(block, "kerf", CUT, WORK, Motion.unroll(12.1f).unlessNone()));
    }

    static final List<Moving> SAWMILL = with(saw("crank_sawmill"), part("crank_sawmill", "dust", TRAY, GATHER, Motion.grow(8, 0, 9).unlessNone()));

    static final List<Moving> STONE_SAW = with(saw("crank_stone_saw"),
            part("crank_stone_saw", "water", CrankStoneSawBlockEntity.WATER, Drive.ease(20), Motion.raise(-1.75f, 0).unlessNone()),
            part("crank_stone_saw", "grit", CrankStoneSawBlockEntity.GRIT, Drive.ease(20), Motion.raise(-1.75f, 0).unlessNone()),
            part("crank_stone_saw", "fence", CrankStoneSawBlockEntity.FENCE, Drive.ease(8).through(Linkage.BACK), Motion.slide(-1, 0, 0)));

    static final List<Moving> STAMP_MILL = stampMill();

    /** Three stamps on one shaft, a third of a turn apart: each cam lifts its stamp, and lets it drop. */
    private static List<Moving> stampMill() {
        List<Moving> out = new ArrayList<>(List.of(part("crank_stamp_mill", "crank", CRANK, TURN, axle(12, 10.5f, 1)),
                part("crank_stamp_mill", "shaft", CRANK, TURN, axle(12, 10.5f, 1))));
        for (int i = 0; i < 3; i++) {
            float lead = i / 3f;
            out.add(part("crank_stamp_mill", "cam_" + i, CRANK, TURN.through(s -> Mth.frac(s + lead)), axle(12, 10.5f, 1)));
            out.add(part("crank_stamp_mill", "stamp_" + i, CRANK, TURN.through(Linkage.cam(lead)), Motion.raise(0, 2.5f)));
        }
        return List.copyOf(out);
    }

    /** The rolls turn against each other and draw the piece through toward the tray. */
    static final List<Moving> DRAWING_BENCH = List.of(part("drawing_bench", "crank", CRANK, TURN, axle(10.5f, 8, -1)),
            part("drawing_bench", "axle", CRANK, TURN, axle(10.5f, 8, -1)), part("drawing_bench", "roll_low", CRANK, TURN, axle(10.5f, 8, -1)),
            part("drawing_bench", "roll_high", CRANK, TURN, axle(12.75f, 8, 1)));

    static final List<Moving> BENCH_VISE = benchVise();

    /** The screw's handle turns and the jaw comes up to the piece; the tongs pull out from the draw plate. */
    private static List<Moving> benchVise() {
        Moving jaw = part("bench_vise", "jaw", BenchViseBlock.JAW, Drive.ease(10).through(Linkage.BACK), Motion.slide(0, 0, -1.5f));
        return List.of(jaw, part("bench_vise", "handle", BenchViseBlock.JAW, Drive.ease(10), Motion.turn(0, 0, 1, 8, 13, 2, 0, -540)).on(jaw),
                part("bench_vise", "tongs", BenchViseBlock.TONGS, Drive.pulse(7, 2, 3), Motion.slide(4, 0, 0).unlessNone()));
    }

    static final List<Moving> ROCKER_BOX = rockerBox();

    private static List<Moving> rockerBox() {
        Moving cradle = part("rocker_box", "cradle", RockerBoxBlock.CRADLE, Drive.sway(RockerBoxBlock.PERIOD, RockerBoxBlock.FADE),
                Motion.turn(0, 0, 1, 8, RockerBoxBlock.PIVOT, 8, -RockerBoxBlock.LEAN, RockerBoxBlock.LEAN));
        return List.of(cradle, part("rocker_box", "water", RockerBoxBlock.WASH, Drive.pulse(4, 10, 14), Motion.raise(-0.7f, 0).unlessNone()).on(cradle));
    }

    static final List<Moving> SAWHORSE = List.of(part("sawhorse", "kerf", SawhorseBlock.KERF, WORK, Motion.unroll(24.1f).unlessNone()),
            part("sawhorse", "dust", SawhorseBlock.DUST, GATHER, Motion.grow(8, 0, 8).unlessNone()));

    private static final List<Moving> SWEEP = List.of(
            part("spalling_stone", "sweep", Arrastra.SWEEP, Drive.round(16), Motion.turn(0, 1, 0, 8, 0, 8, 0, -360)));

    private static final class StoneRenderer extends PartRenderer<HandStationBlockEntity> {
        StoneRenderer() { super(state -> SPALLING_STONE); }

        @Override public void render(HandStationBlockEntity be, float partial, PoseStack pose,
                                     MultiBufferSource buffers, int light, int overlay) {
            super.render(be, partial, pose, buffers, light, overlay);
            if (be.getLevel() != null && Arrastra.built(be.getLevel(), be.getBlockPos()))
                moving(be, SWEEP, partial, pose, buffers, light);
        }
    }

    static final List<Moving> SPALLING_STONE = List.of(
            part("spalling_stone", "chips", SpallingStoneBlock.CHIPS, GATHER, Motion.grow(8, 10, 8).unlessNone()));

    /** The wheel coasts longer than a crank: strokes in time keep it turning without a stop. */
    private static final Drive SPUN = Drive.spin(0.2f);
    static final List<Moving> SPINNING_WHEEL = spinningWheel();

    /** A stroke is one press of the treadle, one turn of the wheel and two of the bobbin, the yarn winding on round it. */
    private static List<Moving> spinningWheel() {
        Moving bobbin = part("spinning_wheel", "bobbin", SpinningWheelBlock.WHEEL, SPUN, axle(9.5f, 8, 2));
        return List.of(part("spinning_wheel", "wheel", SpinningWheelBlock.WHEEL, SPUN, axle(10, 8, 1)), bobbin,
                part("spinning_wheel", "yarn", SpinningWheelBlock.YARN, Drive.forward(SpinningWheelBlock.WINDING), wound(9.5f, 8, 0.5f).unlessNone()).on(bobbin),
                part("spinning_wheel", "treadle", SpinningWheelBlock.WHEEL, SPUN.through(Linkage.PITMAN), Motion.turn(1, 0, 0, 8, 1, 1.5f, 0, 12)));
    }

    /** Thickens round an axle along x, at (y, z), from {@code bare} of its full width. */
    private static Motion wound(float y, float z, float bare) {
        return (pose, s) -> {
            float k = Mth.lerp(s, bare, 1);
            pose.translate(0, y / 16, z / 16);
            pose.scale(1, k, k);
            pose.translate(0, -y / 16, -z / 16);
        };
    }

    /** The rod set on the bank nods at the fork while a catch pulls, its bell and its line with it. */
    static final List<Moving> ROD_HOLDER = List.of(part("rod_holder", "rod", RodHolderBlockEntity.NOD, Drive.work(16), Motion.turn(1, 0, 0, 8, 11, 8, 0, -6))
            .on(part("rod_holder", "rod", RodHolderBlockEntity.ROD, Drive.ease(1), Motion.still().unlessNone())));

    /** The scrubber's fan never stops, the air going through it; the acid it has caught stands in the tube. */
    private static final float FAN_TURN = 24;
    static final List<Moving> SCRUBBER = List.of(
            part("scrubber", "fan", ScrubberBlockEntity.TUBE, (be, p, now) -> (float) (now % FAN_TURN / FAN_TURN), Motion.turn(0, 1, 0, 8, 13.5f, 8, 0, 360)),
            part("scrubber", "acid", ScrubberBlockEntity.TUBE, GATHER, Motion.unroll(4.25f).unlessNone()));

    /** A landfill's heap rises as it fills; the Nullium bin keeps nothing, and the slab that unmakes turns in it. */
    private static final float VOID_TURN = 160;

    private static List<Moving> heap(String block) {
        return List.of(part(block, "heap", LandfillBlockEntity.FILL, GATHER, Motion.unroll(2).unlessNone()));
    }

    static final List<Moving> LANDFILL = heap("landfill"), LINED_LANDFILL = heap("lined_landfill"),
            NULLIUM_BIN = List.of(part("nullium_bin", "void", LandfillBlockEntity.FILL, (be, p, now) -> (float) (now % VOID_TURN / VOID_TURN),
                    Motion.turn(0, 1, 0, 8, 7.5f, 8, 0, 360)));

    private static List<Moving> with(List<Moving> parts, Moving... more) {
        List<Moving> out = new ArrayList<>(parts);
        out.addAll(List.of(more));
        return List.copyOf(out);
    }

    static void register(IEventBus modBus) {
        PartRenderer.register(modBus, QuernRegistry.QUERN_BE, QUERN);
        PartRenderer.register(modBus, LumberRegistry.CRANK_SAWMILL_BE, SAWMILL);
        PartRenderer.register(modBus, StoneRegistry.CRANK_STONE_SAW_BE, STONE_SAW);
        PartRenderer.register(modBus, DressingRegistry.CRANK_STAMP_MILL_BE, STAMP_MILL);
        PartRenderer.register(modBus, StockRegistry.DRAWING_BENCH_BE, DRAWING_BENCH);
        PartRenderer.register(modBus, StockRegistry.BENCH_VISE_BE, BENCH_VISE);
        PartRenderer.register(modBus, DressingRegistry.ROCKER_BOX_BE, ROCKER_BOX);
        PartRenderer.register(modBus, LumberRegistry.SAWHORSE_BE, SAWHORSE);
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(DressingRegistry.SPALLING_STONE_BE.get(), ctx -> new StoneRenderer()));
        PartRenderer.load(modBus, SPALLING_STONE);
        PartRenderer.load(modBus, SWEEP);
        PartRenderer.register(modBus, Workshops.SPINNING_WHEEL_BE, SPINNING_WHEEL);
        PartRenderer.register(modBus, Tackle.ROD_HOLDER_BE, ROD_HOLDER);
        PartRenderer.register(modBus, PollutionRegistry.SCRUBBER_BE, SCRUBBER);
        PartRenderer.register(modBus, GarbageRegistry.LANDFILL_BE, s -> s.is(GarbageRegistry.NULLIUM_BIN.get()) ? NULLIUM_BIN
                : s.is(GarbageRegistry.LINED_LANDFILL.get()) ? LINED_LANDFILL : LANDFILL,
                with(LANDFILL, LINED_LANDFILL.getFirst(), NULLIUM_BIN.getFirst()));
    }
}
