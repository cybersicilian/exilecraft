package com.cybersicilian.exile_core.vehicle;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.storage.Carried;
import java.util.List;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PackedLoadGameTest {
    private PackedLoadGameTest() {}

    @GameTest(template = "empty")
    public static void packedStoneWeighsAsMuchAsLooseStone(GameTestHelper helper) {
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        float empty = Loads.of(box);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.STONE, 64))));
        helper.assertTrue(Loads.of(box) == empty + 64, "lost the stone or weighed it twice");
        helper.assertTrue(Loads.room(new SimpleContainer(9), 9, 48, box) == 0, "barrow took a stack of stone");
        helper.succeed();
    }

    @GameTest(template = "empty")
    @SuppressWarnings("unchecked")
    public static void parcelWeightAndContents(GameTestHelper helper) {
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(
                ResourceLocation.fromNamespaceAndPath("create", "package_contents"));
        if (type == null) {
            helper.succeed();
            return;
        }
        ItemStack parcel = new ItemStack(Items.PAPER);
        float empty = Loads.of(parcel);
        ItemStack ore = new ItemStack(Items.RAW_IRON, 64);
        parcel.set((DataComponentType<ItemContainerContents>) type,
                ItemContainerContents.fromItems(java.util.Collections.nCopies(9, ore)));
        helper.assertTrue(Loads.of(parcel) == empty + 9 * Loads.of(ore), "sealed ore lost weight");
        helper.assertTrue(Carried.inside(parcel).stream().mapToInt(ItemStack::getCount).sum() == 576, "missing ore");
        helper.assertTrue(Loads.room(new SimpleContainer(18), 18, 96, parcel) == 0, "hand cart accepted excess ore");
        helper.assertTrue(Loads.room(new SimpleContainer(27), 27, 256, parcel) == 1, "supply cart fit changed");
        helper.succeed();
    }
}
