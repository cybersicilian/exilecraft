package com.cybersicilian.exile_core.critters;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.bestiary.CritterCatch;
import com.cybersicilian.exile_core.gametest.Arena;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The butterfly net on every critter ({@link CritterNet}): a frog is netted whole, studied once, and let go again with
 * the net given back; a plain net can't hold a creature that doesn't burn; a netted cod goes straight into the water
 * bucket in the other hand. The dev run has no Bok's, so a stick stands in for the net, and these call the rules the
 * swing calls.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CritterNetGameTest {
    private static final ResourceLocation FROG = ResourceLocation.withDefaultNamespace("frog");

    private CritterNetGameTest() {}

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "net-test"));
        Vec3 at = helper.absoluteVec(new Vec3(1.5, 2, 1.5));
        p.moveTo(at.x, at.y, at.z, 0f, 0f);
        return p;
    }

    private static AABB area(GameTestHelper helper) {
        return new AABB(helper.absolutePos(new BlockPos(-3, 0, -3))).minmax(new AABB(helper.absolutePos(new BlockPos(5, 6, 5))));
    }

    @GameTest(template = "empty")
    public static void aNetHoldsAFrogAndLetsItGo(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            ServerPlayer p = player(helper);
            Frog frog = helper.spawn(EntityType.FROG, new BlockPos(1, 2, 3));
            frog.setNoAi(true);
            if (!CritterNet.catchable(p, frog)) {
                helper.fail("A frog is a critter by its bestiary page, so a net should catch it");
                return;
            }
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            CritterCatch.watch(p, frog);
            if (!CritterNet.take(p, p.getMainHandItem(), frog)) {
                helper.fail("The net should have taken the frog");
                return;
            }
            helper.runAfterDelay(2, () -> {
                NettedCritterItem.Netted netted = p.getMainHandItem().get(CritterNet.NETTED.get());
                if (netted == null || !frog.isRemoved()) helper.fail("The frog should be gone from the world and held in the net");
                else if (!"minecraft:frog".equals(netted.entity().copyTag().getString("id"))) helper.fail("The net holds " + netted.entity());
                else if (Bestiary.studies(p).count(FROG) != 1) helper.fail("A netted frog should be one study, got " + Bestiary.studies(p).count(FROG));
                else if (!CritterNet.release(p, InteractionHand.MAIN_HAND) || !p.getMainHandItem().is(Items.STICK))
                    helper.fail("Letting it go should give the empty net back, got " + p.getMainHandItem());
                else if (helper.getLevel().getEntitiesOfClass(Frog.class, area(helper)).size() != 1)
                    helper.fail("The frog should be back in the world, once");
                else helper.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void aPlainNetCantHoldAFieryCreature(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            ServerPlayer p = player(helper);
            MagmaCube cube = helper.spawn(EntityType.MAGMA_CUBE, new BlockPos(1, 2, 3));
            cube.setNoAi(true);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            if (CritterNet.take(p, p.getMainHandItem(), cube)) helper.fail("A plain net should not hold a creature that doesn't burn");
            else if (cube.isRemoved() || p.getMainHandItem().has(CritterNet.NETTED.get())) helper.fail("The cube should still be free");
            else helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aNettedCodGoesIntoTheBucketInTheOtherHand(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            ServerPlayer p = player(helper);
            Cod cod = helper.spawn(EntityType.COD, new BlockPos(1, 2, 3));
            cod.setNoAi(true);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.WATER_BUCKET));
            if (!CritterNet.take(p, p.getMainHandItem(), cod) || !CritterNet.release(p, InteractionHand.MAIN_HAND)) {
                helper.fail("The net should take the cod and let it go");
                return;
            }
            if (!p.getOffhandItem().is(Items.COD_BUCKET)) helper.fail("The cod should be in the bucket, got " + p.getOffhandItem());
            else if (!p.getMainHandItem().is(Items.STICK)) helper.fail("The empty net should be back in hand");
            else helper.succeed();
        });
    }
}
