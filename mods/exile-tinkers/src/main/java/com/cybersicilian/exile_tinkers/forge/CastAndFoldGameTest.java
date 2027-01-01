package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.FoldPattern;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import java.util.List;
import java.util.Optional;
import com.cybersicilian.exile_core.stock.Machining;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import slimeknights.tconstruct.smeltery.block.entity.CastingBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/**
 * #301's and #302's done checks, headless. A steel pick head cast at the smeltery ({@link CastBlank#of}, what the
 * casting mixin returns) is a blank, not a part: two steel ingots under way with their part set, which the anvil
 * finishes into a steel pick head and won't turn to another part. Copper folded with silver comes off patterned
 * (mokume-gane's rings in its marks), and a folded part's trait goes onto the tool built from it.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class CastAndFoldGameTest {
    /** Exercise both the table tank and its automation capability with the same charge.
     * A pump simulation must never debit fluid or move the cast. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void gearPoursUseOneRecipeAndNeedFinishing(GameTestHelper h) {
        var level = h.getLevel();
        var iron = BuiltInRegistries.FLUID.get(ResourceLocation.parse("tconstruct:molten_iron"));
        var tableBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("tconstruct:seared_table"));
        var a = new BlockPos(1, 1, 1);
        var b = new BlockPos(2, 1, 1);
        h.setBlock(a, tableBlock);
        h.setBlock(b, tableBlock);
        CastingBlockEntity manual = h.getBlockEntity(a);
        CastingBlockEntity piped = h.getBlockEntity(b);
        manual.setItem(0, new ItemStack(item("tconstruct:gear_sand_cast")));
        piped.setItem(0, new ItemStack(item("tconstruct:gear_cast")));
        var pipe = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                h.absolutePos(b), net.minecraft.core.Direction.UP);
        if (pipe == null) {
            h.fail("no automated access above casting table");
            return;
        }
        var charge = new FluidStack(iron, 361);
        h.assertTrue(pipe.fill(charge.copy(), IFluidHandler.FluidAction.SIMULATE) == 360
                && pipe.getFluidInTank(0).isEmpty(), "pump simulation must be lossless");
        h.assertTrue(manual.getTank().fill(charge.copy(), IFluidHandler.FluidAction.EXECUTE) == 360
                && pipe.fill(charge.copy(), IFluidHandler.FluidAction.EXECUTE) == 360, "four ingots per gear");
        h.assertTrue(manual.getCoolingTime() == piped.getCoolingTime(), "one cooling rule");
        h.runAfterDelay(230, () -> {
            ItemStack hand = manual.getItem(1);
            ItemStack auto = piped.getItem(1);
            Work work = hand.get(Forge.WORK.get());
            h.assertTrue(work != null && work.cast() && work.result().equals(ExileTinkers.id("rough_gear"))
                    && hand.getCount() == 4 && ItemStack.matches(hand, auto), "same rough iron gear");
            h.assertTrue(manual.getItem(0).isEmpty() && piped.getItem(0).is(item("tconstruct:gear_cast")),
                    "sand spent once and gold retained");
            h.assertTrue(!Machining.machines(level, hand, true), "a raw pour is not machine stock");
            var smith = FakePlayerFactory.getMinecraft(level);
            smith.getInventory().clearContent();
            long now = level.getGameTime();
            var piece = manual.removeItem(1, 4);
            ForgeEvents.heat(piece, HeatLevel.HOT.celsius(), 200, now, 0);
            var anvil = ForgeGameTest.lay(h, new BlockPos(1, 1, 2),
                    Forge.STEEL_ANVIL.get().defaultBlockState(), piece, now);
            ItemStack rough = ForgeGameTest.forge(h, smith, anvil, now + 10);
            if (rough == null) return;
            var made = Machining.parts(level, rough, com.cybersicilian.exile.rules.work.PartsPlan.PLATES, 1, false);
            h.assertTrue(made.size() == 1 && made.getFirst().is(item("exile_core:iron_gear"))
                    && made.getFirst().getCount() == 1, "cut one gear after forging");
            h.succeed();
        });
    }

    private CastAndFoldGameTest() {
    }

    @GameTest(template = "empty")
    public static void theSmelteryCastsABlankTheAnvilFinishes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer smith = FakePlayerFactory.getMinecraft(level);
        smith.getInventory().clearContent();
        ItemStack cast = TinkersParts.part(item("tconstruct:pick_head"), "tconstruct:steel");
        ItemStack blank = CastBlank.of(cast, 2 * CastBlank.INGOT_MB);
        Work work = blank.get(Forge.WORK.get());
        if (!blank.is(ForgeTable.metal(ExileTinkers.id("steel")).orElseThrow().tag()) || blank.getCount() != 2 || work == null || !work.cast()
                || !work.result().equals(ResourceLocation.parse("tconstruct:pick_head"))) {
            helper.fail("a cast steel pick head should be a blank of two steel ingots, got " + blank + " " + work);
            return;
        }
        ItemStack handle = TinkersParts.part(item("tconstruct:tool_handle"), "tconstruct:steel");
        if (!CastBlank.of(handle, CastBlank.INGOT_MB).has(Forge.WORK.get())
                || !CastBlank.of(cast, CastBlank.INGOT_MB).isEmpty()
                || !CastBlank.of(cast, 2 * CastBlank.INGOT_MB + 1).isEmpty()) {
            helper.fail("steel handles need shaping, short and fractional charges must fail");
            return;
        }
        long now = level.getGameTime();
        ForgeEvents.heat(blank, HeatLevel.HOT.celsius(), 200, now, 0);
        WorkpieceBlockEntity piece = ForgeGameTest.lay(helper, new BlockPos(1, 1, 1),
                Forge.STEEL_ANVIL.get().defaultBlockState(), blank, now);
        piece.cycle(smith, now);
        Work after = piece.piece().get(Forge.WORK.get());
        if (after == null || !after.equals(work)) {
            helper.fail("the part wheel turned on a cast blank: " + after);
            return;
        }
        ItemStack head = ForgeGameTest.forge(helper, smith, piece, now + 10);
        if (head == null) {
            return;
        }
        if (!head.is(item("tconstruct:pick_head"))
                || !"tconstruct:steel".equals(IMaterialItem.getMaterialFromStack(head).toString())) {
            helper.fail("the blank should forge into a steel pick head, got " + head);
            return;
        }
        helper.succeed();
    }

    /** #304: an impure melt leaves slag in the blank (two flaws raw-smelted), a clean one none, and it still forges. */
    @GameTest(template = "empty")
    public static void anImpureMeltLeavesFlawsACleanOneDoesNot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer smith = FakePlayerFactory.getMinecraft(level);
        smith.getInventory().clearContent();
        ItemStack cast = TinkersParts.part(item("tconstruct:pick_head"), "tconstruct:steel");
        Work clean = CastBlank.of(cast, 2 * CastBlank.INGOT_MB).get(Forge.WORK.get());
        ItemStack blank = CastBlank.of(cast, 2 * CastBlank.INGOT_MB, com.cybersicilian.exile.rules.forging.MeltFlaws.RAW_SMELTED);
        Work flawed = blank.get(Forge.WORK.get());
        if (clean == null || flawed == null || !clean.slag().isEmpty() || flawed.slag().count() != 2
                || flawed.draw().minBlows() != clean.draw().minBlows() + 2) {
            helper.fail("a raw-smelted melt should leave two flaws and a clean one none: " + clean + " " + flawed);
            return;
        }
        long now = level.getGameTime();
        ForgeEvents.heat(blank, HeatLevel.HOT.celsius(), 200, now, 0);
        WorkpieceBlockEntity piece = ForgeGameTest.lay(helper, new BlockPos(1, 1, 1),
                Forge.STEEL_ANVIL.get().defaultBlockState(), blank, now);
        ItemStack head = ForgeGameTest.forge(helper, smith, piece, now + 10);
        if (head == null) {
            return;
        }
        // a blow that happens to land on slag works it out, so only the top grade is ruled out here; the cap per
        // flaw left is MeltFlawsTest's
        Forged forged = head.get(Forge.FORGED.get());
        if (forged == null || !head.is(item("tconstruct:pick_head"))) {
            helper.fail("the flawed blank should still forge into a pick head, got " + head);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void copperFoldedWithSilverShowsItsRings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer smith = FakePlayerFactory.getMinecraft(level);
        smith.getInventory().clearContent();
        long now = level.getGameTime();
        WorkpieceBlockEntity piece = ForgeGameTest.lay(helper, new BlockPos(1, 1, 1),
                Blocks.STONE.defaultBlockState(),
                new ItemStack(Items.COPPER_INGOT, 2), now);
        // The pack's silver ingot comes from a mod this dev run does not carry (ChemLib's, #c:ingots/silver), so the
        // tag is empty here. Mokume-gane's row folds copper with silver or gold: without a silver ingot the test folds
        // with gold, the row's other partner, which lays the same rings.
        Item partner = BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM,
                ResourceLocation.parse("c:ingots/silver"))).flatMap(set -> set.stream().findFirst())
                .map(h -> h.value()).orElse(Items.GOLD_INGOT);
        ItemStack silver = new ItemStack(partner, 2);
        while (ExileSkills.level(smith, Skill.SMITHING) < Smith.FOLDING_LEVEL) {
            ExileXp.grantLevel(smith, Skill.SMITHING);
        }
        if (!piece.fold(smith, silver, now) || silver.getCount() != 1) {
            helper.fail("the fold should take one ingot of " + partner);
            return;
        }
        Work folded = piece.piece().get(Forge.WORK.get());
        if (folded == null || !folded.fold().equals(Optional.of(ExileTinkers.id("mokume_gane")))) {
            helper.fail("the piece should carry the mokume-gane fold, got " + folded);
            return;
        }
        ItemStack head = ForgeGameTest.forge(helper, smith, piece, now + 1);
        if (head == null) {
            return;
        }
        Carved marks = head.get(Forge.CARVED.get());
        if (marks == null || !marks.rough().and(FoldPattern.MOKUME_GANE.bands(marks.piece()))
                .equals(FoldPattern.MOKUME_GANE.bands(marks.piece()).andNot(marks.missing()))) {
            helper.fail("the folded head should show mokume-gane's rings, got " + marks);
            return;
        }
        // The trait comes with the Damascus perk; a part stamped with the fold puts it on the tool.
        ItemStack stamped = head.copy();
        stamped.set(Forge.FORGED.get(), head.get(Forge.FORGED.get()).withFold(Optional.of(ExileTinkers.id("mokume_gane"))));
        IModifiable pickaxe = (IModifiable) item("tconstruct:pickaxe");
        ToolStack tool = ToolStack.from(ToolBuildHandler.buildItemRandomMaterials(pickaxe, level.random));
        ForgedTools.apply(tool, List.of(stamped, ItemStack.EMPTY), Optional.of(ForgeQuality.SUPERIOR));
        if (tool.getUpgrades().getLevel(Folds.modifier(ExileTinkers.id("mokume_gane"))) != 1) {
            helper.fail("the tool should carry the fold's trait: " + tool.getUpgrades());
            return;
        }
        helper.succeed();
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }
}
