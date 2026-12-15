package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Passkey (#3002): a pickaxe with a chiavellite head carries the trait and an iron one doesn't; the trait turns an
 * iron door and an iron trapdoor, leaves a wooden door (no lock) alone, and opens Exile Frontier's Cast Lock and hangar
 * lock when Frontier is in the pack. The right-click itself and the wear are play-checked.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class PasskeyGameTest {
    private PasskeyGameTest() {
    }

    @GameTest(template = "empty")
    public static void aChiavelliteHeadTurnsLocks(GameTestHelper helper) {
        helper.assertTrue(Passkey.on(pickaxe(helper, "exile_tinkers:chiavellite")), "a chiavellite head gives Passkey");
        helper.assertFalse(Passkey.on(pickaxe(helper, "tconstruct:iron")), "an iron head doesn't");
        ToolStack broken = ToolStack.from(pickaxe(helper, "exile_tinkers:chiavellite"));
        broken.setDamage(broken.getStats().getInt(slimeknights.tconstruct.library.tools.stat.ToolStats.DURABILITY));
        helper.assertFalse(Passkey.on(broken.createStack()), "a broken tool turns nothing");

        BlockPos door = new BlockPos(1, 1, 1), trap = new BlockPos(3, 1, 1), wood = new BlockPos(5, 1, 1);
        helper.setBlock(door, Blocks.IRON_DOOR);
        helper.setBlock(trap, Blocks.IRON_TRAPDOOR);
        helper.setBlock(wood, Blocks.OAK_DOOR);
        helper.assertTrue(Passkey.turn(helper.getLevel(), helper.absolutePos(door), null), "an iron door is a lock");
        helper.assertTrue(helper.getBlockState(door).getValue(DoorBlock.OPEN), "the iron door swung open");
        helper.assertTrue(Passkey.turn(helper.getLevel(), helper.absolutePos(trap), null), "an iron trapdoor is a lock");
        helper.assertTrue(helper.getBlockState(trap).getValue(TrapDoorBlock.OPEN), "the iron trapdoor swung open");
        helper.assertFalse(Passkey.turn(helper.getLevel(), helper.absolutePos(wood), null), "a wooden door is no lock");

        BlockPos at = new BlockPos(1, 1, 3);
        for (String id : List.of("exile_frontier:cast_lock", "exile_frontier:hangar_lock")) {
            Block lock = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElse(null);
            if (lock == null) {
                ExileTinkers.LOGGER.info("PasskeyGameTest: {} is not in the pack; skipped", id);
                continue;
            }
            helper.setBlock(at, lock);
            helper.setBlock(at.above(), lock);
            helper.assertTrue(Passkey.turn(helper.getLevel(), helper.absolutePos(at), null), id + " is a lock");
            helper.assertTrue(helper.getBlockState(at).isAir() && helper.getBlockState(at.above()).isAir(),
                    "the whole of " + id + " opens");
        }
        helper.succeed();
    }

    private static ItemStack pickaxe(GameTestHelper helper, String head) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("tconstruct", "pickaxe");
        helper.assertTrue(BuiltInRegistries.ITEM.get(id) instanceof IModifiable, "Tinkers' pickaxe");
        return ToolBuildHandler.buildItemFromMaterials((IModifiable) BuiltInRegistries.ITEM.get(id),
                new MaterialNBT(List.of(variant(head), variant("tconstruct:wood"), variant("tconstruct:wood"))));
    }

    private static MaterialVariant variant(String id) {
        return MaterialVariant.of(MaterialVariantId.parse(id));
    }
}
