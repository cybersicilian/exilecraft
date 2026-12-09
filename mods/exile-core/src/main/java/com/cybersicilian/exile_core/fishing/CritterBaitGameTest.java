package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.critters.NettedCritterItem;
import java.util.List;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Live bait (#2188): a netted cricket is bait by its kind (data/exile_core/exile/bait/cricket.json) and leaves its net
 * when spent. With Tide in the run (-PwithTide) the cricket on a rod speeds the bite by two levels, and burns in lava
 * where the lavaproof lava moth does not.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CritterBaitGameTest {
    private CritterBaitGameTest() {}

    @GameTest(template = "empty", batch = "critter_bait")
    public static void nettedCricketIsLiveBait(GameTestHelper h) throws ReflectiveOperationException {
        ItemStack cricket = netted("exile_wilderness:cricket");
        CritterBait.Bait bait = CritterBait.of(cricket).orElse(null);
        h.assertTrue(bait != null && bait.speed() == 2 && !bait.lavaproof(), "a netted cricket should be +2 bite speed, not lavaproof: " + bait);
        h.assertTrue(CritterBait.of(netted("minecraft:pig")).isEmpty(), "a critter with no bait entry is no bait");
        h.assertTrue(CritterBait.left(cricket).is(Items.STRING), "a spent netted critter leaves its net");
        if (!ModList.get().isLoaded("tide")) {
            h.succeed();
            return;
        }
        ItemStack rod = rod(List.of(cricket));
        h.assertTrue(baitUtils("getCombinedSpeed", rod) == 2, "the cricket on the rod should speed the bite by 2 levels");
        h.assertTrue(baitUtils("getBurntSpeed", rod) == 2, "the cricket burns in lava: its 2 levels come off there");
        ResourceLocation moth = ResourceLocation.parse("butterflies:fireproof_butterfly_net_lava");
        if (BuiltInRegistries.ITEM.containsKey(moth)) {
            h.assertTrue(baitUtils("getBurntSpeed", rod(List.of(new ItemStack(BuiltInRegistries.ITEM.get(moth))))) == 0,
                    "the lava moth is lavaproof: nothing burns");
        }
        h.succeed();
    }

    /** A net holding a critter of {@code entity}, as {@link CritterNet#bag} saves one; the net is a string here. */
    static ItemStack netted(String entity) {
        CompoundTag saved = new CompoundTag();
        saved.putString("id", entity);
        ItemStack full = new ItemStack(CritterNet.NETTED_CRITTER.get());
        full.set(CritterNet.NETTED.get(), new NettedCritterItem.Netted(CustomData.of(saved), Component.literal(entity), new ItemStack(Items.STRING)));
        return full;
    }

    /** A Tide stone rod holding {@code bait} (Tide's bait component, by reflection: Core names no Tide class). */
    private static ItemStack rod(List<ItemStack> bait) throws ReflectiveOperationException {
        ItemStack rod = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tide", "stone_fishing_rod")));
        rod.set(baitType(), Class.forName("com.li64.tide.data.rods.BaitContents").getConstructor(List.class).newInstance(bait));
        return rod;
    }

    private static int baitUtils(String method, ItemStack rod) throws ReflectiveOperationException {
        return (int) Class.forName("com.li64.tide.util.BaitUtils").getMethod(method, ItemStack.class).invoke(null, rod);
    }

    @SuppressWarnings("unchecked")
    private static DataComponentType<Object> baitType() {
        return (DataComponentType<Object>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("tide", "bait_contents"));
    }
}
