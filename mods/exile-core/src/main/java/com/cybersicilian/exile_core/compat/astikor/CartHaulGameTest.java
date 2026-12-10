package com.cybersicilian.exile_core.compat.astikor;

import com.cybersicilian.exile.rules.CalorieReserve;
import com.cybersicilian.exile.rules.SoilNutrients;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.soil.SoilFertility;
import com.cybersicilian.exile_core.soil.SoilTable;
import com.cybersicilian.exile_core.vehicle.VehicleKind;
import com.jusipat.astikorcartsredux.entity.AbstractCargoCart;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** #912: a loaded cart costs its puller calories by load and distance; the seed drill holds its seed over spent soil. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CartHaulGameTest {
    // a FakePlayer, not makeMockServerPlayerInLevel: the mock's connection rejects NeoForge's attachment sync
    private static final GameProfile HAULER = new GameProfile(UUID.fromString("a3307000-0000-4000-8000-000000000912"), "cart_haul_test");

    private CartHaulGameTest() {}

    @GameTest(template = "empty")
    public static void loadedCartCostsCalories(GameTestHelper helper) {
        Entity made = BuiltInRegistries.ENTITY_TYPE.get(VehicleKind.HAND_CART.entity).create(helper.getLevel());
        if (!(made instanceof AbstractCargoCart cart)) { helper.fail("No hand cart to haul"); return; }
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        cart.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        helper.getLevel().addFreshEntity(cart);
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), HAULER);
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        CalorieReserve reserve = ExileXp.of(player).calories();
        reserve.eat(reserve.max());

        if (CargoHolds.haul(player, cart, 10) != 0) { helper.fail("An empty hand cart cost calories to haul"); return; }
        cart.setItem(0, new ItemStack(Items.STONE, 64));
        CargoHolds.weigh(cart);
        if (((CartLoad) cart).exile$load() <= 0) { helper.fail("64 stone weighed nothing in the hand cart"); return; }
        double before = reserve.calories();
        double ten = CargoHolds.haul(player, cart, 10);
        if (ten <= 0 || Math.abs(before - reserve.calories() - ten) > 1e-6) {
            helper.fail("Hauling a loaded cart ten blocks spent " + ten + " of " + before + ", left " + reserve.calories());
            return;
        }
        double twenty = CargoHolds.haul(player, cart, 20);
        if (Math.abs(twenty - 2 * ten) > 1e-6) { helper.fail("Twenty blocks cost " + twenty + ", ten cost " + ten); return; }
        cart.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void drillHoldsSeedOnSpentSoil(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.FARMLAND);
        BlockPos soil = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockState wheat = Blocks.WHEAT.defaultBlockState();
        Optional<SoilTable.Soil> kind = SoilTable.INSTANCE.soil(level.getBlockState(soil));
        if (kind.isEmpty()) { helper.fail("Farmland is no soil in the soil table"); return; }
        if (!SeedDrills.sows(level, soil.above(), wheat)) { helper.fail("The drill held its seed over fresh farmland"); return; }
        SoilFertility.set(level, soil, kind.get(), SoilNutrients.EMPTY);
        boolean sowed = SeedDrills.sows(level, soil.above(), wheat);
        SoilFertility.set(level, soil, kind.get(), kind.get().base());
        if (sowed) { helper.fail("The drill sowed wheat into spent farmland"); return; }
        helper.succeed();
    }
}
