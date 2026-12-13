package com.cybersicilian.exile_legends.raids;

import com.cybersicilian.exile_legends.ExileLegends;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1553: the crime perks on raid leaders' camps. A force's takes are counted per character and reach a Dread Name at
 * three; a camp's banner stands marked with its force, and the item taken from it carries the same mark. The captain
 * riding out to a stakeout, the empty camp and the halved draw need a town, a raid leader and dusk, so they are left
 * to a world.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CampCrimesGameTest {
    private CampCrimesGameTest() {}

    @GameTest(template = "empty")
    public static void takesFromAForceAreCountedPerCharacter(GameTestHelper h) {
        CampCrimes data = CampCrimes.get(h.getLevel().getServer());
        UUID plunderer = UUID.randomUUID(), other = UUID.randomUUID();
        String force = "exile_legends:test_force_" + plunderer;
        for (int i = 0; i < CampCrimes.DREAD_TAKES; i++) data.took(plunderer, force);
        data.took(other, force);
        h.assertTrue(data.takes(plunderer, force) == CampCrimes.DREAD_TAKES, "three takes should be counted");
        h.assertTrue(data.takes(other, force) == 1, "another character's takes are their own");
        h.assertTrue(data.takes(plunderer, "exile_legends:some_other_force") == 0, "takes are counted by force");
        h.succeed();
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void aCampFliesItsForcesBanner(GameTestHelper h) {
        BlockPos camp = new BlockPos(5, 2, 1);
        for (int dx = -4; dx <= 0; dx++) for (int dz = 0; dz <= 3; dz++) h.setBlock(camp.offset(dx, -1, dz), Blocks.STONE);
        CampCrimes.raise(h.getLevel(), h.absolutePos(camp), "kobolds");
        BlockPos at = camp.offset(-3, 0, 2);
        h.assertBlockPresent(Blocks.BLACK_BANNER, at);
        h.assertTrue(h.getBlockEntity(at) instanceof BannerBlockEntity, "the banner has no block entity");
        h.assertTrue(CampCrimes.hung(h.getBlockEntity(at)).map("kobolds"::equals).orElse(false), "the banner isn't marked with its force");
        ItemStack taken = CampCrimes.stack("kobolds");
        CustomData mark = taken.get(DataComponents.CUSTOM_DATA);
        h.assertTrue(mark != null && "kobolds".equals(mark.copyTag().getString(CampCrimes.TAG)), "the banner taken loses its mark");
        h.succeed();
    }
}
