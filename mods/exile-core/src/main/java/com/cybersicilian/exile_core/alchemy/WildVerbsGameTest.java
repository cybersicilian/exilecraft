package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.heat.Heat;
import com.cybersicilian.exile_core.spellcraft.ManaOverflow;
import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** #1029: the wave-2 draughts that bend the wild, the body's heat, Resonance and movement read their brews. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WildVerbsGameTest {
    private WildVerbsGameTest() {}

    private static void drink(ServerPlayer p, String id) {
        AlchemyEffects.applyOne(p, AlchemyTables.effect(id), 1, AlchemyFinish.stats(List.of(), false), false, true);
    }

    /**
     * Stillwing: fleeing creatures overlook the drinker. A fake player isn't in the level for a goal to find, so this
     * checks what {@code StillwingAvoidMixin} asks, and that the mixin applies (a rabbit's flee goal loads with it).
     */
    @GameTest(template = "empty")
    public static void stillwingKeepsCrittersStill(GameTestHelper h) {
        ServerPlayer p = SpellcraftTestKit.caster(h, "alchemy-stillwing");
        AlchemyEffects.data(p).clearActive();
        Rabbit rabbit = h.spawn(EntityType.RABBIT, 1, 2, 2);
        AvoidEntityGoal<Player> flee = new AvoidEntityGoal<>(rabbit, Player.class, e -> e == p, 8, 1, 1, e -> true);
        h.assertFalse(WildVerbs.unseen(p), "no draught, seen");
        drink(p, WildVerbs.STILLWING);
        h.assertTrue(WildVerbs.unseen(p), "the stillwing drinker is overlooked");
        h.assertFalse(flee.canUse(), "a rabbit doesn't flee a stillwing drinker");
        AlchemyEffects.data(p).clearActive();
        h.succeed();
    }

    /** Mothlight draws the light-loving to the drinker; saltblood breathes in salt water; kindle warms what's near. */
    @GameTest(template = "empty")
    public static void mothlightSaltbloodAndKindle(GameTestHelper h) {
        ServerPlayer p = SpellcraftTestKit.caster(h, "alchemy-wild");
        AlchemyEffects.data(p).clearActive();
        // past MOTH_CLOSE from the drinker's eye, but inside this test's own cleared ground: a neighbour test's setup
        // discards entities in its own, so a bat out there can be gone before the drink
        Bat bat = h.spawnWithNoFreeWill(EntityType.BAT, 1, 7, 3);
        bat.setDeltaMovement(Vec3.ZERO);
        h.assertTrue(WildVerbs.gather(p) >= 1, "the bat answers the mothlight");
        Vec3 toward = p.getEyePosition().subtract(bat.position());
        h.assertTrue(bat.getDeltaMovement().dot(toward) > 0, "the bat flies toward the drinker: " + bat.getDeltaMovement());

        WildVerbs.saltblood(p, false);
        h.assertFalse(p.hasEffect(MobEffects.WATER_BREATHING), "fresh water gives no breath");
        WildVerbs.saltblood(p, true);
        h.assertTrue(p.hasEffect(MobEffects.WATER_BREATHING), "salt water does");
        p.removeAllEffects();

        BlockPos beside = p.blockPosition().east(2);
        h.assertFalse(Heat.warms(p, beside), "no draught, no heat");
        drink(p, WildVerbs.KINDLE);
        h.assertTrue(Heat.warms(p, beside), "a kindle drinker warms the block beside them");
        h.assertFalse(Heat.warms(p, beside.east(8)), "but not one far off");
        AlchemyEffects.data(p).clearActive();
        h.succeed();
    }

    /** Overflow: a refill past the bar is held, up to half again, and runs back in as the bar empties. */
    @GameTest(template = "empty")
    public static void overflowKeepsResonancePastTheBar(GameTestHelper h) {
        ServerPlayer p = SpellcraftTestKit.caster(h, "alchemy-overflow");
        AlchemyEffects.data(p).clearActive();
        float[] bar = {90};
        SpellBody stub = new SpellBody() {
            @Override public float mana(ServerPlayer x) { return bar[0]; }
            @Override public float maxMana(ServerPlayer x) { return 100; }
            @Override public void addMana(ServerPlayer x, float d) { bar[0] = Math.max(0, Math.min(100, bar[0] + d)); }
            @Override public double power(LivingEntity c, School s) { return 1; }
            @Override public Set<School> focusSchools(ItemStack s) { return Set.of(); }
        };
        ManaOverflow body = new ManaOverflow(stub);
        body.addMana(p, 30);
        h.assertTrue(ManaOverflow.held(p) == 0, "without the flask nothing past the bar is kept");
        drink(p, WildVerbs.OVERFLOW);
        body.addMana(p, 80);
        h.assertTrue(bar[0] == 100 && ManaOverflow.held(p) == 50, "the overflow is held, capped at half: " + ManaOverflow.held(p));
        bar[0] = 70;
        ManaOverflow.settle(p, body);
        h.assertTrue(bar[0] == 100 && ManaOverflow.held(p) == 20, "it runs back in: " + bar[0] + ", held " + ManaOverflow.held(p));
        AlchemyEffects.data(p).clearActive();
        ManaOverflow.settle(p, body);
        h.assertTrue(ManaOverflow.held(p) == 0, "and is gone when the flask ends");
        h.succeed();
    }

    /** Stride: a dash the way the key points, then a rest; nothing without the draught. */
    @GameTest(template = "empty")
    public static void strideDashesThenRests(GameTestHelper h) {
        ServerPlayer p = SpellcraftTestKit.caster(h, "alchemy-stride");
        AlchemyEffects.data(p).clearActive();
        p.setYRot(0);   // facing south (+z)
        h.assertFalse(MotionVerbs.dash(p, MotionVerbs.FORWARD), "no draught, no dash");
        drink(p, MotionVerbs.STRIDE);
        p.setDeltaMovement(Vec3.ZERO);
        h.assertTrue(MotionVerbs.dash(p, MotionVerbs.RIGHT), "the drinker dashes");
        Vec3 v = p.getDeltaMovement();
        h.assertTrue(v.x < -1 && Math.abs(v.z) < 1e-6, "right of south is west: " + v);
        h.assertFalse(MotionVerbs.dash(p, MotionVerbs.RIGHT), "then rests a second");
        AlchemyEffects.data(p).clearActive();
        h.succeed();
    }
}
