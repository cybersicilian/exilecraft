package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The class accessories' verbs (#2985): the pommel strike breaks a drawn bow, the gorget holds a challenged mob, the
 * satchel brings arrows back from a block and from a foe. The bandolier's throw needs a knife mod: Exile Tinkers tests
 * it. Each accessory is worn in the chest slot here, which counts as worn ({@code NicheActs.wears}) without Curios.
 */
@PrefixGameTestTemplate(false)
public final class ClassAccessoriesGameTest {
    private ClassAccessoriesGameTest() {}

    /** A fresh fake player in the test's space wearing {@code accessory}. */
    private static ServerPlayer wearer(GameTestHelper h, Item accessory) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "class-accessory"));
        for (EquipmentSlot slot : EquipmentSlot.values()) p.setItemSlot(slot, ItemStack.EMPTY);
        p.getInventory().clearContent();
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(accessory));
        Vec3 at = h.absoluteVec(new Vec3(1.5, 1, 1.5));
        p.moveTo(at.x, at.y, at.z);
        return p;
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void theFourGoInThePool(GameTestHelper h) {
        for (Item i : new Item[]{ClassAccessories.WEIGHTED_POMMEL.get(), ClassAccessories.CHALLENGE_GORGET.get(),
                ClassAccessories.FLETCHERS_SATCHEL.get(), ClassAccessories.KNIFE_BANDOLIER.get()}) {
            h.assertTrue(AccessoryPool.fits(new ItemStack(i)), i + " is worn in the accessory pool");
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void aSneakingPommelStrikeBreaksADrawnBow(GameTestHelper h) {
        ServerPlayer p = wearer(h, ClassAccessories.WEIGHTED_POMMEL.get());
        Zombie archer = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 1, 1));
        archer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        archer.startUsingItem(InteractionHand.MAIN_HAND);
        h.assertTrue(archer.isUsingItem(), "the zombie draws its bow");

        archer.hurt(p.damageSources().playerAttack(p), 1);
        h.assertTrue(archer.isUsingItem(), "a standing hit doesn't break the draw");
        archer.invulnerableTime = 0;
        p.setPose(Pose.CROUCHING);
        archer.hurt(p.damageSources().playerAttack(p), 1);
        h.assertFalse(archer.isUsingItem(), "a sneaking hit with the pommel worn breaks it");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void aChallengedMobKeepsToTheChallenger(GameTestHelper h) {
        ServerPlayer p = wearer(h, ClassAccessories.CHALLENGE_GORGET.get());
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 1, 1));
        Villager v = h.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(3, 1, 3));
        z.setTarget(v);
        h.assertTrue(ClassAccessories.challenge(p, z), "a blocked blow with the gorget worn is a challenge");
        h.assertTrue(z.getTarget() == p, "the zombie turns onto the challenger");
        z.setTarget(v);
        h.assertTrue(z.getTarget() == p, "and can't turn away while the challenge holds");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void theSatchelBringsArrowsBack(GameTestHelper h) {
        ServerPlayer p = wearer(h, ClassAccessories.FLETCHERS_SATCHEL.get());
        Arrow loose = new Arrow(h.getLevel(), p, new ItemStack(Items.ARROW), null);
        loose.pickup = AbstractArrow.Pickup.ALLOWED;
        loose.setNoPhysics(true);   // at rest: vanilla's pickup takes an arrow in a block or one with no physics
        loose.setDeltaMovement(Vec3.ZERO);
        Vec3 near = h.absoluteVec(new Vec3(3.5, 1, 1.5));
        loose.moveTo(near.x, near.y, near.z);
        h.getLevel().addFreshEntity(loose);
        Zombie foe = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 3));
        FletchersSatchel.stick(foe, p, new ItemStack(Items.ARROW));

        int back = FletchersSatchel.gather(p);
        h.assertTrue(back == 2, "one arrow from the ground and one out of the zombie, got " + back);
        h.assertTrue(p.getInventory().countItem(Items.ARROW) == 2, "both are in the bag");
        h.assertTrue(loose.isRemoved(), "the loose arrow is gone from the ground");
        h.assertTrue(FletchersSatchel.gather(p) == 0, "nothing is left to gather");
        h.succeed();
    }
}
