package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.units.ElectricHeat;
import com.cybersicilian.exile_core.power.ElectricHeater;
import com.cybersicilian.exile_core.power.ElectricHeaterBlockEntity;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Electric Heater (#1343, #1344). FE is pushed into the heater's underside each tick, as a wire would. Under a
 * basin with a mechanical mixer turned by a creative motor it runs Create's Heated brass mixing; with no FE the same
 * build mixes nothing. With a turning fan two blocks off and nothing on top it lights, and Create reads blasting at it.
 * A beam (128 FE a tick into its beam charge, what Oritech's beam sink gives it from a stock Enderic Laser) makes it
 * Superheated, and the basin melts cobblestone to lava; on the wire alone it never does, and when the beam stops it
 * falls back to Heated within a second. No heat level of it ever heats a boiler. Needs Create in the dev run ({@code -PwithIntegratedFarming}); registered by
 * {@link CreateCompat} only when Create is loaded.
 */
@PrefixGameTestTemplate(false)
public final class ElectricHeaterGameTest {
    private static final String BATCH = "exile_electric_heater";
    private static final BlockPos HEATER = new BlockPos(3, 2, 2), BASIN = HEATER.above(), MIXER = BASIN.above(2),
            COG = MIXER.east(), MOTOR = COG.above(), FAN = HEATER.west(2), FAN_MOTOR = FAN.west();

    private ElectricHeaterGameTest() {}

    private static Block create(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", id));
    }

    private static Item createItem(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create", id));
    }

    /** A wire's worth of FE into the heater's underside every tick. */
    static void wire(GameTestHelper h, BlockPos heater) {
        h.onEachTick(() -> {
            IEnergyStorage in = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, h.absolutePos(heater), Direction.DOWN);
            if (in != null) in.receiveEnergy(ElectricHeat.WIRE_FE_PER_TICK * 2, false);
        });
    }

    static HeatLevel heat(GameTestHelper h, BlockPos heater) {
        BlockState s = h.getBlockState(heater);
        return s.hasProperty(ElectricHeater.HEAT) ? s.getValue(ElectricHeater.HEAT) : HeatLevel.NONE;
    }

    /** A beam's worth of FE into the heater's beam charge every tick while {@code on} says so. */
    static void beam(GameTestHelper h, BooleanSupplier on) {
        h.onEachTick(() -> {
            if (on.getAsBoolean() && h.getBlockEntity(HEATER) instanceof ElectricHeaterBlockEntity be) be.beam(128);
        });
    }

    /** A heater, a basin holding {@code items}, and a mixer over it, turned through a cogwheel by a creative motor. */
    static void mixer(GameTestHelper h, ItemStack... items) {
        h.setBlock(HEATER, ElectricHeater.BLOCK.get());
        h.setBlock(BASIN, create("basin"));
        h.setBlock(MIXER, create("mechanical_mixer"));
        // a mixer has no shaft: it turns as a small cog, so a cogwheel beside it, turned from above, meshes with it
        h.setBlock(COG, create("cogwheel").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        h.setBlock(MOTOR, create("creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN));
        // a mixer needs Create's medium speed (30 RPM); a creative motor starts at 16
        ((com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity) h.getBlockEntity(MOTOR)).generatedSpeed.setValue(64);
        IItemHandler basin = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(BASIN), Direction.UP);
        h.assertTrue(basin != null, "the basin takes no items");
        for (ItemStack item : items) ItemHandlerHelper.insertItem(basin, item, false);
    }

    static ItemStack[] brass() {
        return new ItemStack[] {new ItemStack(Items.COPPER_INGOT), new ItemStack(createItem("zinc_ingot"))};
    }

    static boolean lava(GameTestHelper h) {
        IFluidHandler tank = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(BASIN), null);
        if (tank == null) return false;
        for (int i = 0; i < tank.getTanks(); i++) if (tank.getFluidInTank(i).is(Fluids.LAVA)) return true;
        return false;
    }

    /** The basin's items and the mixer's speed, for a failure. */
    static String what(GameTestHelper h) {
        StringBuilder sb = new StringBuilder("basin");
        IItemHandler inv = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(BASIN), null);
        if (inv != null) for (int i = 0; i < inv.getSlots(); i++) if (!inv.getStackInSlot(i).isEmpty()) sb.append(' ').append(inv.getStackInSlot(i));
        if (h.getBlockEntity(MIXER) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity k) sb.append(", mixer at ").append(k.getSpeed());
        else sb.append(", mixer ").append(h.getBlockState(MIXER));
        sb.append(", motor ").append(h.getBlockState(MOTOR));
        if (h.getBlockEntity(MOTOR) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity k) sb.append(" at ").append(k.getSpeed());
        sb.append(", between ").append(h.getBlockState(BASIN.above()));
        return sb.toString();
    }

    static boolean holds(GameTestHelper h, BlockPos at, Item item) {
        IItemHandler inv = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(at), null);
        if (inv == null) return false;
        for (int i = 0; i < inv.getSlots(); i++) if (inv.getStackInSlot(i).is(item)) return true;
        return false;
    }

    /** Wired, under a basin: Heated, and the mixer makes brass (Create's Heated mixing). */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 600)
    public static void aWiredHeaterUnderABasinMixesBrass(GameTestHelper h) {
        mixer(h, brass());
        wire(h, HEATER);
        h.succeedWhen(() -> {
            h.assertTrue(heat(h, HEATER) == HeatLevel.KINDLED, "a wired heater under a basin is " + heat(h, HEATER));
            h.assertTrue(holds(h, BASIN, createItem("brass_ingot")), "the basin over a wired heater made no brass: " + what(h));
        });
    }

    /** No FE: cold, and the same mixer makes nothing. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 400)
    public static void anUnwiredHeaterMixesNothing(GameTestHelper h) {
        mixer(h, brass());
        h.runAtTickTime(300, () -> {
            h.assertTrue(heat(h, HEATER) == HeatLevel.NONE, "a heater with no FE is " + heat(h, HEATER));
            h.assertFalse(holds(h, BASIN, createItem("brass_ingot")), "a cold heater's basin made brass");
            h.succeed();
        });
    }

    /** Wired, nothing on top, a turning fan blowing through it: it lights and Create reads blasting there. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 400)
    public static void aFanThroughAWiredHeaterBlasts(GameTestHelper h) {
        h.setBlock(HEATER, ElectricHeater.BLOCK.get());
        h.setBlock(FAN, create("encased_fan").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        h.setBlock(FAN_MOTOR, create("creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        wire(h, HEATER);
        h.succeedWhen(() -> {
            h.assertTrue(heat(h, HEATER) == HeatLevel.KINDLED, "a wired heater in a fan's air is " + heat(h, HEATER));
            h.assertTrue(AllFanProcessingTypes.BLASTING.isValidAt(h.getLevel(), h.absolutePos(HEATER)),
                    "Create does not read blasting at a lit heater");
        });
    }

    /** A beam on a heater under a basin: Superheated, and the mixer melts cobblestone (Create's Superheated mixing). */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 600)
    public static void aBeamOnAHeaterUnderABasinMeltsCobblestone(GameTestHelper h) {
        mixer(h, new ItemStack(Items.COBBLESTONE, 4));
        beam(h, () -> true);
        h.succeedWhen(() -> {
            h.assertTrue(heat(h, HEATER) == HeatLevel.SEETHING, "a beamed heater under a basin is " + heat(h, HEATER));
            h.assertTrue(lava(h), "the basin over a beamed heater made no lava: " + what(h));
        });
    }

    /** On the wire alone it is only Heated: the same build never melts cobblestone. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 400)
    public static void aWiredHeaterNeverMeltsCobblestone(GameTestHelper h) {
        mixer(h, new ItemStack(Items.COBBLESTONE, 4));
        wire(h, HEATER);
        h.runAtTickTime(300, () -> {
            h.assertTrue(heat(h, HEATER) == HeatLevel.KINDLED, "a wired heater under a basin is " + heat(h, HEATER));
            h.assertFalse(lava(h), "a heater on the wire alone made lava");
            h.succeed();
        });
    }

    /** Wired and beamed: Superheated while the beam lands, back to Heated within a second of it stopping. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 300)
    public static void itIsSuperheatedOnlyWhileABeamFeedsIt(GameTestHelper h) {
        mixer(h);
        wire(h, HEATER);
        beam(h, () -> h.getTick() < 100);
        h.runAtTickTime(99, () -> h.assertTrue(heat(h, HEATER) == HeatLevel.SEETHING, "beamed, it is " + heat(h, HEATER)));
        h.runAtTickTime(100 + ElectricHeat.BUFFER_TICKS + 5, () -> {
            h.assertTrue(heat(h, HEATER) == HeatLevel.KINDLED, "a second after the beam, it is " + heat(h, HEATER));
            h.succeed();
        });
    }

    /** It is never a boiler heater, at any heat. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void itNeverHeatsABoiler(GameTestHelper h) {
        h.setBlock(HEATER, ElectricHeater.BLOCK.get());
        BlockPos at = h.absolutePos(HEATER);
        for (HeatLevel level : HeatLevel.values()) {
            BlockState s = ElectricHeater.BLOCK.get().defaultBlockState().setValue(ElectricHeater.HEAT, level);
            float heat = BoilerHeater.findHeat(h.getLevel(), at, s);
            h.assertTrue(heat == BoilerHeater.NO_HEAT, "a boiler over a " + level + " heater reads heat " + heat);
        }
        h.succeed();
    }
}
