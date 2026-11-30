package com.cybersicilian.exile_core.compat.enderio;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.conduits.ConduitUtility;
import com.enderio.enderio.api.conduits.bundle.AddConduitResult;
import com.enderio.enderio.api.conduits.bundle.ConduitBundle;
import com.enderio.enderio.content.paint.BlockPaintData;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.block.Blocks;

/** The bodies of {@link EnergyWireGameTest}; only loaded when Ender IO is. */
final class EnergyWireChecks {
    private static final BlockPos SPOT = new BlockPos(1, 2, 1);

    private EnergyWireChecks() {}

    private static Holder<Conduit<?, ?>> wire(GameTestHelper helper, WireColour colour) {
        return EnergyWires.conduit(helper.getLevel().registryAccess(), colour);
    }

    static void fourColoursShareOneTile(GameTestHelper helper) {
        helper.setBlock(SPOT, EIOBlocks.CONDUIT_BUNDLE.get());
        if (!(helper.getBlockEntity(SPOT) instanceof ConduitBundle bundle)) {
            helper.fail("No conduit bundle at the test spot");
            return;
        }
        for (WireColour colour : WireColour.values()) {
            AddConduitResult r = bundle.addConduit(wire(helper, colour), null, null);
            if (!(r instanceof AddConduitResult.Insert)) helper.fail(colour + " wire was not added: " + r);
        }
        if (bundle.getConduits().size() != 4) helper.fail("Bundle holds " + bundle.getConduits().size() + " wires, not 4");
        if (bundle.canAddConduit(wire(helper, WireColour.RED))) helper.fail("A second red wire fits in the tile");
        helper.succeed();
    }

    static void coloursNeverJoin(GameTestHelper helper) {
        List<Holder<Conduit<?, ?>>> wires = List.of(WireColour.values()).stream().map(c -> wire(helper, c)).toList();
        for (int i = 0; i < wires.size(); i++) {
            for (int j = 0; j < wires.size(); j++) {
                boolean joins = ConduitUtility.canConnectConduits(wires.get(i), wires.get(j));
                if (joins != (i == j)) helper.fail(wires.get(i).getRegisteredName() + " joins " + wires.get(j).getRegisteredName() + ": " + joins);
            }
        }
        helper.succeed();
    }

    static void facadeTakesABlocksLook(GameTestHelper helper) {
        var recipe = new FacadePaintRecipe(CraftingBookCategory.MISC);
        var input = CraftingInput.of(2, 1, List.of(new ItemStack(EIOItems.CONDUIT_FACADE.get()), new ItemStack(Items.STONE_BRICKS)));
        if (!recipe.matches(input, helper.getLevel())) helper.fail("Facade and stone bricks do not match");
        ItemStack out = recipe.assemble(input, helper.getLevel().registryAccess());
        BlockPaintData paint = out.get(EIODataComponents.BLOCK_PAINT);
        if (paint == null || paint.paint() != Blocks.STONE_BRICKS) helper.fail("Facade painted as " + paint);
        if (!recipe.getRemainingItems(input).get(1).is(Items.STONE_BRICKS)) helper.fail("The stone bricks did not come back");
        var lone = CraftingInput.of(1, 1, List.of(new ItemStack(EIOItems.CONDUIT_FACADE.get())));
        if (recipe.matches(lone, helper.getLevel())) helper.fail("A lone facade matched");
        helper.succeed();
    }
}
