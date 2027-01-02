package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.gametest.Handwork;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GrandLibraryGameTest {
    private GrandLibraryGameTest() {}

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void theRoomAndThePageEnableInscription(GameTestHelper h) {
        var at = new BlockPos(3, 1, 3);
        h.setBlock(at, CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
        var p = MockPlayers.join(h, "librarian");
        MockPlayers.check(h, List.of(p), () -> {
            var feet = h.absolutePos(at.south());
            MockPlayers.trained(p, feet, Skill.ENCHANTING, 1);
            p.getInventory().clearContent();
            var blade = new ItemStack(Items.IRON_SWORD);
            var sharp = p.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
            var sample = blade.copy();
            sample.enchant(sharp, 1);
            p.setItemInHand(InteractionHand.OFF_HAND, sample);
            Handwork.use(h, p, at, ItemStack.EMPTY, Direction.SOUTH);
            h.assertTrue(EnchantingPerks.seenEnchantments(p).contains(sharp.getRegisteredName()) && sample.isEnchanted(),
                    "study a sample without consuming it or learning a perk");
            var lapis = new ItemStack(Items.LAPIS_LAZULI, 3);
            p.setItemInHand(InteractionHand.OFF_HAND, lapis);
            Handwork.use(h, p, at, blade, Direction.SOUTH);
            h.assertTrue(!blade.isEnchanted() && !HexWard.warded(blade) && lapis.getCount() == 3,
                    "an incomplete library cannot charge for a ward instead");
            for (var offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) h.setBlock(at.offset(offset), Blocks.BOOKSHELF);
            h.setBlock(at.above(2), Blocks.LECTERN);
            h.setBlock(at.offset(1, 2, 0), Blocks.CHISELED_BOOKSHELF);
            h.assertTrue(EnchantingPerks.isGrandLibrary(p.serverLevel(), h.absolutePos(at)), "complete room");
            Handwork.use(h, p, at, blade, Direction.SOUTH);
            h.assertTrue(blade.getEnchantments().getLevel(sharp) == 1 && lapis.isEmpty(), "novice pays three");
            p.setItemInHand(InteractionHand.OFF_HAND, sample);
            Handwork.use(h, p, at, blade, Direction.SOUTH);
            h.assertTrue(blade.getEnchantments().getLevel(sharp) == 2 && !sample.isEnchanted(),
                    "fuse a matching inscription once and consume the donor enchantment");
            MockPlayers.trained(p, feet, Skill.ENCHANTING, 99, EnchantingPerks.GRAND_LIBRARY);
            var next = new ItemStack(Items.IRON_SWORD);
            var stones = new ItemStack(Items.LAPIS_LAZULI, 3);
            p.setItemInHand(InteractionHand.OFF_HAND, stones);
            Handwork.use(h, p, at, next, Direction.SOUTH);
            h.assertTrue(next.getEnchantments().getLevel(sharp) == 1 && stones.getCount() == 1, "save one lapis");
            var last = new ItemStack(Items.IRON_SWORD);
            Handwork.use(h, p, at, last, Direction.SOUTH);
            h.assertTrue(HexWard.warded(last) && !last.isEnchanted() && stones.isEmpty(), "one lapis still wards");
            return null;
        });
    }
}
