package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile.rules.chemistry.Hydroactive.Wet;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.gametest.Arena;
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
 * without it a debug stick stands in as a sodium row (vigour 2, Na), so the wiring is tested either way.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HydroactiveGameTest {
    private static final BlockPos POOL = new BlockPos(1, 1, 1);

    private HydroactiveGameTest() {}

    /** The sodium item: ChemLib's ingot through the data, else a stand-in row (closed by the returned handle). */
    private record Sodium(Item item, AutoCloseable standIn) {
        void close() {
            try {
                standIn.close();
            } catch (Exception ignored) {
                // restoring a list cannot fail
            }
        }
    }

    private static Sodium sodium(GameTestHelper helper) {
        if (ModList.get().isLoaded("chemlib")) {
            Item ingot = BuiltInRegistries.ITEM.get(ResourceLocation.parse("chemlib:sodium_ingot"));
            HydroactiveMetals.Metal m = HydroactiveMetals.of(new ItemStack(ingot));
            helper.assertTrue(m != null && m.vigour() == 2, "ChemLib's sodium ingot is a vigour-2 hydroactive metal in the data, got " + m);
            return new Sodium(ingot, () -> {});
        }
        HydroactiveMetals.Metal standIn = new HydroactiveMetals.Metal(
                ElementChartData.Keys.of(java.util.List.of("minecraft:debug_stick")), 2, "Na");
        return new Sodium(Items.DEBUG_STICK, HydroactiveMetals.withMetal(standIn));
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

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void sodiumDroppedInWaterBursts(GameTestHelper helper) {
        Sodium na = sodium(helper);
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
        Sodium na = sodium(helper);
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
        Sodium na = sodium(helper);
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
