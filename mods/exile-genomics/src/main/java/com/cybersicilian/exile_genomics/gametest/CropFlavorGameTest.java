package com.cybersicilian.exile_genomics.gametest;

import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_genomics.ExileGenomics;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The flavor gene (#1014): ripe savoury wheat drops wheat stamped savoury, bland wheat doesn't, and a dish of the
 * savoury wheat grades higher through Exile Core's {@link Cooking#withFlavor}, the grade every Cook's Table dish and
 * handwork piece takes.
 */
@GameTestHolder(ExileGenomics.MODID)
@PrefixGameTestTemplate(false)
public final class CropFlavorGameTest {
    private CropFlavorGameTest() {}

    private static Optional<ItemStack> wheat(GameTestHelper h, BlockPos at, String flavor) {
        BlockPos abs = CropGenomicsGameTest.ripe(h, at, Blocks.WHEAT,
                CropGenomicsGameTest.line("minecraft:wheat", "fair", "steady", "tender", flavor));
        return CropGenomicsGameTest.drops(h, abs).stream().filter(s -> s.is(Items.WHEAT)).findFirst();
    }

    @GameTest(template = "empty")
    public static void aSavouryCropsDishGradesHigher(GameTestHelper h) {
        Optional<ItemStack> savoury = wheat(h, new BlockPos(1, 2, 1), "savoury");
        Optional<ItemStack> bland = wheat(h, new BlockPos(3, 2, 3), "bland");
        if (savoury.isEmpty() || bland.isEmpty()) { h.fail("ripe wheat should drop wheat"); return; }
        if (!savoury.get().has(ExileFood.SAVOURY.get())) { h.fail("savoury wheat should drop savoury wheat"); return; }
        if (bland.get().has(ExileFood.SAVOURY.get())) { h.fail("bland wheat should not drop savoury wheat"); return; }
        int good = Cooking.withFlavor(1, List.of(savoury.get()));
        int plain = Cooking.withFlavor(1, List.of(bland.get()));
        if (good <= plain) { h.fail("the savoury dish should grade higher, got " + good + " against " + plain); return; }
        h.succeed();
    }
}
