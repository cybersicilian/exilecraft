package com.cybersicilian.exile_tinkers.gunsmith;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Gun perks (#609) on a real Iron's Arms musket, headless with {@code ORG_GRADLE_PROJECT_withGuns=true} (skipped
 * without it): a silver round seats, a second ammo perk does not, and the musket's rounds then hit a zombie half
 * again as hard and a cow no harder; taking the perk out puts it back to plain. Kill Clip's window opens on a kill
 * and shuts after {@link GunPerks#KILL_WINDOW} ticks. The third test reads the perks that weigh the hit itself (Riot,
 * Aqua, Gutshot Straight, Killing Tally, Target Lock, Fair Means, Field Doctor), the shot perks (Desperado, High
 * Impact Reserves), the Brain Storm and One-Two Punch windows and the runs behind them, with no gun mod needed.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class GunPerksGameTest {
    private GunPerksGameTest() {
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    @GameTest(template = "empty")
    public static void silverRoundHitsTheUndead(GameTestHelper helper) {
        if (!ModList.get().isLoaded("irons_artifice")) {
            helper.succeed();
            return;
        }
        ItemStack musket = new ItemStack(item("irons_artifice:musket"));
        ItemStack silver = new ItemStack(item("exile_tinkers:silver_round"));
        ItemStack jhp = new ItemStack(item("exile_tinkers:jhp_round"));
        GunPerks perks = (GunPerks) com.cybersicilian.exile_tinkers.vise.Vise.fitter(musket, silver).orElse(null);
        if (perks == null || !perks.seat(musket, silver, null)) {
            helper.fail("a silver round did not seat in a musket");
            return;
        }
        if (perks.fits(musket, jhp)) {
            helper.fail("a second ammo perk fitted beside the silver round");
            return;
        }
        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, 3, 2, 1);
        if (Math.abs(GunPerks.damage(musket, zombie) - 1.5) > 1e-9 || GunPerks.damage(musket, cow) != 1.0) {
            helper.fail("silver round: zombie x" + GunPerks.damage(musket, zombie) + ", cow x" + GunPerks.damage(musket, cow));
            return;
        }
        if (!perks.unseat(musket, null).is(silver.getItem()) || GunPerks.damage(musket, zombie) != 1.0) {
            helper.fail("taking the silver round out did not put the musket back to plain");
            return;
        }
        helper.succeed();
    }

    /** The on-kill path: Kill Clip adds nothing until its shooter kills, then a quarter for the window, then nothing. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void killClipOpensAfterAKill(GameTestHelper helper) {
        if (!ModList.get().isLoaded("irons_artifice")) {
            helper.succeed();
            return;
        }
        ItemStack musket = new ItemStack(item("irons_artifice:musket"));
        ItemStack clip = new ItemStack(item("exile_tinkers:kill_clip"));
        GunPerks perks = (GunPerks) com.cybersicilian.exile_tinkers.vise.Vise.fitter(musket, clip).orElse(null);
        if (perks == null || !perks.seat(musket, clip, null)) {
            helper.fail("a kill clip did not seat in a musket");
            return;
        }
        net.minecraft.server.level.ServerPlayer shooter =
                net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        double before = GunPerks.damage(musket, new GunPerk.Hit(zombie, shooter, false, GunPerks.afterKill(shooter)));
        GunPerks.killed(shooter);
        double after = GunPerks.damage(musket, new GunPerk.Hit(zombie, shooter, false, GunPerks.afterKill(shooter)));
        if (before != 1.0 || Math.abs(after - 1.25) > 1e-9) {
            helper.fail("kill clip: before a kill x" + before + ", after x" + after);
            return;
        }
        helper.runAfterDelay(GunPerks.KILL_WINDOW + 1, () -> {
            if (GunPerks.afterKill(shooter)) {
                helper.fail("the kill window stayed open past " + GunPerks.KILL_WINDOW + " ticks");
            } else {
                helper.succeed();
            }
        });
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    /** The hit-weighing perks against real mobs, and the kill and hit runs that feed Killing Tally and Target Lock. */
    @GameTest(template = "empty")
    public static void perksWeighTheHit(GameTestHelper helper) {
        LivingEntity pillager = helper.spawnWithNoFreeWill(EntityType.PILLAGER, 1, 2, 1);
        LivingEntity cod = helper.spawnWithNoFreeWill(EntityType.COD, 3, 2, 1);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, 5, 2, 1);
        // a mob of its own, not the shared fake player, so the kill clip test's window is not touched
        LivingEntity shooter = helper.spawnWithNoFreeWill(EntityType.SKELETON, 7, 2, 1);
        java.util.function.BiFunction<GunPerk, GunPerk.Hit, Double> x = (p, h) -> p.damage().against(h);
        GunPerk.Hit plainCow = new GunPerk.Hit(cow, shooter, false, false, 0, 0);
        if (!near(x.apply(GunPerk.RIOT_ROUND, new GunPerk.Hit(pillager, shooter, false, false)), 1.3)
                || !near(x.apply(GunPerk.RIOT_ROUND, plainCow), 1.0)) {
            helper.fail("riot round: not x1.3 on a pillager and x1 on a cow");
            return;
        }
        if (!near(x.apply(GunPerk.AQUA_ROUND, new GunPerk.Hit(cod, shooter, false, false)), 1.5)) {
            helper.fail("aqua round: not x1.5 on a cod");
            return;
        }
        if (!near(x.apply(GunPerk.GUTSHOT_STRAIGHT, new GunPerk.Hit(cow, shooter, false, true, 0, 0)), 1.2)
                || !near(x.apply(GunPerk.GUTSHOT_STRAIGHT, plainCow), 1.0)) {
            helper.fail("gutshot straight: not x1.2 on a gut shot only");
            return;
        }
        if (!near(x.apply(GunPerk.KILLING_TALLY, new GunPerk.Hit(cow, shooter, false, false, 3, 0)), 1.3)
                || !near(x.apply(GunPerk.KILLING_TALLY, new GunPerk.Hit(cow, shooter, false, false, 9, 0)), 1.5)) {
            helper.fail("killing tally: not a tenth a kill capped at five");
            return;
        }
        if (!near(x.apply(GunPerk.TARGET_LOCK, new GunPerk.Hit(cow, shooter, false, false, 0, 2)), 1.2)) {
            helper.fail("target lock: not x1.2 on the third hit in a row");
            return;
        }
        if (!near(x.apply(GunPerk.FAIR_MEANS, new GunPerk.Hit(cow, shooter, false, false, 0, 1)), 1.3)
                || !near(x.apply(GunPerk.FAIR_MEANS, new GunPerk.Hit(cow, shooter, false, false, 0, 2)), 1.0)) {
            helper.fail("fair means: not x1.3 on the second hit in a row only");
            return;
        }
        if (GunPerks.ally(plainCow) || !near(x.apply(GunPerk.FIELD_DOCTOR, plainCow), 1.0)) {
            helper.fail("field doctor: a mob shooting a cow counted as a player healing a player");
            return;
        }
        // shot perks: hold after a kill or on the last round, never at idle (so never baked into a build)
        var GF = new Object() {
            double stat(GunPerk p, com.cybersicilian.exile.rules.gunsmithing.GunForm.Shot shot,
                        com.cybersicilian.exile.rules.gunsmithing.GunForm.Stat stat) {
                var c = com.cybersicilian.exile.rules.gunsmithing.GunForm.changes(p.shot(), shot).get(stat);
                return c == null ? 1.0 : c.multiply();
            }
        };
        var idle = com.cybersicilian.exile.rules.gunsmithing.GunForm.Shot.IDLE;
        var blooded = new com.cybersicilian.exile.rules.gunsmithing.GunForm.Shot(false, false, false, 1.0, 0, 0, 10, 1);
        var fire = com.cybersicilian.exile.rules.gunsmithing.GunForm.Stat.FIRE_RATE;
        var dmg = com.cybersicilian.exile.rules.gunsmithing.GunForm.Stat.DAMAGE;
        if (!near(GF.stat(GunPerk.DESPERADO, blooded, fire), 1.3) || !near(GF.stat(GunPerk.DESPERADO, idle, fire), 1.0)
                || !near(GF.stat(GunPerk.HIGH_IMPACT_RESERVES, blooded, dmg), 1.5)
                || !near(GF.stat(GunPerk.HIGH_IMPACT_RESERVES, idle, dmg), 1.0)) {
            helper.fail("shot perks: desperado or high impact reserves held at idle, or not after a kill / on the last round");
            return;
        }
        // windows: a headshot opens Brain Storm, a bayonet blow opens One-Two Punch; neither weighs the other kind of hit
        if (GunPerks.brainStormed(shooter) || GunPerks.punched(shooter)) {
            helper.fail("brain storm or one-two punch open before any hit");
            return;
        }
        GunPerks.brainStorm(new GunPerk.Hit(cow, shooter, true, false, 0, 0));
        GunPerks.punch(new GunPerk.Hit(cow, shooter, false, false, 0, 0, true));
        if (!near(x.apply(GunPerk.BRAIN_STORM, plainCow), 1.25) || !near(x.apply(GunPerk.ONE_TWO_PUNCH, plainCow), 1.3)
                || !near(x.apply(GunPerk.CAST_NO_SHADOWS, plainCow), 1.0)) {
            helper.fail("brain storm / one-two punch windows not open after their hits, or cast no shadows weighed a round");
            return;
        }
        GunPerks.killed(shooter);
        GunPerks.killed(shooter);
        GunPerks.struck(shooter, cow);
        GunPerks.struck(shooter, cow);
        if (GunPerks.streak(shooter) != 2 || GunPerks.chain(shooter, cow) != 2 || GunPerks.chain(shooter, cod) != 0) {
            helper.fail("runs: streak " + GunPerks.streak(shooter) + ", chain on cow " + GunPerks.chain(shooter, cow));
            return;
        }
        helper.succeed();
    }
}
