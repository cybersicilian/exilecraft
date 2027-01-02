package com.cybersicilian.exile_core.compat.cif;

import com.cybersicilian.exile.rules.FishingRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import plus.dragons.createintegratedfarming.common.fishing.net.FishingNetContext;

/**
 * The Netter nodes on Create: Integrated Farming's net (#1062), against the real mod (run with
 * {@code -PwithIntegratedFarming}). Registered by {@link FishTraps#init} only when CIF is loaded (no
 * {@code @GameTestHolder}, as {@code TreeTonicsGameTest}).
 */
@PrefixGameTestTemplate(false)
public final class FishTrapsGameTest {
    private FishTrapsGameTest() {}

    private static ServerPlayer angler(GameTestHelper h, String name, String... perks) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        for (String perk : perks) ExileXp.of(p).progress().restorePerk(perk);
        Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
        p.moveTo(at.x, at.y, at.z);
        return p;
    }

    /** True when the perk gate refuses {@code p} placing the net in hand on the block at {@code at}. */
    private static boolean placeRefused(GameTestHelper h, ServerPlayer p, BlockPos at) {
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(FishTraps.NET)));
        BlockPos abs = h.absolutePos(at);
        PlayerInteractEvent.RightClickBlock e = new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, abs,
                new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
        NeoForge.EVENT_BUS.post(e);
        return e.getUseItem() == TriState.FALSE;
    }

    /** A first angler can place a net. */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_fish_traps")
    public static void bothAnglersPlaceANet(GameTestHelper h) {
        BlockPos floor = new BlockPos(1, 0, 1);
        if (placeRefused(h, angler(h, "no_cast_net"), floor)) { h.fail("first placement refused"); return; }
        if (placeRefused(h, angler(h, "cast_net", "fishing.cast_net"), floor)) { h.fail("Cast Net should place the net"); return; }
        h.succeed();
    }

    /** A crouched placement and an assisted one both record the setter. */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_fish_traps")
    public static void tieANetByHandOrWithFishTraps(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
        if (FishTraps.set(h.getLevel(), at, angler(h, "netter_15", "fishing.cast_net"))) { h.fail("Cast Net alone sets no trap"); return; }
        if (FishTraps.takeSetter(h.getLevel(), at).isPresent()) { h.fail("no trap was set, so none should be remembered"); return; }
        ServerPlayer first = angler(h, "tie_by_hand");
        first.setShiftKeyDown(true);
        h.assertTrue(FishTraps.set(h.getLevel(), at, first), "crouching ties a trap");
        h.assertTrue(FishTraps.takeSetter(h.getLevel(), at).equals(Optional.of(Characters.id(first))), "first setter recorded");
        ServerPlayer trapper = angler(h, "netter_65", "fishing.cast_net", FishTraps.FISH_TRAPS);
        if (!FishTraps.set(h.getLevel(), at, trapper)) { h.fail("Fish Traps should make the net a trap"); return; }
        FishTraps.set(h.getLevel(), at, angler(h, "net_replaced", "fishing.cast_net"));
        if (FishTraps.takeSetter(h.getLevel(), at).isPresent()) { h.fail("replacement inherited the trap"); return; }
        FishTraps.set(h.getLevel(), at, trapper);
        if (!FishTraps.takeSetter(h.getLevel(), at).equals(Optional.of(Characters.id(trapper)))) {
            h.fail("the trap should remember who set it"); return;
        }
        if (FishTraps.takeSetter(h.getLevel(), at).isPresent()) { h.fail("a taken trap mark is gone from the world"); return; }
        h.succeed();
    }

    /** A trap fishes only in water, and the chunk's stock runs out after {@code TRAP_STOCK} fish. */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_fish_traps")
    public static void trapsThinTheLocalStock(GameTestHelper h) {
        BlockPos pool = new BlockPos(1, 1, 1);
        h.setBlock(pool, Blocks.WATER);
        BlockPos water = h.absolutePos(pool);
        FishingNetContext net = new FishingNetContext(h.getLevel(), new ItemStack(Items.FISHING_ROD));
        int full = FishTraps.stock(h.getLevel(), water);
        if (full != FishingRules.TRAP_STOCK) { h.fail("a fresh chunk holds " + FishingRules.TRAP_STOCK + " fish for traps, not " + full); return; }
        if (!FishTraps.haul(h.getLevel(), water.above(), net).isEmpty() || FishTraps.stock(h.getLevel(), water) != full) {
            h.fail("a trap out of the water catches nothing and takes no stock"); return;
        }
        List<ItemStack> bycatch = List.of(new ItemStack(Items.DIAMOND), new ItemStack(Items.PUFFERFISH),
                new ItemStack(Items.NAUTILUS_SHELL), new ItemStack(Items.TROPICAL_FISH));
        if (!FishTraps.provision(h.getLevel(), water, bycatch).isEmpty() || FishTraps.stock(h.getLevel(), water) != full) {
            h.fail("bycatch landed or depleted the stock"); return;
        }
        var expected = BuiltInRegistries.ITEM.getOptional(FishTraps.SLICE).orElse(Items.COD);
        var bulk = List.of(new ItemStack(Items.COD, 16), new ItemStack(Items.SALMON));
        for (int i = 0; i < full; i++) {
            var food = FishTraps.provision(h.getLevel(), water, bulk);
            if (food.size() != 1 || !ItemStack.matches(food.getFirst(), new ItemStack(expected))
                    || FishTraps.stock(h.getLevel(), water) != full - i - 1) {
                h.fail("a pull must land one plain portion against one fish"); return;
            }
        }
        if (!FishTraps.provision(h.getLevel(), water, bulk).isEmpty()) { h.fail("stock limit bypassed"); return; }
        if (!FishTraps.haul(h.getLevel(), water, net).isEmpty()) { h.fail("an emptied chunk's trap still caught"); return; }
        h.succeed();
    }
}
