package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.forging.Profile;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

/**
 * #2912's done check, headless: a smith turns the part wheel to the curved small blade, draws it out, and the blade
 * comes off the anvil stamped curved; a sword built from it leans (the curved lean's modifier, and more attack speed
 * than the same sword without it); swapping a straight blade in takes the lean off, and swapping a leaf blade in
 * brings the leaf's. The straight row carries no stamp, and every profile row draws a blade or a plate.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ProfileGameTest {
    private ProfileGameTest() {
    }

    @GameTest(template = "empty")
    public static void aCurvedBladeLeansTheSword(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer smith = FakePlayerFactory.getMinecraft(level);
        smith.getInventory().clearContent();
        long now = level.getGameTime();
        ItemStack iron = new ItemStack(Items.IRON_INGOT, 2);
        ForgeEvents.heat(iron, HeatLevel.HOT.celsius(), 400, now, 0);
        WorkpieceBlockEntity piece = ForgeGameTest.lay(helper, new net.minecraft.core.BlockPos(1, 1, 1),
                Forge.IRON_ANVIL.get().defaultBlockState(), iron, now);
        Item smallBlade = item("tconstruct:small_blade");
        int wheel = ForgeTable.metalFor(piece.piece()).map(m -> ForgeTable.partsFor(m).size()).orElse(0);
        ForgeTable.Part chosen = null;
        for (int turns = 0; turns < wheel && chosen == null; turns++) {
            piece.cycle(smith, now);
            Work work = piece.piece().get(Forge.WORK.get());
            ForgeTable.Part at = work == null ? null : ForgeTable.part(work.part()).orElse(null);
            if (at != null && at.result() == smallBlade && at.profile() == Profile.CURVED) {
                chosen = at;
            }
        }
        if (chosen == null) {
            helper.fail("no curved small blade on the iron wheel of " + wheel);
            return;
        }
        for (ForgeTable.Part p : ForgeTable.partsFor(ForgeTable.metalFor(piece.piece()).orElseThrow())) {
            String path = BuiltInRegistries.ITEM.getKey(p.result()).getPath();
            if (p.profile().leans() && !path.contains("blade") && !path.contains("plate")) {
                helper.fail("a profile row that is no blade or plate: " + p.id());
                return;
            }
        }
        ItemStack blade = ForgeGameTest.forge(helper, smith, piece, now + 1);
        if (blade == null) {
            return;
        }
        Forged forged = blade.get(Forge.FORGED.get());
        if (!blade.is(smallBlade) || forged == null || forged.shape() != Profile.CURVED) {
            helper.fail("expected a small blade stamped curved, got " + blade + " " + forged);
            return;
        }
        if (ForgedTools.profileOf(new ItemStack(smallBlade)) != Profile.STRAIGHT
                || forged.withProfile(Profile.STRAIGHT).profile().isPresent()) {
            helper.fail("a straight blade should carry no profile stamp");
            return;
        }

        IModifiable sword = (IModifiable) item("tconstruct:sword");
        ItemStack built = ToolBuildHandler.buildItemRandomMaterials(sword, level.random);
        ToolStack plain = ToolStack.copyFrom(built);
        ToolStack tool = ToolStack.copyFrom(built);
        ForgedTools.apply(tool, List.of(blade, ItemStack.EMPTY, ItemStack.EMPTY), Optional.empty());
        tool.rebuildStats();
        if (tool.getUpgrades().getLevel(ForgedTools.profileModifier(Profile.CURVED)) != 1) {
            helper.fail("the sword did not take the curved blade's lean: " + tool.getUpgrades());
            return;
        }
        // the lean is data (tinkering/modifiers/profile_curved.json): quicker in the hand. The grade's own modifier
        // leaves attack speed alone, so any gain here is the profile's.
        float before = plain.getStats().get(ToolStats.ATTACK_SPEED);
        float after = tool.getStats().get(ToolStats.ATTACK_SPEED);
        if (!(after > before)) {
            helper.fail("a curved blade should swing quicker: " + before + " -> " + after);
            return;
        }

        // A straight blade swapped in takes the lean off; a leaf blade swapped in brings its own.
        if (!PartGrades.swap(tool, 0, new ItemStack(smallBlade))
                || PartGrades.lean(tool).isPresent()) {
            helper.fail("swapping in a straight blade did not take the lean off: " + tool.getUpgrades());
            return;
        }
        ItemStack leaf = blade.copy();
        leaf.set(Forge.FORGED.get(), forged.withProfile(Profile.LEAF));
        PartGrades.swap(tool, 0, leaf);
        if (!PartGrades.lean(tool).equals(Optional.of(Profile.LEAF))
                || tool.getUpgrades().getLevel(ForgedTools.profileModifier(Profile.CURVED)) != 0) {
            helper.fail("swapping in a leaf blade did not lean the sword by it: " + tool.getUpgrades());
            return;
        }
        for (Profile p : Profile.values()) {
            if (!Smith.canProfile(smith, p)) {
                helper.fail("the basic profiles are open from Smithing 1: " + p);
                return;
            }
        }
        helper.succeed();
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }
}
