package com.cybersicilian.exile_wilderness.entity.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.WildEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class PackCrabGameTest {
    private PackCrabGameTest() {}

    @GameTest(template = "empty")
    public static void packSurvivesSaveAndSlowsTheCrab(GameTestHelper h) {
        var type = WildEntities.SEA_CREATURES.get(SeaCreature.Kind.PACK_CRAB).get();
        SeaCreature crab = h.spawn(type, new BlockPos(1, 2, 1));
        h.assertTrue(crab.canBeLeashed(), "a pack crab accepts a lead");
        h.assertFalse(crab.removeWhenFarAway(10000), "a pack crab must not despawn with its cargo");
        double empty = crab.speed();
        crab.pack.setItem(0, new ItemStack(Items.COBBLESTONE, 32));
        h.assertTrue(crab.speed() < empty, "even one occupied slot slows the crab");
        CompoundTag saved = crab.saveWithoutId(new CompoundTag());
        SeaCreature restored = type.create(h.getLevel());
        h.assertTrue(restored != null, "the pack crab can be recreated");
        restored.load(saved);
        h.assertTrue(restored.pack.getItem(0).is(Items.COBBLESTONE)
                && restored.pack.getItem(0).getCount() == 32, "cargo survives a save and load");
        for (int i = 0; i < SeaCreature.PACK_SLOTS; i++) restored.pack.setItem(i, new ItemStack(Items.COBBLESTONE));
        h.assertTrue(Math.abs(restored.speed() - empty * 0.5) < 0.000001, "a full pack halves its speed");
        restored.pack.clearContent();
        h.assertTrue(restored.speed() == empty, "unloading restores its speed");
        h.succeed();
    }
}
