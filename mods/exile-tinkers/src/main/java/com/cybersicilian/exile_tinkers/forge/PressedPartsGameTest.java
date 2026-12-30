package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.forging.Temper;
import com.cybersicilian.exile_core.compat.PressWork;
import com.cybersicilian.exile_core.recipes.Patterns;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #303's done check, headless (Create's press itself is only on the runtime with {@code -PwithGuns}, so this asks the
 * press line's handler what Create's press asks it, {@link PressedParts#press}): a hot steel pick-head blank is
 * refused by the press of a character who has not forged one by hand, pressed into a Plain steel pick head once they
 * have, refused cold, and a novice's forge-oil quench lifts the pressed part to Fine and bronze, never further.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class PressedPartsGameTest {
    private PressedPartsGameTest() {
    }

    @GameTest(template = "empty")
    public static void aPressMakesOnlyPartsItsOwnerForgedByHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        UUID owner = UUID.randomUUID();
        ForgeTable.Metal steel = ForgeTable.metal(ExileTinkers.id("steel")).orElseThrow();
        ItemStack blank = CastBlank.of(TinkersParts.part(
                BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:pick_head")), "tconstruct:steel"),
                3 * CastBlank.INGOT_MB);
        Work work = blank.get(Forge.WORK.get());
        ForgeTable.Part head = work == null ? null : ForgeTable.part(work.part()).orElse(null);
        if (head == null) {
            helper.fail("a cast steel pick head should be a blank with its part set, got " + blank);
            return;
        }
        long now = level.getGameTime();
        ItemStack cold = blank.copy();
        ForgeEvents.heat(blank, HeatLevel.HOT.celsius(), 200, now, 0);

        PressWork.Outcome unknown = PressedParts.press(level, at, owner, blank, false);
        if (unknown == null || unknown.pressed()) {
            helper.fail("a press whose owner never forged a steel pick head should refuse the blank, got " + unknown);
            return;
        }
        var cells = java.util.stream.IntStream.range(0, head.ingots()).mapToObj(i -> blank.copyWithCount(1)).toList();
        var grid = net.minecraft.world.item.crafting.CraftingInput.of(cells.size(), 1, cells);
        helper.assertTrue(PressedParts.machinePart(level, at, owner, grid) == null, "unknown pattern in crafter");
        Patterns.learn(level.getServer(), owner, PressedParts.pattern(head, steel));
        var fine = PressedParts.machinePart(level, at, owner, grid);
        helper.assertTrue(fine != null && fine.is(head.result()) && fine.get(Forge.FORGED.get()).quality() == ForgeQuality.FINE,
                "Tolerances did not make a Fine part");
        var shortGrid = net.minecraft.world.item.crafting.CraftingInput.of(cells.size() - 1, 1, cells.subList(1, cells.size()));
        helper.assertTrue(PressedParts.machinePart(level, at, owner, shortGrid) == null, "unfinished blank made a part");
        if (!steel.coldWork()) {
            PressWork.Outcome chilled = PressedParts.press(level, at, owner, cold, false);
            if (chilled == null || chilled.pressed()) {
                helper.fail("a cold steel blank should not press, got " + chilled);
                return;
            }
        }
        PressWork.Outcome known = PressedParts.press(level, at, owner, blank, false);
        if (known == null || !known.pressed() || known.made().isEmpty()) {
            helper.fail("the press should make the part its owner forged by hand, got " + known);
            return;
        }
        List<ItemStack> made = known.made();
        ItemStack part = made.get(0);
        Forged stamp = part.get(Forge.FORGED.get());
        if (!part.is(head.result()) || stamp == null || stamp.quality() != ForgeQuality.PLAIN
                || stamp.craft() != Craft.PRESSED || stamp.temper().orElse(null) != Temper.SOFT) {
            helper.fail("a pressed steel pick head should be Plain, pressed and soft, got " + part + " " + stamp);
            return;
        }
        int back = made.stream().skip(1).mapToInt(ItemStack::getCount).sum();
        if (back != blank.getCount() - head.ingots()) {
            helper.fail("the ingots the part does not use should come back: " + back + " of " + blank.getCount());
            return;
        }
        // forge oil as its data has it (quench/forge_oil.json), with one grade more than it gives, to test the ceiling
        ForgeTable.Quench oil = new ForgeTable.Quench(ExileTinkers.id("forge_oil"), null, List.of(), 0.0, 2);
        PressedParts.quench(part, steel, oil, HeatLevel.HOT.celsius());
        Forged quenched = part.get(Forge.FORGED.get());
        if (quenched == null || quenched.quality() != ForgeQuality.FINE || quenched.temper().orElse(null) != Temper.BRONZE) {
            helper.fail("a forge-oil quench by machine should give Fine and bronze, no more, got " + quenched);
            return;
        }
        helper.succeed();
    }
}
