package com.cybersicilian.exile_core.critters;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** #1176: glow berries bind a fairy to its keeper, and a kept blue fairy lends the ore sense. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FairySensesGameTest {
    private FairySensesGameTest() {}

    @GameTest(template = "empty")
    public static void fedFairyKeepsItsFeeder(GameTestHelper h) {
        if (!ModList.get().isLoaded("terramity")) {
            h.succeed();   // the fairies are Terramity's
            return;
        }
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("terramity", "blue_fairy"));
        h.assertTrue(type.is(FairySenses.ORE), "the blue fairy lends the ore sense");
        ServerPlayer p = SpellcraftTestKit.caster(h, "fairy-keeper");
        if (!(h.spawn(type, new BlockPos(1, 2, 2)) instanceof Mob fairy) || !(fairy instanceof OwnableEntity kept)) {
            throw new IllegalStateException("a fairy is a keepable mob");
        }
        h.assertTrue(kept.getOwnerUUID() == null, "a wild fairy has no keeper");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLOW_BERRIES, 2));
        fairy.interact(p, InteractionHand.MAIN_HAND);
        h.assertTrue(p.getUUID().equals(kept.getOwnerUUID()), "glow berries bind it to the feeder");
        h.assertTrue(p.getMainHandItem().getCount() == 1, "one berry eaten");
        h.assertTrue(FairySenses.kept(p).contains(fairy), "a kept fairy near its keeper lends its sense");
        h.succeed();
    }
}
