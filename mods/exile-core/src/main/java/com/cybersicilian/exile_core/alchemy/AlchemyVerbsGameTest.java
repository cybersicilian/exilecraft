package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.spellcraft.Stain;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.PrivateGlow;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import com.cybersicilian.exile_core.spellcraft.Stains;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** #718: alchemy's second-wave verbs read their brews (DraughtVerbs, OilVerbs, AlchemyInstants). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AlchemyVerbsGameTest {
    private AlchemyVerbsGameTest() {}

    private static void drink(ServerPlayer p, String id) {
        AlchemyTables.EffectSpec spec = AlchemyTables.effect(id);
        if (spec == null) throw new IllegalStateException("no alchemy effect " + id);
        AlchemyEffects.applyOne(p, spec, 1, AlchemyFinish.stats(List.of(), false), false, true);
    }

    private static boolean teleportRefused(net.minecraft.world.entity.LivingEntity e) {
        return NeoForge.EVENT_BUS.post(new EntityTeleportEvent.ChorusFruit(e, e.getX() + 8, e.getY(), e.getZ())).isCanceled();
    }

    @GameTest(template = "empty")
    public static void draughtsBendTheirSystems(GameTestHelper h) {
        ServerPlayer p = SpellcraftTestKit.caster(h, "alchemy-verbs");
        AlchemyEffects.data(p).clearActive();
        h.assertFalse(teleportRefused(p), "an unanchored drinker can teleport");
        drink(p, DraughtVerbs.ANCHOR);
        h.assertTrue(teleportRefused(p), "an anchor draught holds the drinker");

        drink(p, DraughtVerbs.BATS);
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 200));
        h.assertFalse(p.hasEffect(MobEffects.DARKNESS), "bat's draught keeps darkness off");

        drink(p, DraughtVerbs.ASHEN);   // fake players can't be hurt, so the killing blow is its death event
        h.assertTrue(NeoForge.EVENT_BUS.post(new LivingDeathEvent(p, h.getLevel().damageSources().generic())).isCanceled(),
                "the ashen flask stands you up once");
        h.assertTrue(AlchemyEffects.level(p, DraughtVerbs.ASHEN) == 0 && p.isOnFire(), "the ashen flask is spent, and you burn");
        h.assertFalse(NeoForge.EVENT_BUS.post(new LivingDeathEvent(p, h.getLevel().damageSources().generic())).isCanceled(),
                "only once");

        Stains.put(p, Stain.WET);
        AlchemyEffects.instant(p, "stain_wash", 1);
        h.assertTrue(Stains.on(p).isEmpty(), "stainwash clears stains: " + Stains.on(p));

        AlchemyEffects.data(p).clearActive();
        p.removeAllEffects();
        p.clearFire();
        p.setHealth(p.getMaxHealth());
        h.succeed();
    }

    /** The senses wave (#1029): silvertongue cuts a merchant's price by grade; the weatherglass reads the sky. */
    @GameTest(template = "empty")
    public static void silvertongueAndWeatherglassRead(GameTestHelper h) {
        ServerPlayer p = SpellcraftTestKit.caster(h, "alchemy-senses");
        AlchemyEffects.data(p).clearActive();
        h.assertTrue(SenseVerbs.priceFactor(p) == 1, "no draught, full price");
        drink(p, SenseVerbs.SILVERTONGUE);
        h.assertTrue(SenseVerbs.priceFactor(p) < 1, "silvertongue lowers the price: " + SenseVerbs.priceFactor(p));
        h.assertTrue(SenseVerbs.forecast(h.getLevel(), p.blockPosition()).sky() != null, "the weatherglass reads the sky");
        AlchemyEffects.data(p).clearActive();
        h.succeed();
    }

    /** #972: Soulsight (the soul bead's) lights hostile creatures nearby and leaves the rest; Sidestep is a brew. */
    @GameTest(template = "empty")
    public static void soulsightLightsTheHostileOnes(GameTestHelper h) {
        ServerPlayer p = SpellcraftTestKit.caster(h, "alchemy-soulsight");
        AlchemyEffects.data(p).clearActive();
        Zombie zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 3, 2, 3);
        Sheep sheep = h.spawnWithNoFreeWill(EntityType.SHEEP, 1, 2, 3);
        drink(p, SenseVerbs.SOULSIGHT);
        SenseVerbs.sight(p);
        h.assertTrue(PrivateGlow.lit(p).contains(zombie.getId()), "a zombie near a soulsight drinker glows for them");
        h.assertFalse(PrivateGlow.lit(p).contains(sheep.getId()), "a sheep doesn't");
        h.assertFalse(zombie.hasEffect(MobEffects.GLOWING), "the glow is the drinker's alone, not vanilla Glowing");
        h.assertTrue(AlchemyTables.effect(MotionVerbs.SIDESTEP) != null, "the sidestep draught is in the roster");
        AlchemyEffects.data(p).clearActive();
        PrivateGlow.clear(p);
        h.assertTrue(PrivateGlow.lit(p).isEmpty(), "clearing gives the outlines back");
        h.succeed();
    }

    /** Radiation sickness is the iodine draught's to purge, not the town healer's (#1037). */
    @GameTest(template = "empty")
    public static void theIodineDraughtPurgesRadiationSickness(GameTestHelper h) {
        ServerPlayer p = SpellcraftTestKit.caster(h, "alchemy-iodine");
        h.assertTrue(ExileBody.sicken(p, Sickness.RADIATION_SICKNESS), "dosed");
        ExileBody.mend(p);
        h.assertFalse(ExileBody.sicken(p, Sickness.RADIATION_SICKNESS), "a town healer does not cure radiation sickness");
        drink(p, "iodine_draught");
        h.assertTrue(ExileBody.sicken(p, Sickness.RADIATION_SICKNESS), "the iodine draught purged it, so it can set in again");
        ExileBody.cure(p, Sickness.Cure.IODINE_DRAUGHT);
        h.succeed();
    }

    /**
     * Gilt oil (#2928): a gilded kill drops its coin again, half as much again per grade; what isn't coin is left
     * alone, an ungilded kill adds nothing, and the gilding wears off.
     */
    @GameTest(template = "empty")
    public static void aGildedKillDropsItsCoinAgain(GameTestHelper h) {
        h.assertTrue(OilVerbs.giltExtra(4, 1) == 2 && OilVerbs.giltExtra(3, 1) == 2 && OilVerbs.giltExtra(4, 2) == 4
                && OilVerbs.giltExtra(0, 3) == 0 && OilVerbs.giltExtra(5, 0) == 0, "half as much again per grade");
        Zombie zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 2, 2, 2);
        long now = h.getLevel().getGameTime();
        h.assertTrue(OilVerbs.gilded(zombie, now) == 0, "a fresh zombie is not gilded");
        ServerPlayer p = SpellcraftTestKit.caster(h, "alchemy-gilt");
        OilVerbs.hit(p, zombie, new AlchemyComponents.Coating("gilt_oil", 2, 30, 30));
        h.assertTrue(OilVerbs.gilded(zombie, now) == 2, "a gilt-oiled hit gilds at the oil's grade");
        OilVerbs.hit(p, zombie, new AlchemyComponents.Coating("gilt_oil", 1, 30, 30));
        h.assertTrue(OilVerbs.gilded(zombie, now) == 2, "a weaker oil doesn't lower the gilding");
        h.assertTrue(OilVerbs.gilded(zombie, now + OilVerbs.GILT_TICKS) == 0, "the gilding wears off");

        net.minecraft.world.item.Item bead = net.minecraft.core.registries.BuiltInRegistries.ITEM
                .get(net.minecraft.resources.ResourceLocation.parse("exile_commons:garnet_bead"));
        if (bead == net.minecraft.world.item.Items.AIR || !OilVerbs.isCoin(new net.minecraft.world.item.ItemStack(bead))) {
            h.succeed();   // no money beads without Exile Commons: the rule above is all there is to check
            return;
        }
        java.util.List<net.minecraft.world.entity.item.ItemEntity> drops = new java.util.ArrayList<>();
        drops.add(new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), zombie.getX(), zombie.getY(), zombie.getZ(),
                new net.minecraft.world.item.ItemStack(bead, 4)));
        drops.add(new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), zombie.getX(), zombie.getY(), zombie.getZ(),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ROTTEN_FLESH, 2)));
        new OilVerbs().onDrops(new net.neoforged.neoforge.event.entity.living.LivingDropsEvent(zombie,
                h.getLevel().damageSources().playerAttack(p), drops, true));
        int beads = 0, flesh = 0;
        for (net.minecraft.world.entity.item.ItemEntity d : drops) {
            if (d.getItem().is(bead)) beads += d.getItem().getCount();
            else flesh += d.getItem().getCount();
        }
        h.assertTrue(beads == 8, "four beads at grade 2 drop four more: " + beads);
        h.assertTrue(flesh == 2, "what isn't coin is left alone: " + flesh);

        Zombie plain = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 3, 2, 3);
        java.util.List<net.minecraft.world.entity.item.ItemEntity> plainDrops = new java.util.ArrayList<>();
        plainDrops.add(new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), plain.getX(), plain.getY(), plain.getZ(),
                new net.minecraft.world.item.ItemStack(bead, 4)));
        new OilVerbs().onDrops(new net.neoforged.neoforge.event.entity.living.LivingDropsEvent(plain,
                h.getLevel().damageSources().playerAttack(p), plainDrops, true));
        h.assertTrue(plainDrops.size() == 1, "an ungilded kill drops no more coin");
        h.succeed();
    }

    /** The fauna-drop brews (#1133): blink steps the drinker the way they look; a thrown wither curse withers. */
    @GameTest(template = "empty")
    public static void blinkStepsAndTheWitherCurseWithers(GameTestHelper h) {
        ServerPlayer p = SpellcraftTestKit.caster(h, "alchemy-blink");
        p.setYRot(0);   // facing south, +z
        p.setXRot(0);
        double z = p.getZ();
        h.assertTrue(AlchemyInstants.run(p, "blink", 1), "blink found a spot to step to");
        h.assertTrue(p.getZ() - z > 2, "blink stepped the drinker forward: " + (p.getZ() - z));
        Sheep sheep = h.spawnWithNoFreeWill(EntityType.SHEEP, 1, 2, 1);
        AlchemyEffects.applyOne(sheep, AlchemyTables.effect("wither_curse"), 1, AlchemyFinish.stats(List.of(), false), false, true);
        h.assertTrue(sheep.hasEffect(MobEffects.WITHER), "a wither curse withers what it strikes");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void thrownTonicsWorkOnCreatures(GameTestHelper h) {
        Sheep sheep = h.spawnWithNoFreeWill(EntityType.SHEEP, 1, 2, 1);
        Zombie zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 3, 2, 3);
        AlchemyFinish.Stats plain = AlchemyFinish.stats(List.of(), false);
        AlchemyEffects.applyOne(sheep, AlchemyTables.effect("molting_tonic"), 1, plain, false, true);
        h.assertTrue(sheep.isSheared(), "a molting tonic sheds the sheep's wool");
        h.assertFalse(teleportRefused(zombie), "a free zombie can teleport");
        AlchemyEffects.applyOne(zombie, AlchemyTables.effect(DraughtVerbs.BINDING), 1, plain, false, true);
        h.assertTrue(teleportRefused(zombie), "a binding curse holds a struck creature");
        h.succeed();
    }

    /** #1029: turnabout readies a breeder resting after a birth; a calf stays a calf. */
    @GameTest(template = "empty")
    public static void turnaboutReadiesARestingBreeder(GameTestHelper h) {
        Cow cow = h.spawnWithNoFreeWill(EntityType.COW, 1, 2, 1);
        Cow calf = h.spawnWithNoFreeWill(EntityType.COW, 3, 2, 3);
        cow.setAge(6000);
        calf.setAge(-24000);
        AlchemyFinish.Stats plain = AlchemyFinish.stats(List.of(), false);
        AlchemyEffects.applyOne(cow, AlchemyTables.effect("turnabout_draught"), 1, plain, false, true);
        AlchemyEffects.applyOne(calf, AlchemyTables.effect("turnabout_draught"), 1, plain, false, true);
        h.assertTrue(cow.getAge() == 0, "a turnabout tonic ends the cow's rest after breeding");
        h.assertTrue(calf.isBaby(), "a turnabout tonic doesn't grow a calf");
        h.succeed();
    }
}
