package com.cybersicilian.exile_tinkers.bridge.gembonus;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * One test per custom gem bonus type (#1511, {@link GemBonuses}): a test gem of each kind
 * ({@code data/exile_tinkers/gems/test/}) set in an iron helmet changes the game the way its row says.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class GemBonusesGameTest {
    private GemBonusesGameTest() {
    }

    @GameTest(template = "empty")
    public static void effectWardRefusesTheEffect(GameTestHelper helper) {
        ServerPlayer bare = player(helper, "[Bare]");
        bare.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.WITHER, 100));
        helper.assertTrue(bare.hasEffect(MobEffects.WITHER), "without the gem Wither lands");
        ServerPlayer warded = wearing(helper, "effect_ward");
        warded.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.WITHER, 100));
        helper.assertTrue(!warded.hasEffect(MobEffects.WITHER), "the ward refuses Wither");
        warded.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.POISON, 100));
        helper.assertTrue(warded.hasEffect(MobEffects.POISON), "an unlisted effect still lands");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wornEffectIsPresent(GameTestHelper helper) {
        ServerPlayer p = wearing(helper, "worn_effect");
        GemBonuses.pass(p);
        helper.assertTrue(p.hasEffect(MobEffects.NIGHT_VISION), "Night Vision while the gem is worn");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void byDaylightTurnsWithTheSun(GameTestHelper helper) {
        ServerPlayer p = wearing(helper, "by_daylight");
        double armor = p.getAttributeValue(Attributes.ARMOR);
        double attack = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
        // Level.isDay reads the sky's darkness, which the level works out once a tick from the clock: a clock set
        // mid-tick is still the old sky until it is worked out again, so the test does that itself.
        ServerLevel level = helper.getLevel();
        long was = level.getDayTime();
        try {
            level.setDayTime(1000);
            level.updateSkyBrightness();
            GemBonuses.pass(p);
            helper.assertTrue(p.getAttributeValue(Attributes.ATTACK_DAMAGE) == attack + 2 && p.getAttributeValue(Attributes.ARMOR) == armor,
                    "by day: attack damage up, armour as it was");
            level.setDayTime(18000);
            level.updateSkyBrightness();
            GemBonuses.pass(p);
            helper.assertTrue(p.getAttributeValue(Attributes.ARMOR) == armor + 2 && p.getAttributeValue(Attributes.ATTACK_DAMAGE) == attack,
                    "by night: armour up, attack damage as it was");
        } finally {
            level.setDayTime(was);
            level.updateSkyBrightness();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sightDrops(GameTestHelper helper) {
        Zombie watcher = helper.spawn(EntityType.ZOMBIE, 1, 1, 1);
        helper.assertTrue(GemBonuses.sightFactor(watcher, player(helper, "[Seen]")) == 1, "no gem, no change");
        double f = GemBonuses.sightFactor(watcher, wearing(helper, "sight"));
        helper.assertTrue(f == 0.5, "the gem halves how well mobs notice, got " + f);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void auraHelpsTheTamedWhenHurt(GameTestHelper helper) {
        ServerPlayer p = wearing(helper, "aura");
        Wolf wolf = helper.spawn(EntityType.WOLF, 1, 1, 1);
        wolf.tame(p);
        p.setPos(wolf.position());
        WornGems.of(p, AuraBonus.class).forEach(w -> w.gem().doPostHurt(p, p.damageSources().generic()));
        helper.assertTrue(wolf.hasEffect(MobEffects.REGENERATION), "the tamed wolf regenerates when its owner is hurt");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void calmKeepsNeutralMobsOff(GameTestHelper helper) {
        Wolf wild = helper.spawn(EntityType.WOLF, 1, 1, 1);
        wild.setTarget(player(helper, "[Bare]"));
        helper.assertTrue(wild.getTarget() != null, "without the gem the wolf takes the player as its target");
        Wolf other = helper.spawn(EntityType.WOLF, 2, 1, 1);
        other.setTarget(wearing(helper, "calm"));
        helper.assertTrue(other.getTarget() == null, "with the gem the neutral wolf stays calm");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void mountWardShieldsMountAndRider(GameTestHelper helper) {
        // A logged-in player: NeoForge's FakePlayer.startRiding returns false whatever is asked, so the fake wearer
        // never mounted (rerun pass 4, 2026-12-14: no mount event cancelled, the horse alive and in the level).
        ServerPlayer p = MockPlayers.join(helper, "mount_ward");
        Horse horse = null;
        try {
            wear(helper, p, "mount_ward");
            horse = helper.spawn(EntityType.HORSE, 1, 1, 1);
            p.teleportTo(horse.getX(), horse.getY(), horse.getZ());
            boolean mounted = p.startRiding(horse, true);
            // A forced mount is refused only by a cancelled EntityMountEvent or a vehicle that takes no rider, so the
            // message says whether it was the event (the first run on the Mac, 2026-12-14, failed here without saying).
            helper.assertTrue(mounted, "the wearer mounts (a mount event is cancelled: "
                    + (!mounted && NeoForge.EVENT_BUS.post(new EntityMountEvent(p, horse, helper.getLevel(), true)).isCanceled())
                    + ", the horse is alive: " + horse.isAlive()
                    + ", in the level: " + (helper.getLevel().getEntity(horse.getUUID()) == horse) + ")");
            float before = horse.getHealth();
            horse.hurt(horse.damageSources().generic(), 10F);
            helper.assertTrue(Math.abs(before - horse.getHealth() - 5F) < 0.01F, "the mount takes half the harm, lost " + (before - horse.getHealth()));
            p.stopRiding();
            helper.assertTrue(p.isPassenger(), "an unsneaking wearer isn't thrown");
        } finally {
            // The ward holds an unsneaking rider on a living mount: the horse goes first, then the player logs out.
            if (horse != null) horse.discard();
            MockPlayers.leave(p);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stormCallCallsLightning(GameTestHelper helper) {
        ServerPlayer p = wearing(helper, "storm_call");
        Zombie target = helper.spawn(EntityType.ZOMBIE, 1, 1, 1);
        AABB around = target.getBoundingBox().inflate(4);
        ServerLevel level = helper.getLevel();
        var at = p.blockPosition();
        boolean local = Sky.local(level);
        boolean struck;
        try {
            if (local) Sky.clearStorms(level, at);
            else {
                level.setWeatherParameters(0, 2000, true, false);
                level.setThunderLevel(0);
            }
            helper.assertFalse(Sky.thunderingNear(level, at), "no thunder over the player");
            NeoForge.EVENT_BUS.post(new CriticalHitEvent(p, target, 1.5F, true));
            helper.assertTrue(level.getEntitiesOfClass(LightningBolt.class, around).isEmpty(), "no lightning in fair or rain");
            if (local) Sky.summonThunder(level, at);
            else {
                level.setWeatherParameters(0, 2000, true, true);
                level.setRainLevel(1);
                level.setThunderLevel(1);
            }
            helper.assertTrue(Sky.thunderingNear(level, at), "the storm is overhead");
            NeoForge.EVENT_BUS.post(new CriticalHitEvent(p, target, 1.5F, true));
            struck = !level.getEntitiesOfClass(LightningBolt.class, around).isEmpty();
        } finally {
            if (local) Sky.clearStorms(level, at);
            else {
                level.setThunderLevel(0);
                level.setRainLevel(0);
                level.setWeatherParameters(0, 0, false, false);
            }
            level.getEntitiesOfClass(LightningBolt.class, around).forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.assertTrue(struck, "a crit in a thunderstorm calls lightning");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void skillXpIsFaster(GameTestHelper helper) {
        helper.assertTrue(GemBonuses.skillXpFactor(player(helper, "[Bare]")) == 1, "no gem, no boost");
        double f = GemBonuses.skillXpFactor(wearing(helper, "skill_xp"));
        helper.assertTrue(Math.abs(f - 1.25) < 1e-6, "the gem adds a quarter, got " + f);
        helper.succeed();
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
    }

    /** A player in an iron helmet with the named test gem set in it. */
    private static ServerPlayer wearing(GameTestHelper helper, String gem) {
        return wear(helper, player(helper, "[" + gem + "]"), gem);
    }

    /** Stands {@code p} in the test and puts the helmet on them. */
    private static ServerPlayer wear(GameTestHelper helper, ServerPlayer p, String gem) {
        p.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 1.5)));
        var holder = GemRegistry.INSTANCE.getValue(ResourceLocation.fromNamespaceAndPath(ExileTinkers.MODID, "test/" + gem));
        helper.assertTrue(holder != null, "test gem " + gem + " is loaded");
        ItemStack helmet = new ItemStack(Items.IRON_HELMET);
        SocketHelper.setSockets(helmet, 1);
        ItemStack set = SocketHelper.socketGemInItem(helmet, GemRegistry.createGemStack(holder, Purity.NORMAL));
        helper.assertTrue(!set.isEmpty(), "the " + gem + " gem sets in an iron helmet");
        p.setItemSlot(EquipmentSlot.HEAD, set);
        return p;
    }
}
