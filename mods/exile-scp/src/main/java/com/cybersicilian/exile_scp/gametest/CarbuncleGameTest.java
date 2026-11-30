package com.cybersicilian.exile_scp.gametest;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.ScpRegistry;
import com.cybersicilian.exile_scp.carbuncle.CarbuncleEntity;
import com.cybersicilian.exile_scp.mutation.Mutation;
import com.cybersicilian.exile_scp.mutation.Mutations;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** EX-001 Carbuncle in the world: the grab and the let-go, the crouch and the stomp, feeding, and its mutations. */
@GameTestHolder(ExileScp.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CarbuncleGameTest {
    private static final GameProfile VISITOR =
            new GameProfile(UUID.fromString("ca7b0c1e-0000-4000-8000-0000000000e1"), "carbuncle_test");

    private CarbuncleGameTest() {}

    /** A stone ceiling at y 6 with a carbuncle gripping it, over a stone floor at y 0. */
    private static CarbuncleEntity hang(GameTestHelper h) {
        clear(h, 6);
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                h.setBlock(new BlockPos(x, 6, z), Blocks.STONE);
            }
        }
        CarbuncleEntity c = h.spawn(ScpRegistry.CARBUNCLE.get(), new Vec3(1.5, 6 - 0.626, 1.5));
        c.setNoGravity(true);
        return c;
    }

    private static String state(GameTestHelper h, CarbuncleEntity c) {
        return "carbuncle alive=" + c.isAlive() + " removed=" + c.isRemoved() + " at " + h.relativeVec(c.position())
                + " attached=" + c.attached() + " noGravity=" + c.isNoGravity() + " ticks=" + c.tickCount + " held=" + c.held();
    }

    /**
     * Air over the 3 by 3 test floor below {@code top}. The {@code specimen_cell} template (3 by 12 by 3) keeps the whole
     * setup inside the test's loaded, ticking chunks and inside the barriers the test framework walls it in with.
     */
    static void clear(GameTestHelper h, int top) {
        for (int x = 0; x < 3; x++) for (int y = 1; y < top; y++) for (int z = 0; z < 3; z++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
    }

    /** The blocks between floor and ceiling over the middle, for a failure message. */
    private static String column(GameTestHelper h) {
        StringBuilder s = new StringBuilder();
        for (int y = 1; y < 6; y++) s.append(h.getBlockState(new BlockPos(1, y, 1)).getBlock()).append(' ');
        return s.toString();
    }

    private static Zombie prey(GameTestHelper h) {
        Zombie z = h.spawn(EntityType.ZOMBIE, new Vec3(1.5, 1, 1.5));
        z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        return z;
    }

    private static ServerPlayer visitor(GameTestHelper h, boolean crouching) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), VISITOR);
        Vec3 at = h.absoluteVec(new Vec3(1.5, 1, 1.5));
        p.moveTo(at.x, at.y, at.z);
        p.setShiftKeyDown(crouching);
        p.setPose(crouching ? Pose.CROUCHING : Pose.STANDING);
        return p;
    }

    @GameTest(template = "specimen_cell", timeoutTicks = 200)
    public static void aCarbuncleHaulsAZombieUpAndLetsGoWhenHit(GameTestHelper h) {
        CarbuncleEntity c = hang(h);
        Zombie z = prey(h);
        double startY = z.getY();
        h.startSequence()
                .thenWaitUntil(() -> {
                    if (c.held() != z) h.fail("the carbuncle has not caught the zombie: " + state(h, c) + " zombie " + h.relativeVec(z.position())
                        + " canGrab=" + c.canGrab(z) + " sight=" + c.hasLineOfSight(z) + " column=" + column(h));
                    if (z.getY() < startY + 1.0) h.fail("the zombie has not been lifted");
                })
                .thenExecute(() -> {
                    c.hurt(h.getLevel().damageSources().generic(), 1.0F);
                    if (c.held() != null) h.fail("a hit should make it let go");
                })
                .thenSucceed();
    }

    @GameTest(template = "specimen_cell")
    public static void aCrouchingPlayerIsUnseenAndACrouchingBlowKills(GameTestHelper h) {
        CarbuncleEntity c = hang(h);
        ServerPlayer standing = visitor(h, false);
        if (!c.canGrab(standing)) { h.fail("a standing player should be fair game"); return; }
        ServerPlayer crouching = visitor(h, true);
        if (c.canGrab(crouching)) { h.fail("a crouching player should pass unseen"); return; }
        c.hurt(h.getLevel().damageSources().playerAttack(crouching), 1.0F);
        if (c.isAlive()) { h.fail("a crouching blow should kill it outright"); return; }
        h.succeed();
    }

    @GameTest(template = "specimen_cell")
    public static void arrowsHurtItTwiceAsMuch(GameTestHelper h) {
        CarbuncleEntity c = hang(h);
        float before = c.getHealth();
        ServerPlayer archer = visitor(h, false);
        c.hurt(h.getLevel().damageSources().arrow(null, archer), 3.0F);
        if (Math.abs(before - c.getHealth() - 6.0F) > 0.01F) { h.fail("an arrow for 3 should take 6, took " + (before - c.getHealth())); return; }
        h.succeed();
    }

    @GameTest(template = "specimen_cell", timeoutTicks = 200)
    public static void aFedCarbuncleLeavesPlayersAloneButStillEatsMonsters(GameTestHelper h) {
        CarbuncleEntity c = hang(h);
        ServerPlayer keeper = visitor(h, false);
        keeper.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BEEF, 2));
        c.interact(keeper, InteractionHand.MAIN_HAND);
        if (!c.isSettled()) { h.fail("raw meat should settle it"); return; }
        if (keeper.getMainHandItem().getCount() != 1) { h.fail("feeding should use one meat"); return; }
        if (c.canGrab(keeper)) { h.fail("a settled carbuncle should leave players alone"); return; }
        if (c.removeWhenFarAway(1000)) { h.fail("a settled carbuncle should stay"); return; }
        Zombie z = prey(h);
        h.succeedWhen(() -> { if (c.held() != z) h.fail("a settled carbuncle should still catch monsters: " + state(h, c) + " zombie " + h.relativeVec(z.position())); });
    }

    @GameTest(template = "specimen_cell", timeoutTicks = 200)
    public static void theTaintedFormPoisonsAndShrugsOffFire(GameTestHelper h) {
        Mutation tainted = Mutations.get("exile_scp:tainted");
        if (tainted == null) { h.fail("the tainted mutation did not load"); return; }
        CarbuncleEntity c = hang(h);
        c.setMutation(tainted);
        float before = c.getHealth();
        if (c.hurt(h.getLevel().damageSources().inFire(), 4.0F) || c.getHealth() != before) {
            h.fail("fire should do nothing to the tainted form");
            return;
        }
        // A pig, not a zombie: the undead can't be poisoned.
        Pig pig = h.spawn(EntityType.PIG, new Vec3(1.5, 1, 1.5));
        h.succeedWhen(() -> {
            if (c.held() != pig) h.fail("the tainted carbuncle has not caught the pig: " + state(h, c) + " pig " + h.relativeVec(pig.position()));
            if (!pig.hasEffect(MobEffects.POISON)) h.fail("its grip should poison (pig health " + pig.getHealth() + ")");
        });
    }

    @GameTest(template = "specimen_cell")
    public static void theFungalFormBurnsTwiceAsEasily(GameTestHelper h) {
        Mutation fungal = Mutations.get("exile_scp:fungal");
        if (fungal == null) { h.fail("the fungal mutation did not load"); return; }
        CarbuncleEntity c = hang(h);
        c.setMutation(fungal);
        float before = c.getHealth();
        c.hurt(h.getLevel().damageSources().inFire(), 2.0F);
        if (Math.abs(before - c.getHealth() - 4.0F) > 0.01F) { h.fail("fire for 2 should take 4, took " + (before - c.getHealth())); return; }
        h.succeed();
    }
}
