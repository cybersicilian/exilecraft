package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Archaeology by region (#1478), headless: every ring has its table and it is not empty; the one table the pack's
 * ruins roll gives a find where there are no rings (the Wake's set, as in this flat world); and a suspicious block
 * takes that table.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class ArchaeologyGameTest {
    private ArchaeologyGameTest() {
    }

    @GameTest(template = "empty")
    public static void everyRegionHasFindsAndTheRuinsRollThem(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        var tables = level.getServer().reloadableRegistries();
        for (String ring : Archaeology.RINGS) {
            if (tables.getLootTable(Archaeology.table(ring)) == LootTable.EMPTY) {
                h.fail("No archaeology table for the " + ring);
            }
        }
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(at))
                .create(LootContextParamSets.ARCHAEOLOGY);
        boolean found = false;
        for (int i = 0; i < 8 && !found; i++) {
            for (ItemStack stack : tables.getLootTable(Archaeology.BY_REGION).getRandomItems(params, 1478L + i)) {
                found |= !stack.isEmpty();
            }
        }
        if (!found) {
            h.fail("The ruins' table gave no find where there are no rings");
        }
        level.setBlockAndUpdate(at, Blocks.SUSPICIOUS_GRAVEL.defaultBlockState());
        if (!(level.getBlockEntity(at) instanceof BrushableBlockEntity be)) {
            h.fail("Suspicious gravel has no brushable block entity");
            return;
        }
        be.setLootTable(Archaeology.BY_REGION, 1478L);
        if (!be.saveWithoutMetadata(level.registryAccess()).getString("LootTable").equals(Archaeology.BY_REGION.location().toString())) {
            h.fail("The suspicious block did not take the region table");
        }
        h.succeed();
    }
}
