package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile.rules.chemistry.Hydroactive.Wet;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.gametest.Arena;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Hydroactive metals (#2768): sodium dropped into water bursts and burns (the stack is spent, a pig on the bank is hurt
 * or set alight), a player swimming with sodium is burnt and loses some of it, and dry sodium, dropped or carried, is
 * safe. With ChemLib loaded ({@code -PwithChemLib}) the sodium is ChemLib's ingot read through the pack's data and tag;
 * without it a debug stick stands in as a sodium row (vigour 2, Na), so the wiring is tested either way. The rain case
 * (#2801) does the same with caesium (vigour 5; a knowledge book stands in).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HydroactiveGameTest {
    private static final BlockPos POOL = new BlockPos(1, 1, 1);

    private HydroactiveGameTest() {}

    /** A metal's item: ChemLib's ingot through the data, else a stand-in row (closed by the returned handle). */
    private record Stock(Item item, AutoCloseable standIn) {
        void close() {
            try {
                standIn.close();
            } catch (Exception ignored) {
                // restoring a list cannot fail
            }
        }
    }

    /**
     * Sodium, or a stand-in that stacks as an ingot does: the debug stick it once was stacks to one, so eight in a pocket
     * were eight stacks of one, each spent whole in the water (#2917).
     */
    private static Stock sodium(GameTestHelper helper) {
        return metal(helper, "chemlib:sodium_ingot", 2, "Na", Items.STRUCTURE_VOID);
    }

    /**
     * ChemLib's {@code ingotId} read through the data, asserted at {@code vigour}; without ChemLib, {@code standIn} as a
     * row of that vigour and {@code element} (each test its own stand-in item, so tests sharing a batch never read
     * another's row).
     */
    private static Stock metal(GameTestHelper helper, String ingotId, int vigour, @Nullable String element, Item standIn) {
        if (ModList.get().isLoaded("chemlib")) {
            Item ingot = BuiltInRegistries.ITEM.get(ResourceLocation.parse(ingotId));
            HydroactiveMetals.Metal m = HydroactiveMetals.of(new ItemStack(ingot));
            helper.assertTrue(m != null && m.vigour() == vigour,
                    ingotId + " is a vigour-" + vigour + " hydroactive metal in the data, got " + m);
            return new Stock(ingot, () -> {});
        }
        String id = BuiltInRegistries.ITEM.getKey(standIn).toString();
        HydroactiveMetals.Metal row = new HydroactiveMetals.Metal(ElementChartData.Keys.of(List.of(id)), vigour, element);
        return new Stock(standIn, HydroactiveMetals.withMetal(row));
    }

    /** A one-block pool {@code depth} deep at {@link #POOL}, walled and floored with stone. */
    private static void pool(GameTestHelper helper, int depth) {
        for (int y = 1; y <= depth; y++) {
            for (BlockPos side : new BlockPos[] {POOL.east(), POOL.west(), POOL.north(), POOL.south()})
                helper.setBlock(side.atY(y), Blocks.STONE);
            helper.setBlock(POOL.atY(y), Blocks.WATER);
        }
        helper.setBlock(POOL.below(), Blocks.STONE);
    }

    private static ItemEntity drop(GameTestHelper helper, BlockPos at, ItemStack stack) {
        Vec3 v = Vec3.atBottomCenterOf(helper.absolutePos(at)).add(0, 0.3, 0);
        ItemEntity e = new ItemEntity(helper.getLevel(), v.x, v.y, v.z, stack);
        e.setDeltaMovement(Vec3.ZERO);
        e.setPickUpDelay(32767);
        helper.getLevel().addFreshEntity(e);
        return e;
    }

    private static void clearSkies(ServerLevel level) {
        level.setWeatherParameters(6000, 0, false, false);
        level.setRainLevel(0);
    }

    /** Rain at once: setWeatherParameters only fades it in over ticks, and isRainingAt reads the rain level. */
    private static void rain(ServerLevel level) {
        level.setWeatherParameters(0, 200, true, false);
        level.setRainLevel(1);
    }

    /**
     * The rain case (#2801): caesium (vigour 5, certain each second in rain) dropped under open sky goes off, while a
     * player standing in the same rain with caesium in a pocket is not burnt, a pocket being wet only in water. The
     * rain is set and cleared within the one tick, as in the salt line's test, so no other test sees it; the dropped
     * stack's polls are run back to back (each a half chance) instead of waiting out the rain.
     */
    @GameTest(template = "empty", skyAccess = true)   // no barrier roof: rain reaches the stack
    public static void caesiumRainedOnGoesOffButAPocketStaysDry(GameTestHelper helper) {
        Stock cs = metal(helper, "chemlib:cesium_ingot", 5, null, Items.KNOWLEDGE_BOOK);
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(1, 1, 1);
        Arena.forceLoad(helper, BlockPos.ZERO, new BlockPos(3, 3, 3));
        Arena.open(helper, at, at.above());   // the runner's barrier ring stands here
        helper.setBlock(at.below(), Blocks.STONE);
        ItemEntity item = drop(helper, at, new ItemStack(cs.item(), 1));
        ServerPlayer p = MockPlayers.join(helper, "rained_on_caesium_carrier");
        p.moveTo(helper.absolutePos(at).getBottomCenter());
        p.getInventory().add(new ItemStack(cs.item(), 4));
        try {
            rain(level);
            helper.assertTrue(HydroactiveMetals.wet(item) == Wet.RAIN, "the dropped caesium should be rained on, is " + HydroactiveMetals.wet(item));
            helper.assertTrue(HydroactiveMetals.wet(p) == Wet.RAIN, "the carrier should be rained on, is " + HydroactiveMetals.wet(p));
            float harm = HydroactiveMetals.soak(p);
            helper.assertTrue(harm == 0 && p.getInventory().countItem(cs.item()) == 4, "rain on a pocket of caesium burnt " + harm);
            for (int poll = 0; poll < 64 && item.isAlive(); poll++) HydroactiveMetals.tickDropped(level, item);
            helper.assertFalse(item.isAlive(), "rained-on caesium never went off");
        } finally {
            clearSkies(level);
            MockPlayers.leave(p);
            cs.close();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void sodiumDroppedInWaterBursts(GameTestHelper helper) {
        Stock na = sodium(helper);
        Arena.whenLoaded(helper, BlockPos.ZERO, new BlockPos(3, 3, 3), () -> {
            pool(helper, 1);
            Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, POOL.east().above());
            ItemEntity item = drop(helper, POOL, new ItemStack(na.item(), 16));
            helper.succeedWhen(() -> {
                helper.assertFalse(item.isAlive(), "the sodium in the water is still there");
                helper.assertTrue(pig.getHealth() < pig.getMaxHealth() || pig.isOnFire() || !pig.isAlive(),
                        "the burst touched nothing on the bank");
                na.close();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void drySodiumIsSafe(GameTestHelper helper) {
        Stock na = sodium(helper);
        clearSkies(helper.getLevel());   // the template's barrier roof keeps rain off too
        BlockPos at = new BlockPos(1, 1, 1);
        Arena.forceLoad(helper, BlockPos.ZERO, new BlockPos(3, 3, 3));
        Arena.open(helper, at, at.above());   // the runner's barrier ring stands here
        helper.setBlock(at.below(), Blocks.STONE);
        ItemEntity item = drop(helper, at, new ItemStack(na.item(), 16));
        ServerPlayer p = MockPlayers.join(helper, "dry_sodium_carrier");
        p.moveTo(helper.absolutePos(new BlockPos(3, 1, 3)).getBottomCenter());
        p.getInventory().add(new ItemStack(na.item(), 8));
        helper.runAfterDelay(60, () -> {
            try {
                helper.assertTrue(HydroactiveMetals.wet(item) == Wet.DRY, "the dropped sodium should be dry, is " + HydroactiveMetals.wet(item));
                helper.assertTrue(item.isAlive() && item.getItem().getCount() == 16, "dry sodium went off");
                float harm = HydroactiveMetals.soak(p);
                helper.assertTrue(harm == 0 && p.getInventory().countItem(na.item()) == 8, "a dry pocket of sodium burnt " + harm);
                helper.assertTrue(p.getHealth() == p.getMaxHealth(), "a dry carrier was hurt");
            } finally {
                MockPlayers.leave(p);
                na.close();
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void swimmingWithSodiumBurnsTheCarrier(GameTestHelper helper) {
        Stock na = sodium(helper);
        pool(helper, 2);
        ServerPlayer p = MockPlayers.join(helper, "wet_sodium_carrier");
        helper.runAfterDelay(1, () -> {
            try {
                p.moveTo(helper.absolutePos(POOL).getBottomCenter());
                p.getInventory().add(new ItemStack(na.item(), 8));
                helper.assertTrue(HydroactiveMetals.wet(p) == Wet.WATER, "the swimmer is not wet");
                float before = p.getHealth();
                float harm = HydroactiveMetals.soak(p);
                helper.assertTrue(harm > 0, "swimming with sodium did no harm");
                helper.assertTrue(p.getHealth() < before, "the swimmer's health did not fall: " + p.getHealth());
                helper.assertTrue(p.getInventory().countItem(na.item()) == 6, "a quarter of the sodium is spent, left "
                        + p.getInventory().countItem(na.item()));
            } finally {
                MockPlayers.leave(p);
                na.close();
            }
            helper.succeed();
        });
    }
}
