package com.cybersicilian.exile_tinkers.vise;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.compat.irons.IronsArms;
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
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The vise, headless, with Iron's Arms on the runtime ({@code ORG_GRADLE_PROJECT_withGuns=true}; skipped without
 * it): a musket clamped, an
 * Iron's modifier laid on it and struck goes into the gun's own slots; sneak-use takes it back out; a stick is not
 * clamped.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ViseGameTest {
    private ViseGameTest() {
    }

    @GameTest(template = "empty")
    public static void viseSeatsAnIronsModifier(GameTestHelper helper) {
        if (!ModList.get().isLoaded("irons_artifice")) {
            ExileTinkers.LOGGER.info("Vise GameTest skipped: Iron's Arms not on the runtime (ORG_GRADLE_PROJECT_withGuns=true)");
            helper.succeed();
            return;
        }
        ServerPlayer smith = FakePlayerFactory.getMinecraft(helper.getLevel());
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Vise.VISE.get());
        ViseBlockEntity vise = (ViseBlockEntity) helper.getBlockEntity(at);
        if (vise.clamp(smith, new ItemStack(Items.STICK))) {
            helper.fail("the vise clamped a stick");
            return;
        }
        if (!vise.clamp(smith, new ItemStack(item("irons_artifice:musket")))) {
            helper.fail("the vise did not clamp a musket");
            return;
        }
        ItemStack modifier = BuiltInRegistries.ITEM.stream()
                .filter(i -> BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("irons_artifice"))
                .map(ItemStack::new).filter(s -> vise.takes(s)).findFirst().orElse(ItemStack.EMPTY);
        if (modifier.isEmpty() || !vise.lay(smith, modifier.copy())) {
            helper.fail("no Iron's modifier could be laid on the musket");
            return;
        }
        if (!vise.strike(smith) || !vise.laid().isEmpty()) {
            helper.fail("the hammer did not seat " + modifier);
            return;
        }
        List<ItemStack> seated = IronsArms.modifiers(vise.clamped());
        if (seated.size() != 1 || !seated.getFirst().is(modifier.getItem())) {
            helper.fail("expected " + modifier + " in the musket's slots, got " + seated);
            return;
        }
        ItemStack back = vise.takeLast(smith);
        if (!back.is(modifier.getItem()) || !IronsArms.modifiers(vise.clamped()).isEmpty()) {
            helper.fail("sneak-use did not take the modifier back out: " + back);
            return;
        }
        if (!vise.unclamp(smith).is(item("irons_artifice:musket")) || !vise.clamped().isEmpty()) {
            helper.fail("the musket did not come out of the jaws");
            return;
        }
        helper.succeed();
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }
}
