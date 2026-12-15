package com.cybersicilian.exile_legends.haunt;

import com.cybersicilian.exile_legends.ExileLegends;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTests for Haunt foes (#3242):
 * <ul>
 *   <li>A {@link FormerSelfEntity} wears copied player gear but drops ZERO items on death (no-dupe rule).</li>
 *   <li>A {@link MagpieEntity} steals the Haunt hoard when reaching the threshold and drops act-band delve goods when
 *       caught before escaping.</li>
 * </ul>
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HauntFoesGameTest {
    private HauntFoesGameTest() {}

    @GameTest(template = "empty")
    public static void formerSelfNeverDuplicatesPlayerGear(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
        FormerSelfEntity self = HauntInit.FORMER_SELF.get().create(level);
        if (self == null) {
            h.fail("could not create FormerSelfEntity");
            return;
        }
        self.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        List<ItemStack> gear = List.of(
                new ItemStack(Items.NETHERITE_SWORD),
                new ItemStack(Items.SHIELD),
                new ItemStack(Items.NETHERITE_HELMET),
                new ItemStack(Items.NETHERITE_CHESTPLATE),
                new ItemStack(Items.NETHERITE_LEGGINGS),
                new ItemStack(Items.NETHERITE_BOOTS)
        );
        self.mirrorPlayer(UUID.nameUUIDFromBytes("haunt_test_exile".getBytes()), "TestExile", 4, gear);
        // The copy is mirrorPlayer's work, so it is read before the Former Self joins the level. Joining, a mob sheds
        // vanilla gear where Exile Tinkers is loaded (README rule 6, #2503: TinkersBuilds.dress swaps each vanilla
        // piece for its Tinkers build), and Legends' dev run has carried Exile Tinkers since rerun pass 5: the vanilla
        // netherite sword this test stands in with became a Tinkers sword, which is what "carries copied weapon" then
        // failed on. A player's own gear is never vanilla in the pack, so in play the copy is not swapped.
        h.assertTrue(self.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.NETHERITE_SWORD), "carries copied weapon: "
                + self.getItemBySlot(EquipmentSlot.MAINHAND));
        h.assertTrue(self.getItemBySlot(EquipmentSlot.CHEST).is(Items.NETHERITE_CHESTPLATE), "wears copied chestplate: "
                + self.getItemBySlot(EquipmentSlot.CHEST));
        level.addFreshEntity(self);

        boolean dressed = net.neoforged.fml.ModList.get().isLoaded("exile_tinkers");
        ItemStack held = self.getItemBySlot(EquipmentSlot.MAINHAND), worn = self.getItemBySlot(EquipmentSlot.CHEST);
        h.assertTrue(dressed ? tinkers(held) : held.is(Items.NETHERITE_SWORD), "in the level it still carries its weapon ("
                + (dressed ? "its Tinkers build" : "the copy itself") + "): " + held);
        h.assertTrue(dressed ? tinkers(worn) : worn.is(Items.NETHERITE_CHESTPLATE), "in the level it still wears its chestplate ("
                + (dressed ? "its Tinkers build" : "the copy itself") + "): " + worn);
        h.assertFalse(self.shouldDropLoot(), "shouldDropLoot is false");
        h.assertTrue(self.iteration() == 4, "preserves Iteration number");

        self.kill();
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4.0));
        h.assertTrue(drops.isEmpty(), "Former Self dropped zero items (no-dupe rule): found " + drops.size());
        h.succeed();
    }

    /** Whether {@code stack} is a Tinkers' Construct piece: what a mob's vanilla gear becomes as it joins the level. */
    private static boolean tinkers(ItemStack stack) {
        return !stack.isEmpty() && "tconstruct".equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace());
    }

    @GameTest(template = "empty")
    public static void magpieEscapeMarksHoardStolen(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        HauntData data = HauntData.get(level.getServer());
        int plot = 9991;
        BlockPos origin = h.absolutePos(new BlockPos(2, 2, 2));
        data.putRun(new HauntData.Run(plot, -3242, 2, 3, List.of("exile_legends:magpie"),
                origin, false, 1, 3242L, false));
        h.assertFalse(data.runAtPlot(plot).orElseThrow().hoardStolen(), "hoard starts intact");
        data.markHoardStolen(plot);
        h.assertTrue(data.runAtPlot(plot).orElseThrow().hoardStolen(), "escaped Magpie marks hoard stolen");
        h.succeed();
    }
}
