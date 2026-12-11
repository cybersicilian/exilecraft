package com.cybersicilian.exile_core.critters;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What a jar, cage or tank keeps ({@link KeptCreatures}, the terrarium's count, #1181): a saved creature or a filled
 * mob bucket counts; cookies, a minecart and an empty holder don't. Saved data is built by hand in the shape
 * Supplementaries writes, so the test needs no other mod.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class KeptCreaturesGameTest {
    private KeptCreaturesGameTest() {}

    /** A holder's saved data with one entry under {@code key}, its {@code id} set. */
    private static CompoundTag holding(String key, String id) {
        CompoundTag held = new CompoundTag(), holder = new CompoundTag(), be = new CompoundTag();
        held.putString("id", id);
        ListTag list = new ListTag();
        list.add(held);
        holder.put("entities", list);
        be.put(key, holder);
        return be;
    }

    @GameTest(template = "empty")
    public static void heldCreaturesAreRead(GameTestHelper h) {
        h.assertTrue(KeptCreatures.find(holding("MobHolder", "minecraft:bee"), t -> true).orElse(null) == EntityType.BEE,
                "a jar keeping a bee keeps a creature");
        h.assertTrue(KeptCreatures.find(holding("BucketHolder", "minecraft:cod_bucket"), t -> true).orElse(null) == EntityType.COD,
                "a jar filled from a cod bucket keeps a cod");
        h.assertTrue(KeptCreatures.find(holding("Items", "minecraft:cookie"), t -> true).isEmpty(), "a cookie jar keeps no creature");
        h.assertTrue(KeptCreatures.find(holding("MobHolder", "minecraft:minecart"), t -> true).isEmpty(), "a cart is a thing, not a creature");
        h.assertTrue(KeptCreatures.find(new CompoundTag(), t -> true).isEmpty(), "an empty holder keeps nothing");
        h.assertTrue(KeptCreatures.find(holding("MobHolder", "minecraft:bee"), t -> t == EntityType.PARROT).isEmpty(),
                "the filter picks which creatures count");
        h.succeed();
    }
}
