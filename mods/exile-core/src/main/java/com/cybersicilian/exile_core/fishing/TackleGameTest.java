package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.skills.Fishing;
import com.cybersicilian.exile_core.skills.FishingPerksGameTest;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Angler branch's tackle ({@link Tackle}): Lure Making's lure (#1151). The wear test needs Tide (-PwithTide). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TackleGameTest {
    private TackleGameTest() {}

    @GameTest(template = "empty")
    public static void aLureClipsOnOnlyWithLureMaking(GameTestHelper h) {
        if (!FishingPerksGameTest.clipRefused(FishingPerksGameTest.angler(h, "no_lure_making"), Tackle.LURE.get())) {
            h.fail("without Lure Making a lure went on the rod"); return;
        }
        if (FishingPerksGameTest.clipRefused(FishingPerksGameTest.angler(h, "lure_making", "fishing.lure_making"), Tackle.LURE.get())) {
            h.fail("Lure Making should let a lure on"); return;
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
