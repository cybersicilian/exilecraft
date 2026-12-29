package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.JsonOps;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** #744: a skilled brewer's {@code alchemy.brew_strength} lengthens the brew, carried on the vial as {@code lasting}. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BrewLastingGameTest {
    private BrewLastingGameTest() {}

    @GameTest(template = "empty")
    public static void thrownDoseReachesAim(GameTestHelper h) {
        checkFlight();
        h.succeed();
    }

    public static void checkFlight() {
        for (int ticks = 1; ticks <= 11; ticks++) {
            for (int y = -4; y <= 4; y++) {
                var aim = new net.minecraft.world.phys.Vec3(2, y, -1);
                var velocity = BrewItem.launchVelocity(aim, ticks);
                var at = net.minecraft.world.phys.Vec3.ZERO;
                for (int i = 0; i < ticks; i++) {
                    at = at.add(velocity);
                    velocity = velocity.scale(.99).add(0, -.05, 0);
                }
                if (at.distanceTo(aim) > 1e-6) throw new AssertionError("Missed " + aim + " after " + ticks);
            }
        }
    }

    private static final String KELP = "kelp_draught";   // 300 s of water breathing

    private static AlchemyComponents.Brew kelp(float lasting) {
        return new AlchemyComponents.Brew("draught", "water", List.of(new AlchemyComponents.BrewEffect(KELP, 1, 0.5f)),
                false, false, List.of(), 0, 0, 0L, lasting);
    }

    private static int drunk(GameTestHelper h, int x, AlchemyComponents.Brew brew) {
        Sheep sheep = h.spawnWithNoFreeWill(EntityType.SHEEP, x, 2, 1);
        AlchemyEffects.apply(sheep, brew, false);
        MobEffectInstance e = sheep.getEffect(MobEffects.WATER_BREATHING);
        if (e == null) throw new IllegalStateException("the kelp draught gave no water breathing");
        return e.getDuration();
    }

    @GameTest(template = "empty")
    public static void brewStrengthLengthensTheDrink(GameTestHelper h) {
        h.assertTrue(AlchemyTables.effect(KELP) != null, "the roster has " + KELP);
        int plain = drunk(h, 1, kelp(1f));
        int skilled = drunk(h, 3, kelp(1.4f));
        h.assertTrue(plain == 300 * 20, "an unskilled kelp draught lasts its 300 s: " + plain);
        h.assertTrue(skilled == Math.round(300 * 20 * 1.4), "a 1.4 lasting draught lasts 40% longer: " + skilled);

        AlchemyComponents.Brew saved = AlchemyComponents.Brew.CODEC.parse(JsonOps.INSTANCE,
                AlchemyComponents.Brew.CODEC.encodeStart(JsonOps.INSTANCE, kelp(1.4f)).getOrThrow()).getOrThrow();
        h.assertTrue(Math.abs(saved.lasting() - 1.4f) < 1e-6, "lasting survives a save");
        h.assertTrue(saved.withCharges(0).lasting() == saved.lasting(), "recharging keeps lasting");
        h.succeed();
    }
}
