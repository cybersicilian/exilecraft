package com.cybersicilian.exile_tinkers.look;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;

/**
 * Looks ({@link Looks}): a template right-clicked onto Tinkers armor puts its look on, a second click takes it off,
 * another template swaps it, the template is never used up, and nothing that isn't worn armor takes a look.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class LookGameTest {
    private static final ResourceLocation HEAVY = ResourceLocation.fromNamespaceAndPath("immersive_armors", "heavy");
    private static final ResourceLocation DIVINE = ResourceLocation.fromNamespaceAndPath("immersive_armors", "divine");

    private LookGameTest() {
    }

    @GameTest(template = "empty")
    public static void aTemplatePutsTheLookOnAndTakesItOff(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack heavy = Looks.template(HEAVY);
        Slot slot = slotWith(armor(helper, "tconstruct:plate_chestplate"));

        helper.assertTrue(!heavy.overrideStackedOnOther(slot, ClickAction.PRIMARY, player), "a left-click swaps as usual");
        helper.assertTrue(Looks.of(slot.getItem()) == null, "a left-click puts no look on");
        helper.assertTrue(heavy.overrideStackedOnOther(slot, ClickAction.SECONDARY, player), "a right-click is taken");
        helper.assertTrue(HEAVY.equals(Looks.of(slot.getItem())), "the plate wears the heavy look");
        helper.assertTrue(heavy.getCount() == 1 && HEAVY.equals(Looks.of(heavy)), "the template is not used up");

        Looks.template(DIVINE).overrideStackedOnOther(slot, ClickAction.SECONDARY, player);
        helper.assertTrue(DIVINE.equals(Looks.of(slot.getItem())), "another template swaps the look");
        Looks.template(DIVINE).overrideStackedOnOther(slot, ClickAction.SECONDARY, player);
        helper.assertTrue(Looks.of(slot.getItem()) == null, "the same template again takes the look off");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void onlyWornArmorTakesALook(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack heavy = Looks.template(HEAVY);
        for (ItemStack other : new ItemStack[]{new ItemStack(Items.IRON_CHESTPLATE), armor(helper, "tconstruct:pickaxe")}) {
            Slot slot = slotWith(other);
            helper.assertTrue(!heavy.overrideStackedOnOther(slot, ClickAction.SECONDARY, player)
                    && Looks.of(slot.getItem()) == null, other.getItem() + " takes no look");
        }
        helper.assertTrue(Looks.toggle(armor(helper, "tconstruct:plate_boots"), HEAVY), "plate boots take a look");
        helper.succeed();
    }

    private static Slot slotWith(ItemStack stack) {
        SimpleContainer container = new SimpleContainer(1);
        container.setItem(0, stack);
        return new Slot(container, 0, 0, 0);
    }

    private static ItemStack armor(GameTestHelper helper, String id) {
        return ToolBuildHandler.buildItemRandomMaterials(
                (IModifiable) BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), helper.getLevel().random);
    }
}
