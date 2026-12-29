package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.compat.cif.TrapWater;
import com.cybersicilian.exile_core.skills.Fishing;
import com.cybersicilian.exile_core.skills.FishingPerksGameTest;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Night Lines (#1152): a rod set in a holder over water, and one night's haul. The haul test needs Tide (-PwithTide). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class NightLinesGameTest {
    private NightLinesGameTest() {}

    /** A rod goes into a holder only with water in front of it, and comes back out empty-handed. */
    @GameTest(template = "empty")
    public static void aRodHolderSetsALineOverWater(GameTestHelper h) {
        BlockPos holder = new BlockPos(1, 1, 2);
        BlockState state = Tackle.ROD_HOLDER.get().defaultBlockState().setValue(RodHolderBlock.FACING, Direction.NORTH);
        h.setBlock(holder, state);
        ServerPlayer p = FishingPerksGameTest.angler(h, "night_lines_set", NightLines.NODE);
        if (setRod(h, p, holder) || !rodIn(h, holder).isEmpty()) { h.fail("a line went in with no water in front"); return; }
        h.setBlock(holder.north(), Blocks.WATER);
        setRod(h, p, holder);
        if (rodIn(h, holder).isEmpty() || !h.getBlockState(holder).getValue(RodHolderBlock.HAS_ROD)) { h.fail("the rod should be set over water"); return; }
        h.getBlockState(holder).useWithoutItem(h.getLevel(), p, hit(h, holder));
        if (!rodIn(h, holder).isEmpty() || p.getInventory().countItem(Items.FISHING_ROD) != 1) { h.fail("empty-handed use should take the rod back"); return; }
        h.succeed();
    }

    /** With Tide: a baited line hauls a fish for an angler with the node, using bait, wearing the rod, thinning the stock. */
    @GameTest(template = "empty")
    public static void aBaitedLineHaulsOneFish(GameTestHelper h) throws ReflectiveOperationException {
        BlockPos water = new BlockPos(1, 1, 1);
        h.setBlock(water, Blocks.WATER);
        BlockPos at = h.absolutePos(water);
        // The pool is underground. Both anglers must qualify for cave fish, differing only by the perk.
        ServerPlayer control = FishingPerksGameTest.angler(h, "no_night_lines");
        ExileXp.of(control).progress().restoreXp(Skill.FISHING, XpCurve.xpForLevel(65));
        if (!NightLines.haul(h.getLevel(), at, control, baitedRod()).isEmpty()) {
            h.fail("without Night Lines a line catches nothing"); return;
        }
        if (!ModList.get().isLoaded(Fishing.TIDE)) { h.succeed(); return; } // the haul is Tide's roll
        ServerPlayer setter = FishingPerksGameTest.angler(h, "night_lines", NightLines.NODE);
        ExileXp.of(setter).progress().restoreXp(Skill.FISHING, XpCurve.xpForLevel(65));
        ItemStack rod = baitedRod();
        int stock = TrapWater.stock(h.getLevel(), at);
        List<ItemStack> haul = NightLines.haul(h.getLevel(), at, setter, rod);
        if (haul.isEmpty()) { h.fail("a baited line over water should haul a fish"); return; }
        if (rod.getDamageValue() != 1) { h.fail("the haul should wear the rod by one"); return; }
        if (TrapWater.stock(h.getLevel(), at) != stock - 1) { h.fail("the haul should take one fish from the trap stock"); return; }
        // A bee is ordinary live bait with no keep chance. Its test net is a piece of string.
        ItemStack live = CritterBaitGameTest.rod(List.of(CritterBaitGameTest.netted("minecraft:bee")));
        int before = setter.getInventory().countItem(Items.STRING);
        List<ItemStack> basket = NightLines.haul(h.getLevel(), at, setter, live);
        h.assertTrue(basket.size() == 2 && basket.getLast().is(Items.STRING), "the holder gets the catch and its net");
        h.assertTrue(setter.getInventory().countItem(Items.STRING) == before, "no remote delivery to the setter");
        h.assertTrue(NightLines.haul(h.getLevel(), at, setter, live).isEmpty(), "spent bait cannot catch twice");
        h.assertTrue(TrapWater.stock(h.getLevel(), at) == stock - 2, "one stock debit per fish, none for a net");
        h.succeed();
    }

    /** A vanilla rod with one Tide bait on it (Tide's bait component, built by reflection), or a bare rod without Tide. */
    @SuppressWarnings("unchecked")
    static ItemStack baitedRod() throws ReflectiveOperationException {
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        DataComponentType<Object> type = (DataComponentType<Object>) BuiltInRegistries.DATA_COMPONENT_TYPE
                .get(ResourceLocation.fromNamespaceAndPath(Fishing.TIDE, "bait_contents"));
        if (type == null) return rod;
        ItemStack bait = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Fishing.TIDE, "bait")), 4);
        rod.set(type, Class.forName("com.li64.tide.data.rods.BaitContents").getConstructor(List.class).newInstance(List.of(bait)));
        return rod;
    }

    private static boolean setRod(GameTestHelper h, ServerPlayer p, BlockPos holder) {
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FISHING_ROD));
        h.getBlockState(holder).useItemOn(p.getMainHandItem(), h.getLevel(), p, InteractionHand.MAIN_HAND, hit(h, holder));
        return p.getMainHandItem().isEmpty();
    }

    private static ItemStack rodIn(GameTestHelper h, BlockPos holder) {
        return h.getLevel().getBlockEntity(h.absolutePos(holder)) instanceof RodHolderBlockEntity be ? be.rod() : ItemStack.EMPTY;
    }

    private static BlockHitResult hit(GameTestHelper h, BlockPos holder) {
        BlockPos abs = h.absolutePos(holder);
        return new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
    }
}
