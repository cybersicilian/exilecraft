package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Coatings carry to projectiles: a coated bow's arrow carries one charge and its hit applies the oil. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ProjectileCoatingsGameTest {
    private ProjectileCoatingsGameTest() {}

    @GameTest(template = "empty")
    public static void aCoatedBowsArrowCarriesTheOil(GameTestHelper h) {
        ServerPlayer p = SpellcraftTestKit.caster(h, "coated-arrow");
        ItemStack bow = new ItemStack(Items.BOW);
        bow.set(AlchemyRegistry.COATING.get(), new AlchemyComponents.Coating("bane_oil", 1, 3, 3));
        p.setItemInHand(InteractionHand.MAIN_HAND, bow);
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, 2, 2, 2);

        Arrow arrow = new Arrow(h.getLevel(), pig.getX(), pig.getY() + 3, pig.getZ(), new ItemStack(Items.ARROW), bow.copy());
        arrow.setOwner(p);
        arrow.setDeltaMovement(0, -2, 0);
        h.getLevel().addFreshEntity(arrow);

        AlchemyComponents.Coating carried = ProjectileCoatings.carried(arrow);
        h.assertTrue(carried != null && carried.effect().equals("bane_oil") && carried.hits() == 1,
                "the arrow carries one charge of the bow's oil: " + carried);
        AlchemyComponents.Coating left = p.getMainHandItem().get(AlchemyRegistry.COATING.get());
        h.assertTrue(left != null && left.hits() == 2, "the bow gave one charge: " + left);

        h.succeedWhen(() -> {
            h.assertTrue(pig.hasEffect(MobEffects.POISON), "the arrow's hit poisons the pig");
            h.assertTrue(ProjectileCoatings.carried(arrow) == null, "the hit spent the arrow's charge");
        });
    }
}
