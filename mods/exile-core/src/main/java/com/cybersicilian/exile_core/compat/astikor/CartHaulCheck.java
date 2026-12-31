package com.cybersicilian.exile_core.compat.astikor;

import com.cybersicilian.exile.rules.CalorieReserve;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.vehicle.VehicleKind;
import com.jusipat.astikorcartsredux.entity.AbstractCargoCart;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** #912's cart check, run by {@link CartHaulGameTest}: only loaded when that test finds Astikor in the run. */
final class CartHaulCheck {
    // a FakePlayer, not makeMockServerPlayerInLevel: the mock's connection rejects NeoForge's attachment sync
    private static final GameProfile HAULER = new GameProfile(UUID.fromString("a3307000-0000-4000-8000-000000000912"), "cart_haul_test");

    private CartHaulCheck() {}

    static void loadedCartCostsCalories(GameTestHelper helper) {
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
        try {
            shortHauls(helper, cart, player, reserve);
        } finally {
            if (cart.getPulling() != null) cart.setPulling(null);
            cart.discard();
        }
        helper.succeed();
    }

    /** Exercise the hitch and the real position samples, including trips shorter than the 20-tick debit. */
    private static void shortHauls(GameTestHelper helper, AbstractCargoCart cart, ServerPlayer player, CalorieReserve reserve) {
        cart.setItem(0, new ItemStack(Items.STONE, 24));
        CargoHolds.weigh(cart);
        var home = cart.position();
        double start = reserve.calories();
        cart.setPulling(player);
        helper.assertTrue(cart.getPulling() == player, "First hitch refused");
        cart.setPos(home.add(0.6, 0.5, 0.8));
        cart.setPulling(null);
        // One horizontal block with a quarter of the hand cart's 96-stone capacity.
        helper.assertTrue(Math.abs(start - reserve.calories() - 0.125) < 1e-6, "Short haul lost or height billed");

        cart.setPulling(player);
        helper.assertTrue(cart.getPulling() == player, "Second hitch refused");
        cart.setPos(home);
        cart.setItem(0, ItemStack.EMPTY);
        CargoHolds.weigh(cart);
        helper.assertTrue(Math.abs(start - reserve.calories() - 0.25) < 1e-6, "Unloading erased the return trip");
        cart.setPos(home.add(0, 0, 1));
        cart.setItem(0, new ItemStack(Items.STONE, 24));
        CargoHolds.weigh(cart);
        cart.setPulling(null);
        helper.assertTrue(Math.abs(start - reserve.calories() - 0.25) < 1e-6, "A new load charged an empty leg");
    }
}
