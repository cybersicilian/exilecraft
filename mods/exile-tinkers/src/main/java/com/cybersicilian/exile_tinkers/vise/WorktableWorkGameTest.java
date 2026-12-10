package com.cybersicilian.exile_tinkers.vise;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.knapping.KnapTable;
import com.cybersicilian.exile_tinkers.act0.knapping.Medium;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The modifier worktable's work and the part builder's wood and bone parts, by hand (#2560): a pickaxe with Haste
 * clamped in the vise, a wet sponge laid on it and struck, comes out without Haste and the sponge comes back dry; a
 * stick and a bone can be cut into the craftable-material parts the part builder made.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class WorktableWorkGameTest {
    private static final ModifierId HASTE = new ModifierId(ResourceLocation.fromNamespaceAndPath("tconstruct", "haste"));

    private WorktableWorkGameTest() {
    }

    @GameTest(template = "empty")
    public static void aWetSpongeStripsTheNewestModifier(GameTestHelper helper) {
        ServerPlayer smith = FakePlayerFactory.getMinecraft(helper.getLevel());
        smith.getInventory().clearContent();
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Vise.VISE.get());
        ViseBlockEntity vise = (ViseBlockEntity) helper.getBlockEntity(at);
        Item pickaxe = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", "pickaxe"));
        helper.assertTrue(pickaxe instanceof IModifiable, "tconstruct:pickaxe is a Tinkers tool");
        ItemStack pick = ToolBuildHandler.buildItemFromMaterials((IModifiable) pickaxe, new MaterialNBT(List.of(
                wood(), wood(), wood())));
        ToolStack.from(pick).addModifier(HASTE, 1);
        helper.assertTrue(ToolStack.from(pick).getModifierLevel(HASTE) == 1, "the pickaxe has Haste");
        helper.assertTrue(vise.clamp(smith, pick), "the vise clamps a Tinkers pickaxe");
        helper.assertTrue(vise.lay(smith, new ItemStack(Items.WET_SPONGE)), "a wet sponge lays on the clamped pickaxe");
        helper.assertTrue(vise.strike(smith), "the hammer works the sponge in");
        helper.assertTrue(vise.clamped().is(pickaxe), "the pickaxe stays in the jaws");
        helper.assertTrue(ToolStack.from(vise.clamped()).getModifierLevel(HASTE) == 0, "Haste is stripped");
        helper.assertTrue(smith.getInventory().contains(new ItemStack(Items.SPONGE)), "the sponge comes back dry");
        // Asked of the worktable's work alone: since #2559 the vise also runs the station's work, where a stick is
        // wood's repair material and so lays on a wooden pickaxe (#2920).
        helper.assertFalse(WorktableWork.INSTANCE.fits(vise.clamped(), new ItemStack(Items.STICK)),
                "a stick is no worktable input");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sticksAndBonesCutThePartBuildersParts(GameTestHelper helper) {
        List<String> wood = results(KnapTable.patternsFor("tconstruct:wood", Medium.WOOD));
        List<String> bone = results(KnapTable.patternsFor("tconstruct:bone", Medium.BONE));
        for (String part : List.of("tconstruct:tough_handle", "tconstruct:bow_limb", "tconstruct:bow_grip",
                "tconstruct:arrow_shaft", "tconstruct:repair_kit", "tconstruct:shield_core")) {
            helper.assertTrue(wood.contains(part), "a stick can be whittled into " + part + ": " + wood);
            helper.assertTrue(bone.contains(part), "a bone can be carved into " + part + ": " + bone);
        }
        helper.assertTrue(bone.contains("tconstruct:tough_binding"), "a bone can be carved into a tough binding");
        helper.assertTrue(wood.getFirst().equals("tconstruct:tool_handle"), "a laid stick still starts as a tool handle");
        helper.succeed();
    }

    private static MaterialVariant wood() {
        return MaterialVariant.of(MaterialVariantId.parse("tconstruct:wood"));
    }

    private static List<String> results(List<KnapTable.Pattern> patterns) {
        return patterns.stream().map(p -> BuiltInRegistries.ITEM.getKey(p.result()).toString()).toList();
    }
}
