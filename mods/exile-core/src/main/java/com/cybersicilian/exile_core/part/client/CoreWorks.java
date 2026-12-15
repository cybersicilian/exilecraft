package com.cybersicilian.exile_core.part.client;

import com.cybersicilian.exile_core.defense.DefenseRegistry;
import com.cybersicilian.exile_core.defense.ListeningDrumBlockEntity;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.kitchen.CooksTableBlockEntity;
import com.cybersicilian.exile_core.multiblock.storehouse.StorehouseControllerBlockEntity;
import com.cybersicilian.exile_core.multiblock.storehouse.StorehouseRegistry;
import com.cybersicilian.exile_core.part.client.Moving.Drive;
import com.cybersicilian.exile_core.part.client.Moving.Look;
import com.cybersicilian.exile_core.part.client.Moving.Motion;
import com.cybersicilian.exile_core.power.GeothermalVents;
import com.cybersicilian.exile_core.power.VentCapBlockEntity;
import com.cybersicilian.exile_core.storage.StorageRegistry;
import com.cybersicilian.exile_core.storage.StorageBoxBlockEntity;
import com.cybersicilian.exile_core.wiring.Wiring;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;

import static com.cybersicilian.exile_core.defense.TurretBlockEntity.KICK;
import static com.cybersicilian.exile_core.defense.TurretBlockEntity.LEVER;
import static com.cybersicilian.exile_core.defense.TurretBlockEntity.LOADED;
import static com.cybersicilian.exile_core.defense.TurretBlockEntity.PITCH;
import static com.cybersicilian.exile_core.defense.TurretBlockEntity.READY;
import static com.cybersicilian.exile_core.defense.TurretBlockEntity.ROUNDS;
import static com.cybersicilian.exile_core.defense.TurretBlockEntity.YAW;

/**
 * Exile Core's working blocks' moving parts (#1838; models by tools/textures/working_blocks.py): what moves each and how,
 * hinges in texels with the block facing north. Ian, 2026-12-02: "I want their states to accurately be reflected by their
 * appearance as well, and maybe even have animations between them".
 */
public final class CoreWorks {
    private static final String NS = "exile_core";

    private CoreWorks() {}

    private static Moving part(String block, String name, int part, Drive drive, Motion motion) {
        return Moving.of(NS, block, name, part, drive, motion);
    }

    /** A dial's needle on a gauge centred at (x, y), its face at z: low on the left, full on the right. */
    private static Motion needle(float x, float y, float z) { return Motion.turn(0, 0, 1, x, y, z, -100, 60); }

    /** The head turns to its target, then pitches. */
    private static Moving head(String block) { return part(block, "mount", YAW, Drive.round(40), Motion.turn(0, 1, 0, 8, 8, 8, 0, 360)); }

    private static Moving pitch(String block, Moving head, String model) {
        return part(block, model, PITCH, Drive.ease(30), Motion.turn(1, 0, 0, 8, 12, 8, -90, 90)).on(head);
    }

    /** Drawn while a round is ready, let go for a moment as it fires. */
    private static final Drive DRAWN = (be, p, now) ->
            be.parts().ease(LOADED, be.want(LOADED), 8, false, now) * (1 - be.parts().pulse(KICK, 1, 2, 8, now));

    static final List<Moving> ARROW_TURRET, COIN_TURRET, MUSKET_TURRET, FIRE_CONTROL;

    static {
        Moving head = head("arrow_turret"), bow = pitch("arrow_turret", head, "bow");
        ARROW_TURRET = List.of(head, bow, part("arrow_turret", "string", LOADED, DRAWN, Motion.slide(0, 0, 5)).on(bow),
                part("arrow_turret", "bolt", LOADED, DRAWN, Motion.grow(8, 13.5f, 6)).on(bow));
        Moving coin = head("coin_turret"), tilt = pitch("coin_turret", coin, "barrel");
        COIN_TURRET = List.of(coin, part("coin_turret", "barrel", KICK, Drive.pulse(1, 1, 6), Motion.slide(0, 0, 2)).on(tilt),
                part("coin_turret", "heap", ROUNDS, Drive.ease(20), Motion.grow(8, 15, 12.5f)).on(coin));
        Moving musket = head("musket_turret"), lay = pitch("musket_turret", musket, "barrel");
        MUSKET_TURRET = List.of(musket, part("musket_turret", "barrel", KICK, Drive.pulse(1, 1, 8), Motion.slide(0, 0, 1.5f)).on(lay));
        FIRE_CONTROL = List.of(part("fire_control", "lever", LEVER, Drive.ease(4), Motion.turn(1, 0, 0, 8, 8, 4.5f, -25, 25)),
                part("fire_control", "needle_0", ROUNDS, Drive.ease(20), needle(4, 11, 8.5f)),
                part("fire_control", "needle_1", READY, Drive.ease(10), needle(12, 11, 8.5f)),
                part("fire_control", "sight", YAW, Drive.round(40), Motion.turn(0, 1, 0, 8, 16, 12, 0, 360)));
    }

    static final List<Moving> BREAKER = List.of(part("breaker", "handle", 0, Drive.ease(5), Motion.turn(1, 0, 0, 4.5f, 8, 4, 0, -150)));

    static final List<Moving> VENT_CAP = List.of(
            part("vent_cap", "needle", VentCapBlockEntity.NEEDLE, Drive.ease(60), needle(8, 10.5f, 2)),
            part("vent_cap", "flap", VentCapBlockEntity.FLAP, Drive.work(30), Motion.turn(0, 0, 1, 13.75f, 12, 8, 0, 25)));

    static final List<Moving> AMMO_CRATE = List.of(
            part("ammo_crate", "lid", StorageBoxBlockEntity.LID, Drive.ease(8), Motion.turn(1, 0, 0, 8, 10, 13, 0, 100)));

    /** Each pack chest's lid (#3437), hinged at the back: lifts as you come near, as the ammo crate's does. */
    static final java.util.Map<net.minecraft.world.level.block.Block, List<Moving>> CHEST_LIDS = new java.util.HashMap<>();

    private static List<Moving> chestLid(String wood) {
        return List.of(part(wood + "_chest", "lid", StorageBoxBlockEntity.LID, Drive.ease(8), Motion.turn(1, 0, 0, 8, 10, 15, 0, 95)));
    }

    static final List<Moving> WORK_CRATE = List.of(
            part("work_crate", "lid", WorkCrateBlockEntity.LID, Drive.ease(6), Motion.turn(1, 0, 0, 8, 15, 15, 0, 75)),
            part("work_crate", "mark_north", WorkCrateBlockEntity.MARK, Drive.ease(6), Motion.turn(0, 0, 1, 8, 7, 0.5f, 0, 180)),
            part("work_crate", "mark_south", WorkCrateBlockEntity.MARK, Drive.ease(6), Motion.turn(0, 0, 1, 8, 7, 15.5f, 0, 180)));

    static final List<Moving> STOREHOUSE;

    static {
        List<Moving> parts = new ArrayList<>();
        parts.add(part("storehouse_controller", "bell", StorehouseControllerBlockEntity.BELL, Drive.pulse(2, 0, 6),
                Motion.turn(0, 0, 1, 13.5f, 8, 4.5f, 0, 20)));
        for (int i = 0; i < 3; i++) {   // each rod's beads slide over as its third of the stores fills
            int row = i;
            Drive third = (be, p, now) -> Mth.clamp(be.parts().ease(p, be.want(p), 40, false, now) * 3 - row, 0, 1);
            parts.add(part("storehouse_controller", "beads_" + i, StorehouseControllerBlockEntity.FILL, third, Motion.slide(-5.25f, 0, 0)));
        }
        STOREHOUSE = List.copyOf(parts);
    }

    /** The listening drum (#1907): the skin shivers and the peas jump at each dig heard; the needle points at the dig. */
    static final List<Moving> LISTENING_DRUM = List.of(
            part("listening_drum", "skin", ListeningDrumBlockEntity.SKIN, Drive.pulse(1, 0, 3), Motion.slide(0, 0.5f, 0)),
            part("listening_drum", "peas", ListeningDrumBlockEntity.SKIN, Drive.pulse(2, 1, 5), Motion.slide(0, 1.5f, 0)),
            part("listening_drum", "needle", ListeningDrumBlockEntity.NEEDLE, Drive.round(20), Motion.turn(0, 1, 0, 8, 0, 8, 0, 360)));

    static final List<Moving> COOKS_TABLE = List.of(
            part("cooks_table", "knife", CooksTableBlockEntity.KNIFE, Drive.work(10), Motion.turn(1, 0, 0, 1.25f, 15.5f, 12, 0, 30)));

    /**
     * A hand-cranked saw (#2339): each turn the crank goes once round its axle on the east side and the blade makes one
     * stroke through the cut. The crank's frame is square about the axle, so a whole turn ends where it began.
     */
    private static List<Moving> crankSaw(String block) {
        return List.of(part(block, "crank", 0, Drive.pulse(11, 0, 0.01f), Motion.turn(1, 0, 0, 16, 10, 8, 0, 360)),
                part(block, "blade", 0, Drive.pulse(4, 0, 7), Motion.slide(0, 0, 2)));
    }

    static final List<Moving> CRANK_SAWMILL = crankSaw("crank_sawmill"), CRANK_STONE_SAW = crankSaw("crank_stone_saw");

    // --- the diegetic sweep (#1842; models by tools/textures/works_sweep.py) -----------------------------------------

    /** How a cauldron tips out: over in 8 ticks, held 6 while it drains, back in 12. */
    private static final Drive TIPS = Drive.pulse(8, 6, 12);

    /** The iron cauldron's pot (its legs stand still): it tips over its north foot and rights itself. */
    public static final List<Moving> CAULDRON = List.of(part("cauldron", "pot",
            com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlockEntity.TIP, TIPS, Motion.turn(1, 0, 0, 8, 3, 0, 0, -70)));
    /** The clay cauldron, all of it one pot: it tips over the north edge of its foot. */
    public static final List<Moving> CLAY_CAULDRON = List.of(part("clay_cauldron", "pot",
            com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlockEntity.TIP, TIPS, Motion.turn(1, 0, 0, 8, 0, 3, 0, -70)));

    /** A cauldron's parts by its vessel: drawn by the cauldron's own renderer, under its liquid. */
    public static List<Moving> cauldron(net.minecraft.world.level.block.state.BlockState state) {
        return com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlock.vessel(state)
                == com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlock.CLAY ? CLAY_CAULDRON : CAULDRON;
    }

    /** The chemist's bench's retort hops on its stand as a batch starts. */
    static final List<Moving> CHEMISTS_BENCH = List.of(part("chemists_bench", "retort",
            com.cybersicilian.exile_core.workshop.WorkshopTableBlockEntity.RETORT, Drive.pulse(2, 1, 5), Motion.slide(0, 1, 0)));

    /** The night soil in the toilet's bowl rises with what it holds, from the bowl's floor (y 9). */
    static final List<Moving> TOILET = List.of(part("toilet", "soil",
            com.cybersicilian.exile_core.body.continence.ToiletBlockEntity.SOIL, Drive.ease(20), Motion.unroll(9)));

    /** The storage jar's wax cap sets over its mouth when it is sealed and comes away when the seal is broken. */
    static final List<Moving> STORAGE_JAR = List.of(part("storage_jar", "cap",
            com.cybersicilian.exile_core.pottery.PotteryStorageBlockEntity.CAP, Drive.ease(8), Motion.grow(8, 12.5f, 8)));

    /** The electric heater's coil glows from cold copper through red to white; only with Create, which it needs. */
    public static void heater(IEventBus modBus) {
        PartRenderer.register(modBus, com.cybersicilian.exile_core.power.ElectricHeater.BE, List.of(
                part("electric_heater", "coil", 0, Drive.ease(60), Motion.still()).look(Look.heat(0xc8764a, 0xff5a22, 0xfff1c4))));
    }

    public static void init(IEventBus modBus) {
        PartRenderer.register(modBus, Wiring.BREAKER_BE, BREAKER);
        PartRenderer.register(modBus, GeothermalVents.CAP_BE, VENT_CAP);
        PartRenderer.register(modBus, WorkRegistry.WORK_CRATE_BE, WORK_CRATE);
        PartRenderer.register(modBus, StorehouseRegistry.CONTROLLER_BE, STOREHOUSE);
        PartRenderer.register(modBus, ExileFood.COOKS_TABLE_BE, COOKS_TABLE);
        PartRenderer.register(modBus, com.cybersicilian.exile_core.lumber.LumberRegistry.CRANK_SAWMILL_BE, CRANK_SAWMILL);
        PartRenderer.register(modBus, com.cybersicilian.exile_core.stoneworks.StoneRegistry.CRANK_STONE_SAW_BE, CRANK_STONE_SAW);
        // the tables that keep a shelf under the top and have no moving parts (#1863): what stands there
        PartRenderer.register(modBus, com.cybersicilian.exile_core.workshop.Workshops.TABLE_BE,
                state -> state.is(com.cybersicilian.exile_core.workshop.Workshops.CHEMISTS_BENCH.get()) ? CHEMISTS_BENCH : List.<Moving>of(),
                CHEMISTS_BENCH);
        PartRenderer.register(modBus, com.cybersicilian.exile_core.body.continence.ExileContinence.TOILET_BE, TOILET);
        PartRenderer.register(modBus, com.cybersicilian.exile_core.pottery.PotteryRegistry.STORAGE_BE,
                state -> state.is(com.cybersicilian.exile_core.pottery.PotteryRegistry.STORAGE_JAR.get()) ? STORAGE_JAR : List.<Moving>of(),
                STORAGE_JAR);
        List<Moving> pots = new ArrayList<>(CAULDRON);   // drawn by the cauldron's own renderer
        pots.addAll(CLAY_CAULDRON);
        PartRenderer.load(modBus, pots);
        PartRenderer.register(modBus, com.cybersicilian.exile_core.alchemy.AlchemyRegistry.BENCH_BE, List.of());
        PartRenderer.register(modBus, DefenseRegistry.DRUM_BE, LISTENING_DRUM);
        List<Moving> turrets = new ArrayList<>(ARROW_TURRET);
        turrets.addAll(COIN_TURRET);
        turrets.addAll(MUSKET_TURRET);
        turrets.addAll(FIRE_CONTROL);
        PartRenderer.register(modBus, DefenseRegistry.TURRET_BE, state -> state.is(DefenseRegistry.DART_TRAP.get()) ? List.<Moving>of()
                : state.is(DefenseRegistry.ARROW_TURRET.get()) ? ARROW_TURRET
                : state.is(DefenseRegistry.COIN_TURRET.get()) ? COIN_TURRET
                : state.is(DefenseRegistry.MUSKET_TURRET.get()) ? MUSKET_TURRET : FIRE_CONTROL, turrets);
        PartRenderer.load(modBus, AMMO_CRATE);   // drawn by the storage boxes' own renderer
        List<Moving> lids = new ArrayList<>();
        for (String wood : StorageRegistry.CHESTS.keySet()) lids.addAll(chestLid(wood));
        PartRenderer.load(modBus, lids);
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) -> e.enqueueWork(() ->
                StorageRegistry.CHESTS.forEach((wood, chest) -> CHEST_LIDS.put(chest.get(), chestLid(wood)))));
        PartOutlines.init();
    }

    /** The ammo stores' renderer: the crate's lid and what each store holds. */
    public static PartRenderer<StorageBoxBlockEntity> stores() {
        return new PartRenderer<>(s -> s.is(StorageRegistry.AMMO_CRATE.get()) ? AMMO_CRATE
                : CHEST_LIDS.getOrDefault(s.getBlock(), List.of()));
    }
}
