package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_legends.ExileLegends;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RhevSnapGameTest {
    private RhevSnapGameTest() {}

    private static final class Shopper extends FakePlayer {
        int deaths;
        DamageSource cause;

        Shopper(ServerLevel level, String name) {
            super(level, new GameProfile(UUID.randomUUID(), name));
            getAbilities().instabuild = false;
        }

        @Override public void die(DamageSource source) {
            deaths++;
            cause = source;
        }
    }

    @GameTest(template = "empty", batch = "emporium")
    public static void onlyAttackersDieOnce(GameTestHelper h) {
        var level = h.getLevel();
        var rhev = new RhevBoulEntity(EmporiumInit.RHEV_BOUL.get(), level);
        var actor = new BoulDelegate(HouseOfBoul.DELEGATE.get(), level);
        var melee = new Shopper(level, "Melee");
        var shooter = new Shopper(level, "Shooter");
        var bystander = new Shopper(level, "Bystander");
        var builder = new Shopper(level, "Builder");
        builder.getAbilities().instabuild = true;
        var arrow = new Arrow(level, shooter, new ItemStack(Items.ARROW), null);
        var bans = EmporiumData.get(level.getServer()).bans;

        rhev.hurt(level.damageSources().fall(), 5);
        actor.skipAttackInteraction(bystander);
        rhev.skipAttackInteraction(builder);
        rhev.skipAttackInteraction(melee);
        rhev.skipAttackInteraction(melee);
        rhev.hurt(level.damageSources().arrow(arrow, shooter), 5);
        h.runAfterDelay(RhevSnap.SNAP_TICK + 1, () -> {
            try {
                for (var attacker : List.of(melee, shooter)) {
                    h.assertTrue(attacker.deaths == 1 && !attacker.isAlive(), "One death on the snap");
                    h.assertTrue(attacker.cause.is(DamageTypes.GENERIC_KILL)
                            && attacker.cause.getEntity() == rhev, "Rhev gets credit");
                    h.assertTrue(bans.containsKey(attacker.getUUID()), "Ban preserved");
                }
                for (var shopper : List.of(bystander, builder)) {
                    h.assertTrue(shopper.isAlive() && !bans.containsKey(shopper.getUUID()), "No collateral damage");
                }
                h.assertTrue(rhev.getHealth() == rhev.getMaxHealth() && rhev.getTarget() == null, "Still neutral");
                h.succeed();
            } finally {
                for (var p : List.of(melee, shooter, bystander, builder)) bans.remove(p.getUUID());
            }
        });
    }
}
