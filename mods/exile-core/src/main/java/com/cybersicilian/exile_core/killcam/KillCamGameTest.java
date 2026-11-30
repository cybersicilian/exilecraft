package com.cybersicilian.exile_core.killcam;

import com.cybersicilian.exile.rules.killcam.KillShot.Feat;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Real blows on real zombies: a 55-block arrow to the head is a kill shot, a sword at arm's length is not, a mid-air
 * blow that one-shots a 100-health zombie is, and the same blow while another zombie hunts the killer sends nothing.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class KillCamGameTest {
    private static final BlockPos SPOT = new BlockPos(1, 2, 1);
    private static final GameProfile ARCHER =
            new GameProfile(UUID.fromString("c0a71e00-0000-4000-8000-0000000c4111"), "killcam_test");

    private KillCamGameTest() {}

    /** The one cached archer, with no streak: a batch's tests run side by side, so earlier kills would count. */
    private static ServerPlayer archer(GameTestHelper helper, Vec3 at) {
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(), ARCHER);
        KillCams.forgetStreak(p.getUUID());
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.moveTo(at.x, at.y, at.z);
        p.setOnGround(true);
        p.fallDistance = 0;
        return p;
    }

    private static Zombie zombie(GameTestHelper helper, BlockPos rel) {
        Zombie z = helper.spawn(EntityType.ZOMBIE, rel);
        z.setNoAi(true);
        return z;
    }

    /** Lands an arrow flying west into the zombie's head and judges the kill as the death event would. */
    private static Optional<KillCams.Shot> arrowToTheHead(GameTestHelper helper, ServerPlayer archer, Zombie z) {
        Arrow arrow = new Arrow(helper.getLevel(), archer, new ItemStack(Items.ARROW), null);
        arrow.setPos(z.getX() + 1.2, z.getEyeY(), z.getZ());
        arrow.setDeltaMovement(-2.5, 0, 0);
        DamageSource source = helper.getLevel().damageSources().arrow(arrow, archer);
        z.hurt(source, 1000.0F);
        return KillCams.shoot(archer, z, source);
    }

    @GameTest(template = "empty")
    public static void aLongHeadshotIsAKillShot(GameTestHelper helper) {
        Zombie z = zombie(helper, SPOT);
        ServerPlayer p = archer(helper, z.position().add(55, 0, 0));
        Optional<KillCams.Shot> shot = arrowToTheHead(helper, p, z);
        if (shot.isEmpty()) {
            helper.fail("A 55-block arrow to the head was not a kill shot");
            return;
        }
        KillCams.Shot s = shot.get();
        if (s.headline() != Feat.LONG_SHOT || !s.has(Feat.HEADSHOT) || Math.round(s.distance()) != 55) {
            helper.fail("Expected a 55 m long shot with a headshot, got " + s.headline() + " feats " + s.feats()
                    + " at " + s.distance());
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aSwordAtArmsLengthIsNot(GameTestHelper helper) {
        Zombie z = zombie(helper, SPOT);
        ServerPlayer p = archer(helper, z.position().add(1.5, 0, 0));
        DamageSource source = helper.getLevel().damageSources().playerAttack(p);
        z.hurt(source, 1000.0F);
        if (KillCams.shoot(p, z, source).isPresent()) helper.fail("An ordinary melee kill was a kill shot");
        else helper.succeed();
    }

    /** A mid-air blow that kills a 100-health zombie from full: a kill shot (one blow, from the air). */
    private static Optional<KillCams.Shot> smash(GameTestHelper helper, boolean hunted) {
        Zombie z = zombie(helper, SPOT);
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        z.setHealth(100);
        ServerPlayer p = archer(helper, z.position().add(1.5, 1.5, 0));
        p.setOnGround(false);
        p.fallDistance = 5;
        Zombie other = null;
        if (hunted) {
            other = zombie(helper, SPOT.east(3));
            other.setTarget(p);
        }
        DamageSource source = helper.getLevel().damageSources().playerAttack(p);
        z.hurt(source, 1000.0F);
        Optional<KillCams.Shot> shot = KillCams.shoot(p, z, source);
        if (other != null) other.discard();
        return shot;
    }

    @GameTest(template = "empty")
    public static void aSmashFromTheAirOneShottingABigMob(GameTestHelper helper) {
        Optional<KillCams.Shot> shot = smash(helper, false);
        if (shot.isEmpty() || shot.get().headline() != Feat.ONE_BLOW || !shot.get().has(Feat.AERIAL))
            helper.fail("Expected a one-blow kill shot from the air, got " + shot);
        else helper.succeed();
    }

    @GameTest(template = "empty")
    public static void notWhileTheFightGoesOn(GameTestHelper helper) {
        if (smash(helper, true).isPresent()) helper.fail("A kill shot was sent while another zombie was hunting the killer");
        else helper.succeed();
    }
}
