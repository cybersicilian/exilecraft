package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.AffixRegistry;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apothic_attributes.compat.CurioEquipmentSlot;
import dev.shadowsoffire.apothic_attributes.modifiers.EntityEquipmentSlot;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #143: the accessory loot category counts its affixes only from the Curios pool and a combined accessory's parts
 * (never a hand or an armour slot), and enough affixes list it to roll. The dev run has Curios for this.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class AccessoryCategoryGameTest {
    private AccessoryCategoryGameTest() {
    }

    @GameTest(template = "empty")
    public static void accessoriesCountOnlyWhenWorn(GameTestHelper helper) {
        helper.assertTrue(ModList.get().isLoaded("curios"), "the dev run has Curios");
        LootCategory category = Apoth.BuiltInRegs.LOOT_CATEGORY.get(AccessoryCategory.ID);
        helper.assertTrue(category != null, "the accessory category is registered");

        Set<String> slots = category.getSlots().slots().stream().map(Holder::value)
                .map(AccessoryCategoryGameTest::curioType).collect(Collectors.toSet());
        helper.assertTrue(slots.equals(Set.of(AccessoryPool.POOL, AccessoryPool.FUSED)),
                "affixes count in the pool and the parts slot only, got " + slots);

        LootRarity rare = RarityRegistry.INSTANCE.getValue(ResourceLocation.fromNamespaceAndPath("apotheosis", "rare"));
        helper.assertTrue(rare != null, "Apotheosis has the rare rarity");
        long affixes = AffixRegistry.INSTANCE.getValues().stream()
                .filter(a -> a.canApplyTo(ItemStack.EMPTY, category, rare)).count();
        helper.assertTrue(affixes >= 8, "at least eight affixes roll on a rare accessory, got " + affixes);
        helper.succeed();
    }

    /** A Curios slot's type, or "not curios" for any other slot (a hand, armour). */
    private static String curioType(EntityEquipmentSlot slot) {
        return slot instanceof CurioEquipmentSlot curio ? curio.curioType() : "not curios: " + slot;
    }
}
