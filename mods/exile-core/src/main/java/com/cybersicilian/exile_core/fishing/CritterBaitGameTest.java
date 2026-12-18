package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.critters.NettedCritterItem;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.Item;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Holder;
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
 * Live bait (#2188): a netted firefly is bait by its kind (data/exile_core/exile/bait/firefly.json) and leaves its net
 * when spent. With Tide in the run (-PwithTide) the firefly on a rod speeds the bite by two levels, and burns in lava
 * where the lavaproof lava moth does not.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CritterBaitGameTest {
    private CritterBaitGameTest() {}

    @GameTest(template = "empty", batch = "critter_bait")
    public static void aNettedFireflyIsLiveBait(GameTestHelper h) throws ReflectiveOperationException {
        ItemStack firefly = netted("naturalist:firefly");   // its own file: no bestiary page is needed
        CritterBait.Bait bait = CritterBait.of(firefly).orElse(null);
        h.assertTrue(bait != null && bait.speed() == 1 && bait.luck() == 1 && !bait.lavaproof(), "a netted firefly should be +1 bite speed, +1 luck, not lavaproof: " + bait);
        h.assertTrue(CritterBait.of(netted("minecraft:pig")).isEmpty(), "a critter with no bait entry is no bait");
        h.assertTrue(CritterBait.left(firefly).is(Items.STRING), "a spent netted critter leaves its net");
        if (!ModList.get().isLoaded("tide")) {
            h.succeed();
            return;
        }
        ItemStack rod = rod(List.of(firefly));
        h.assertTrue(baitUtils("getCombinedSpeed", rod) == 1, "the firefly on the rod should speed the bite by 1 level");
        h.assertTrue(baitUtils("getBurntSpeed", rod) == 1, "the firefly burns in lava: its level comes off there");
        ResourceLocation moth = ResourceLocation.parse("butterflies:fireproof_butterfly_net_lava");
        if (BuiltInRegistries.ITEM.containsKey(moth)) {
            h.assertTrue(baitUtils("getBurntSpeed", rod(List.of(new ItemStack(BuiltInRegistries.ITEM.get(moth))))) == 0,
                    "the lava moth is lavaproof: nothing burns");
        }
        h.succeed();
    }

    /**
     * Any insect is bait (Ian, 2026-12-18): a netted insect with no file of its own takes its order's bait, else the
     * class's; a creature that is no insect is no bait.
     */
    @GameTest(template = "empty", batch = "critter_bait")
    public static void anyNettedInsectIsBait(GameTestHelper h) {
        CritterBait.Bait bee = CritterBait.of(netted("minecraft:bee")).orElse(null);   // Hymenoptera has no file: the class's
        h.assertTrue(bee != null && bee.speed() == 1 && bee.luck() == 0 && bee.draws().isEmpty() && bee.keep() == 0,
                "an insect of no listed order is plain live bait: " + bee);
        h.assertTrue(CritterBait.ofCritter(ResourceLocation.parse("minecraft:bee")).equals(Optional.of(CritterBait.byTaxon().get("Insecta"))),
                "the bee's bait is the class's");
        h.assertTrue(CritterBait.of(netted("minecraft:frog")).isEmpty(), "a frog is no insect and no bait");
        h.assertTrue(CritterBait.left(netted("minecraft:bee")).is(Items.STRING), "a spent insect leaves its net");
        CritterBait.Bait beetles = CritterBait.byTaxon().get("Coleoptera"), wings = CritterBait.byTaxon().get("Lepidoptera"),
                hoppers = CritterBait.byTaxon().get("Orthoptera"), flies = CritterBait.byTaxon().get("Diptera");
        h.assertTrue(beetles != null && beetles.keep() == 0.5, "a beetle stays on the hook half the time: " + beetles);
        h.assertTrue(wings != null && wings.luck() == 1, "a butterfly or moth brings luck: " + wings);
        h.assertTrue(hoppers != null && hoppers.speed() == 2 && flies != null && flies.speed() == 3, "crickets bite fast and flies fastest");
        h.succeed();
    }

    /**
     * Made bait (families/fishing.md § Bait): a dough ball stays on the hook half the time, cut bait draws the sea's
     * fish twice as often and nothing else, magnetic bait draws crates. With Tide in the run its gates give the same
     * figures for the bait on a rod (Tide fork change 22).
     */
    @GameTest(template = "empty", batch = "critter_bait")
    public static void madeBaitDrawsItsFishAndStaysOn(GameTestHelper h) throws ReflectiveOperationException {
        ItemStack dough = new ItemStack(Tackle.MADE_BAIT.get(Tackle.BAITS.indexOf("dough_ball")).get());
        ItemStack cut = new ItemStack(Tackle.MADE_BAIT.get(Tackle.BAITS.indexOf("cut_bait")).get());
        h.assertTrue(CritterBait.keep(dough) == 0.5, "a dough ball stays on the hook half the time: " + CritterBait.keep(dough));
        h.assertTrue(CritterBait.keep(cut) == 0.0 && CritterBait.keep(new ItemStack(Items.STICK)) == 0.0, "cut bait and a stick are never kept");
        CritterBait.Bait bait = CritterBait.of(cut).orElse(null);
        h.assertTrue(bait != null && bait.speed() == 1 && bait.draws().size() == 1
                && bait.draws().get(0).key().equals("#exile_core:fishing/sea") && bait.draws().get(0).weight() == 2.0,
                "cut bait should be +1 bite speed and draw the sea's fish x2: " + bait);
        TagKey<Item> sea = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "fishing/sea"));
        Item seaFish = BuiltInRegistries.ITEM.getTag(sea).flatMap(t -> t.stream().findFirst()).map(Holder::value).orElse(null);
        if (seaFish != null) h.assertTrue(CritterBait.draw(cut, seaFish) == 2.0, "cut bait draws a sea fish x2");
        h.assertTrue(CritterBait.draw(cut, Items.STICK) == 1.0 && CritterBait.draw(dough, Items.STICK) == 1.0, "a bait leaves other catches alone");
        h.assertTrue(CritterBait.of(new ItemStack(Tackle.CLOUD_FLY.get())).isPresent() && new ItemStack(Tackle.CLOUD_FLY.get()).getMaxDamage() == Tackle.FLY_WEAR,
                "the cloud fly is bait that wears");
        if (!ModList.get().isLoaded("tide")) {
            h.succeed();
            return;
        }
        Class<?> gates = Class.forName("com.li64.tide.compat.CatchGates");
        double kept = (double) gates.getMethod("baitKept", net.minecraft.world.entity.player.Player.class, ItemStack.class).invoke(null, null, dough);
        h.assertTrue(kept == 0.5, "Tide should be told a dough ball stays on half the time: " + kept);
        if (seaFish != null) {
            double drawn = (double) gates.getMethod("baitWeight", ItemStack.class, Item.class).invoke(null, rod(List.of(cut)), seaFish);
            h.assertTrue(drawn == 2.0, "Tide should weigh a sea fish x2 for a rod with cut bait: " + drawn);
        }
        ResourceLocation magnet = ResourceLocation.fromNamespaceAndPath("tide", "magnetic_bait");
        double crates = (double) gates.getMethod("baitCrateWeight", ItemStack.class).invoke(null, rod(List.of(new ItemStack(BuiltInRegistries.ITEM.get(magnet)))));
        h.assertTrue(crates == 1.5, "Tide should weigh crates x1.5 for a rod with magnetic bait: " + crates);
        // A kept bait is not used: with a certain keep the rod's bait stays whole; an eaten one is used and reported.
        Class<?> mutable = Class.forName("com.li64.tide.data.rods.BaitContents$Mutable");
        ItemStack baited = rod(List.of(cut.copyWithCount(3)));
        Object contents = mutable.getConstructor(Class.forName("com.li64.tide.data.rods.BaitContents")).newInstance(baited.get(baitType()));
        List<?> eaten = (List<?>) mutable.getMethod("shrinkEaten", net.minecraft.world.entity.player.Player.class, net.minecraft.util.RandomSource.class)
                .invoke(contents, null, h.getLevel().getRandom());
        h.assertTrue(eaten.size() == 1, "cut bait is never kept, so one fish eats one: " + eaten);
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
