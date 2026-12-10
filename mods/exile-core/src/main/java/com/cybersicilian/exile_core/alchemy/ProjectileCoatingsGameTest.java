package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Coatings carry to projectiles: a coated bow's arrow carries one charge and its hit applies the oil; a Poisoner's
 * thrown blade carries two, and both bite (#2929).
 */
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

    @GameTest(template = "empty")
    public static void aPoisonersThrownBladeCarriesTwoCoatings(GameTestHelper h) {
        ServerPlayer p = SpellcraftTestKit.caster(h, "poisoner");
        ExileXp.of(p).progress().restorePerk(ProjectileCoatings.POISONER);
        ItemStack blade = new ItemStack(Items.TRIDENT);
        ProjectileCoatings.coat(p, blade, new AlchemyComponents.Coating("bane_oil", 1, 3, 3));
        ProjectileCoatings.coat(p, blade, new AlchemyComponents.Coating("tracer_oil", 1, 3, 3));
        h.assertTrue(blade.has(AlchemyRegistry.COATING.get()) && blade.has(AlchemyRegistry.COATING_SECOND.get()),
                "a Poisoner's blade takes a second coating");
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, 2, 2, 2);

        ThrownTrident thrown = new ThrownTrident(h.getLevel(), p, blade);
        thrown.setPos(pig.getX(), pig.getY() + 3, pig.getZ());
        thrown.setDeltaMovement(0, -2, 0);
        h.getLevel().addFreshEntity(thrown);

        AlchemyComponents.Coating first = ProjectileCoatings.carried(thrown), second = ProjectileCoatings.carriedSecond(thrown);
        h.assertTrue(first != null && first.effect().equals("bane_oil") && second != null && second.effect().equals("tracer_oil"),
                "the throw carries a charge of each: " + first + ", " + second);
        h.succeedWhen(() -> {
            h.assertTrue(pig.hasEffect(MobEffects.POISON), "the first coating poisons the pig");
            h.assertTrue(pig.hasEffect(MobEffects.GLOWING), "the second coating marks the pig");
        });
    }

    @GameTest(template = "empty")
    public static void withoutPoisonerASecondCoatingReplacesTheFirst(GameTestHelper h) {
        ServerPlayer p = SpellcraftTestKit.caster(h, "no-poisoner");
        ItemStack blade = new ItemStack(Items.TRIDENT);
        ProjectileCoatings.coat(p, blade, new AlchemyComponents.Coating("bane_oil", 1, 3, 3));
        ProjectileCoatings.coat(p, blade, new AlchemyComponents.Coating("tracer_oil", 1, 3, 3));
        AlchemyComponents.Coating c = blade.get(AlchemyRegistry.COATING.get());
        h.assertTrue(c != null && c.effect().equals("tracer_oil") && !blade.has(AlchemyRegistry.COATING_SECOND.get()),
                "one coating per weapon without the perk: " + c);
        h.succeed();
    }
}
