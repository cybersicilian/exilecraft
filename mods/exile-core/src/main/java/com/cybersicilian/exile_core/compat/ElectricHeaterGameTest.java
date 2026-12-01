package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.units.ElectricHeat;
import com.cybersicilian.exile_core.power.ElectricHeater;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Electric Heater (#1343). FE is pushed into the heater's underside each tick, as a wire would. Under a basin with
 * a mechanical mixer turned by a creative motor it runs Create's Heated brass mixing; with no FE the same build mixes
 * nothing. With a turning fan two blocks off and nothing on top it lights, and Create reads blasting at it. No heat
 * level of it ever heats a boiler. Needs Create in the dev run ({@code -PwithIntegratedFarming}); registered by
 * {@link CreateCompat} only when Create is loaded.
 */
@PrefixGameTestTemplate(false)
public final class ElectricHeaterGameTest {
    private static final String BATCH = "exile_electric_heater";
    private static final BlockPos HEATER = new BlockPos(3, 2, 2), BASIN = HEATER.above(), MIXER = BASIN.above(2),
            MOTOR = MIXER.above(), FAN = HEATER.west(2), FAN_MOTOR = FAN.west();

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

    /** A heater, a basin holding a copper and a zinc ingot, and a mixer turned by a creative motor over it. */
    static void mixer(GameTestHelper h) {
        h.setBlock(HEATER, ElectricHeater.BLOCK.get());
        h.setBlock(BASIN, create("basin"));
        h.setBlock(MIXER, create("mechanical_mixer"));
        h.setBlock(MOTOR, create("creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN));
        IItemHandler basin = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(BASIN), Direction.UP);
        h.assertTrue(basin != null, "the basin takes no items");
        ItemHandlerHelper.insertItem(basin, new ItemStack(Items.COPPER_INGOT), false);
        ItemHandlerHelper.insertItem(basin, new ItemStack(createItem("zinc_ingot")), false);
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
        mixer(h);
        wire(h, HEATER);
        h.succeedWhen(() -> {
            h.assertTrue(heat(h, HEATER) == HeatLevel.KINDLED, "a wired heater under a basin is " + heat(h, HEATER));
            h.assertTrue(holds(h, BASIN, createItem("brass_ingot")), "the basin over a wired heater made no brass");
        });
    }

    /** No FE: cold, and the same mixer makes nothing. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 400)
    public static void anUnwiredHeaterMixesNothing(GameTestHelper h) {
        mixer(h);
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
