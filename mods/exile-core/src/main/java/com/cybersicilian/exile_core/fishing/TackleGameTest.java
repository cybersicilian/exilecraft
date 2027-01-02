package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ask.ErrandPrizes;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.skills.Fishing;
import com.cybersicilian.exile_core.skills.FishingPerksGameTest;
import java.util.List;
import java.util.Set;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Angler branch's nodes: Fly Casting's aim and target ({@link FlyCasting}, #1150), Lure Making's lure
 * ({@link Tackle}, #1151). The lure's wear test needs Tide (-PwithTide).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TackleGameTest {
    private TackleGameTest() {}

    @GameTest(template = "empty")
    public static void firstErrandsGiveOnlyOpenTackle(GameTestHelper h) {
        ServerPlayer player = FishingPerksGameTest.angler(h, "first_tackle");
        h.assertTrue(Acts.of(player) == 0, "a fresh angler must start at Landfall");
        var allowed = Set.of("exile_core:dough_ball", "exile_core:cut_bait", "tide:fishing_line", "tide:copper_line");
        for (int i = 0; i < 24; i++) {
            var gifts = ErrandPrizes.roll(player, List.of("errands:fished_for_town", "errands:anglers_due",
                    "errands:anglers_due"));
            h.assertTrue(gifts.size() == 3, "one basic and two fine rolls, once per table");
            for (var gift : gifts)
                h.assertTrue(allowed.contains(BuiltInRegistries.ITEM.getKey(gift.getItem()).toString()),
                        "out-of-act first catch reward " + gift);
        }
        h.succeed();
    }

    /** Fly Casting aims at the water looked at; without the node Tide casts as it always has. */
    @GameTest(template = "empty")
    public static void flyCastingAimsAtTheWaterInSight(GameTestHelper h) {
        BlockPos pool = new BlockPos(1, 1, 3);
        com.cybersicilian.exile_core.gametest.Arena.open(h, new BlockPos(1, 1, 1), new BlockPos(1, 2, 1));   // the angler stands on the barrier wall
        h.setBlock(pool, Blocks.WATER);
        ServerPlayer caster = FishingPerksGameTest.angler(h, "fly_casting", FlyCasting.NODE);
        Vec3 water = h.absoluteVec(Vec3.atCenterOf(pool));
        caster.lookAt(EntityAnchorArgument.Anchor.EYES, water);
        Vec3 aim = FlyCasting.aim(caster);
        if (aim == null || aim.distanceTo(water) > 1.0) {
            net.minecraft.core.BlockPos eye = net.minecraft.core.BlockPos.containing(caster.getEyePosition());
            h.fail("Fly Casting should aim at the pool, got " + aim + " from eye " + caster.getEyePosition() + " in "
                    + h.getLevel().getBlockState(eye) + " / " + h.getLevel().getFluidState(eye));
            return;
        }
        ServerPlayer plain = FishingPerksGameTest.angler(h, "no_fly_casting");
        plain.lookAt(EntityAnchorArgument.Anchor.EYES, water);
        h.assertTrue(FlyCasting.aim(plain) == null, "an ordinary standing cast keeps its arc");
        plain.setShiftKeyDown(true);
        var braced = FlyCasting.aim(plain);
        h.assertTrue(braced != null && braced.distanceTo(water) <= 1.0, "crouch to aim at the same water");
        h.succeed();
    }

    /** Fly Casting makes the species held in hand likelier, and only it. */
    @GameTest(template = "empty")
    public static void flyCastingTargetsTheFishInHand(GameTestHelper h) {
        ServerPlayer caster = FishingPerksGameTest.angler(h, "fly_target", FlyCasting.NODE);
        caster.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SALMON));
        if (FlyCasting.weight(caster, Items.SALMON) != FlyCasting.TARGET_WEIGHT) { h.fail("the salmon in hand should be targeted"); return; }
        if (FlyCasting.weight(caster, Items.COD) != 1) { h.fail("a fish not in hand keeps its weight"); return; }
        ServerPlayer plain = FishingPerksGameTest.angler(h, "no_fly_target");
        plain.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SALMON));
        h.assertTrue(FlyCasting.weight(plain, Items.SALMON) == 1, "regular cast");
        plain.setShiftKeyDown(true);
        h.assertTrue(FlyCasting.weight(plain, Items.SALMON) == FlyCasting.TARGET_WEIGHT, "target by hand");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aFirstLureFitsTheBaitSlot(GameTestHelper h) {
        if (FishingPerksGameTest.clipRefused(FishingPerksGameTest.angler(h, "no_lure_making"), Tackle.LURE.get())) {
            h.fail("the first lure was refused"); return;
        }
        if (FishingPerksGameTest.clipRefused(FishingPerksGameTest.angler(h, "lure_making", "fishing.lure_making"), Tackle.LURE.get())) {
            h.fail("Lure Making should let a lure on"); return;
        }
        if (ModList.get().isLoaded(Fishing.TIDE)) {
            var p = FishingPerksGameTest.angler(h, "first_tie");
            var rod = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Fishing.TIDE, "stone_fishing_rod")));
            var slot = p.inventoryMenu.getSlot(9);
            slot.set(rod);
            var lure = new ItemStack(Tackle.LURE.get());
            h.assertTrue(rod.overrideOtherStackedOnMe(lure, slot, net.minecraft.world.inventory.ClickAction.SECONDARY,
                    p, net.minecraft.world.entity.SlotAccess.NULL) && lure.isEmpty(), "Tide accepted the lure");
        }
        h.succeed();
    }

    /** Tide's fork wears a lure in the bait slot by one per fish and drops it when worn out (FORK.md, change 8). */
    @GameTest(template = "empty")
    public static void aLureWearsInsteadOfBeingEaten(GameTestHelper h) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded(Fishing.TIDE)) { h.succeed(); return; } // skipped without Tide
        ItemStack lure = new ItemStack(Tackle.LURE.get());
        lure.setDamageValue(Tackle.LURE_WEAR - 2);
        List<ItemStack> after = consume(List.of(lure));
        if (after.size() != 1 || after.get(0).getDamageValue() != Tackle.LURE_WEAR - 1) {
            h.fail("a lure should wear by one, not be used up: " + after); return;
        }
        if (!consume(after).isEmpty()) { h.fail("a worn-out lure should come off the rod"); return; }
        h.succeed();
    }

    /** Runs Tide's bait use after a catch ({@code BaitContents.Mutable.shrinkAll}) on {@code bait}, by reflection. */
    @SuppressWarnings("unchecked")
    static List<ItemStack> consume(List<ItemStack> bait) throws ReflectiveOperationException {
        Class<?> contents = Class.forName("com.li64.tide.data.rods.BaitContents");
        Class<?> mutable = Class.forName("com.li64.tide.data.rods.BaitContents$Mutable");
        Object m = mutable.getConstructor(contents).newInstance(contents.getConstructor(List.class)
                .newInstance(bait.stream().map(ItemStack::copy).toList()));
        mutable.getMethod("shrinkAll").invoke(m);
        Object done = mutable.getMethod("toImmutable").invoke(m);
        return (List<ItemStack>) contents.getMethod("items").invoke(done);
    }
}
