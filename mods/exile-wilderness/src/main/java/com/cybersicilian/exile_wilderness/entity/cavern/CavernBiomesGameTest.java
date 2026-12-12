package com.cybersicilian.exile_wilderness.entity.cavern;

import com.cybersicilian.exile_core.loot.find.FindBlock;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.block.CavernStones;
import com.cybersicilian.exile_wilderness.block.cavern.CavernCouchBlock;
import com.cybersicilian.exile_wilderness.block.cavern.CavernFurniture;
import com.cybersicilian.exile_wilderness.block.cavern.CavernPedestalBlockEntity;
import com.cybersicilian.exile_wilderness.block.cavern.CavernTableBlock;
import com.cybersicilian.exile_wilderness.entity.WildEntities;
import com.cybersicilian.exile_wilderness.world.cavern.CavernChamberFeature;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * End-to-end GameTests for the Larvikite Caverns and Marble Galleries:
 * connecting furniture, pedestal display &amp; {@code KeepsState} spill rules, the four cavern guardians' verbs
 * (Shell Curl + pickaxe crack, frontal guard cone, javelin volley, gaze-avertable petrification), and chamber builders
 * placing Exile Core finds instead of chests.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class CavernBiomesGameTest {
    private CavernBiomesGameTest() {
    }

    private static ServerPlayer fakePlayer(GameTestHelper h, String name, double rx, double ry, double rz) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        Vec3 at = h.absoluteVec(new Vec3(rx, ry, rz));
        p.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        return p;
    }

    @GameTest(template = "empty")
    public static void couchAndTableConnectAcrossNeighbors(GameTestHelper h) {
        BlockPos left = new BlockPos(1, 2, 2);
        BlockPos mid = new BlockPos(2, 2, 2);
        BlockPos right = new BlockPos(3, 2, 2);
        // Facing SOUTH: viewed from front (south looking north), left is WEST (x=1), middle x=2, right EAST (x=3)
        h.setBlock(left, CavernFurniture.MARBLE_KLINE.get().defaultBlockState().setValue(CavernCouchBlock.FACING, Direction.SOUTH));
        h.setBlock(mid, CavernFurniture.MARBLE_KLINE.get().defaultBlockState().setValue(CavernCouchBlock.FACING, Direction.SOUTH));
        h.setBlock(right, CavernFurniture.MARBLE_KLINE.get().defaultBlockState().setValue(CavernCouchBlock.FACING, Direction.SOUTH));
        // Trigger shape updates across the span
        h.setBlock(mid, h.getBlockState(mid).updateShape(Direction.WEST, h.getBlockState(left), h.getLevel(), h.absolutePos(mid), h.absolutePos(left))
                .updateShape(Direction.EAST, h.getBlockState(right), h.getLevel(), h.absolutePos(mid), h.absolutePos(right)));
        h.assertTrue(h.getBlockState(mid).getValue(CavernCouchBlock.PART) == CavernCouchBlock.Part.MIDDLE,
                "centre kline span should resolve to MIDDLE");

        BlockPos t1 = new BlockPos(1, 2, 4);
        BlockPos t2 = new BlockPos(2, 2, 4);
        h.setBlock(t1, CavernFurniture.LARVIKITE_TABLE.get().defaultBlockState());
        h.setBlock(t2, CavernFurniture.LARVIKITE_TABLE.get().defaultBlockState());
        h.setBlock(t1, h.getBlockState(t1).updateShape(Direction.EAST, h.getBlockState(t2), h.getLevel(), h.absolutePos(t1), h.absolutePos(t2)));
        h.assertTrue(h.getBlockState(t1).getValue(CavernTableBlock.EAST), "adjacent larvikite table should connect EAST");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void pedestalDisplaysItemAndHonorsKeepsStateSpill(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, CavernFurniture.LARVIKITE_PEDESTAL.get().defaultBlockState());
        BlockPos abs = h.absolutePos(pos);
        if (!(h.getLevel().getBlockEntity(abs) instanceof CavernPedestalBlockEntity be)) {
            h.fail("missing CavernPedestalBlockEntity");
            return;
        }
        h.assertTrue(be.spilledKeys().contains("Item"), "pedestal must declare Item in spilledKeys() for KeepsState");
        be.setItem(new ItemStack(CavernStones.LARVIKITE_CORE.get()));
        h.assertTrue(be.item().is(CavernStones.LARVIKITE_CORE.get()), "pedestal should hold Larvikite Core");
        h.setBlock(pos, Blocks.AIR.defaultBlockState());
        boolean spilled = !h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new AABB(abs).inflate(1.5), e -> e.getItem().is(CavernStones.LARVIKITE_CORE.get())).isEmpty();
        h.assertTrue(spilled, "breaking an occupied pedestal should spill its displayed item once");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void elementalShellDeflectsArrowsAndPickaxeCracksIt(GameTestHelper h) {
        LarvikiteElemental el = h.spawnWithNoFreeWill(WildEntities.LARVIKITE_ELEMENTAL.get(), new BlockPos(2, 2, 2));
        el.enterShell();
        h.assertTrue(el.shelled(), "elemental should be shelled");

        Arrow arrow = new Arrow(EntityType.ARROW, h.getLevel());
        h.assertFalse(el.hurt(h.getLevel().damageSources().arrow(arrow, null), 6.0F),
                "shelled elemental should deflect projectiles");
        h.assertTrue(el.shelled(), "shell stays closed against arrows");

        ServerPlayer miner = fakePlayer(h, "larvikite-miner", 2.5, 2.0, 3.5);
        miner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        el.hurt(h.getLevel().damageSources().playerAttack(miner), 5.0F);
        h.assertFalse(el.shelled(), "pickaxe blow should pry and shatter the shell open");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void golemFrontalGuardBlocksFrontNotRear(GameTestHelper h) {
        LarvikiteGolem golem = h.spawnWithNoFreeWill(WildEntities.LARVIKITE_GOLEM.get(), new BlockPos(3, 2, 3));
        golem.setYRot(0.0F);
        golem.yBodyRot = 0.0F; // facing +Z
        golem.raiseGuard();

        Vec3 frontPos = golem.position().add(0.0, 0.0, 3.0);
        Vec3 rearPos = golem.position().add(0.0, 0.0, -3.0);
        h.assertTrue(golem.isInFrontalCone(frontPos), "position ahead of golem should lie inside frontal guard cone");
        h.assertFalse(golem.isInFrontalCone(rearPos), "position behind golem should bypass frontal guard cone");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void hopliteHurlsThrownJavelin(GameTestHelper h) {
        Hoplite hoplite = h.spawnWithNoFreeWill(WildEntities.HOPLITE.get(), new BlockPos(1, 2, 1));
        Zombie dummy = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 2, 1));
        hoplite.performRangedAttack(dummy, 1.0F);
        List<ThrownJavelin> javelins = h.getLevel().getEntitiesOfClass(ThrownJavelin.class,
                new AABB(h.absolutePos(new BlockPos(1, 2, 1))).inflate(6.0));
        h.assertFalse(javelins.isEmpty(), "Hoplite ranged attack should launch a ThrownJavelin projectile");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void gorgonPetrifiesOnlyViewersMeetingHerEyes(GameTestHelper h) {
        Gorgon gorgon = h.spawnWithNoFreeWill(WildEntities.GORGON.get(), new BlockPos(4, 2, 4));
        Zombie staring = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 1));
        staring.setYRot(0.0F); // looking +Z straight toward (4, 2, 4)
        staring.setXRot(0.0F);
        staring.yHeadRot = 0.0F;

        Zombie averted = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 7));
        averted.setYRot(0.0F); // looking +Z away from (4, 2, 4)
        averted.setXRot(0.0F);
        averted.yHeadRot = 0.0F;

        h.assertTrue(Gorgon.isViewerMeetingGaze(staring, gorgon), "viewer facing the Gorgon meets her gaze");
        h.assertFalse(Gorgon.isViewerMeetingGaze(averted, gorgon), "viewer turned away averts her gaze");

        gorgon.fireGaze();
        h.assertTrue(Gorgon.isPetrified(staring), "staring viewer should be petrified");
        h.assertFalse(Gorgon.isPetrified(averted), "averted viewer should remain unpetrified");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void chambersBuildMasonryAndExileFindsWithoutChests(GameTestHelper h) {
        BlockPos center = h.absolutePos(new BlockPos(5, 3, 5));
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                h.getLevel().setBlock(center.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        h.assertTrue(CavernChamberFeature.buildLarvikiteShrine(h.getLevel(), center, h.getLevel().random),
                "larvikite shrine should build cleanly");
        boolean foundFind = false;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-4, -1, -4), center.offset(4, 4, 4))) {
            h.assertFalse(h.getLevel().getBlockState(p).is(Blocks.CHEST), "shrine must place no vanilla chest (#3322)");
            if (h.getLevel().getBlockState(p).getBlock() instanceof FindBlock) {
                foundFind = true;
            }
        }
        h.assertTrue(foundFind, "larvikite shrine should place an Exile Core FindBlock");
        h.succeed();
    }
}
