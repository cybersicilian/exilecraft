package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Pool feats from {@link CreatureFeatVerbs} (#3461), each granted through {@code characters/feats.json} the way a
 * level-up grants it, and played beside a player without it: Honey Hand, Bee Beard, Silk Hand and Mason's Ear.
 * Run alone with {@code EXILE_GAMETEST_BATCHES=perk_verbs}.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CreatureFeatVerbsGameTest {
    private CreatureFeatVerbsGameTest() {}

    /** A joined player at {@code at} holding {@code feats} as level-up picks, their verbs applied. */
    private static ServerPlayer player(GameTestHelper h, String name, BlockPos at, String... feats) {
        ServerPlayer p = MockPlayers.join(h, name);
        p.moveTo(h.absolutePos(at).getCenter());
        for (String feat : feats) ExileXp.of(p).progress().restoreFeat(feat);
        Characters.reapply(p);
        return p;
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void emergencyFoodFeedsTheReserve(GameTestHelper h) {
        ServerPlayer plain = player(h, "fare_plain", new BlockPos(1, 1, 3));
        ServerPlayer eater = player(h, "fare_eater", new BlockPos(3, 1, 3), "chewer", "second_stomach", "bone_cracker");
        MockPlayers.check(h, List.of(plain, eater), () -> {
            for (ServerPlayer p : List.of(plain, eater)) {
                var reserve = ExileXp.of(p).calories();
                reserve.drain(reserve.max());
                for (var item : List.of(Items.BONE, Items.OAK_LEAVES, Items.LEATHER)) {
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, 2));
                    NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickItem(p, InteractionHand.MAIN_HAND));
                    if (p.getMainHandItem().getCount() != (p == plain ? 2 : 1)) return "wrong consumption for " + item;
                }
                if (reserve.calories() != (p == plain ? 0 : 330)) return "emergency food bypassed the calorie reserve";
            }
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void dismountNeedsAnActualRecentRide(GameTestHelper h) {
        h.assertTrue(!WrittenFeatVerbs.recentDismount(200, Long.MIN_VALUE), "never rode");
        h.assertTrue(!WrittenFeatVerbs.recentDismount(200, 201), "future time");
        h.assertTrue(WrittenFeatVerbs.recentDismount(200, 160), "last protected tick");
        h.assertTrue(!WrittenFeatVerbs.recentDismount(201, 160), "window expired");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void finderRecognisesPurseBeads(GameTestHelper h) {
        for (var kind : Purse.Kind.values()) {
            ItemStack bead = Purse.coin(kind, 1);
            if (!bead.isEmpty()) h.assertTrue(CreatureFeatVerbs.coinOrKey(bead), "missing " + kind);
        }
        h.assertTrue(!CreatureFeatVerbs.coinOrKey(new ItemStack(Items.STICK)), "ordinary drops lit up");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void honeyHandTakesTheCombCalmly(GameTestHelper h) {
        ServerPlayer plain = player(h, "honey_plain", new BlockPos(1, 1, 3));
        ServerPlayer sharp = player(h, "honey_sharp", new BlockPos(3, 1, 3), CreatureFeatVerbs.HONEY_HAND);
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(3, 1, 1);
        for (BlockPos at : List.of(a, b)) h.setBlock(at, Blocks.BEEHIVE.defaultBlockState().setValue(BeehiveBlock.HONEY_LEVEL, CreatureFeatVerbs.FULL_HIVE));
        MockPlayers.check(h, List.of(plain, sharp), () -> {
            if (!Characters.has(sharp, CreatureFeatVerbs.HONEY_HAND)) return "the feat's verb did not reach the character";
            for (ServerPlayer p : List.of(plain, sharp)) {
                BlockPos at = h.absolutePos(p == plain ? a : b);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, at,
                        new BlockHitResult(at.getCenter(), Direction.UP, at, false)));
            }
            if (h.getBlockState(a).getValue(BeehiveBlock.HONEY_LEVEL) != CreatureFeatVerbs.FULL_HIVE) return "a bare hand emptied a hive without Honey Hand";
            if (h.getBlockState(b).getValue(BeehiveBlock.HONEY_LEVEL) != 0) return "Honey Hand left the hive full";
            AABB round = new AABB(h.absolutePos(b)).inflate(2);
            if (h.getLevel().getEntitiesOfClass(ItemEntity.class, round, i -> i.getItem().is(Items.HONEYCOMB)).isEmpty()) {
                return "Honey Hand took no comb";
            }
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void beeBeardKeepsBeesOff(GameTestHelper h) {
        ServerPlayer plain = player(h, "beard_plain", new BlockPos(1, 1, 3));
        ServerPlayer sharp = player(h, "beard_sharp", new BlockPos(3, 1, 3), CreatureFeatVerbs.BEE_BEARD);
        Bee bee = h.spawn(EntityType.BEE, new BlockPos(2, 2, 1));
        MockPlayers.check(h, List.of(plain, sharp), () -> {
            bee.setTarget(sharp);
            if (bee.getTarget() != null) return "a bee took a Bee Beard for a target";
            bee.setTarget(plain);
            if (bee.getTarget() != plain) return "a bee no longer targets anyone else";
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void silkHandTakesACobwebWhole(GameTestHelper h) {
        ServerPlayer plain = player(h, "silk_plain", new BlockPos(1, 1, 3));
        ServerPlayer sharp = player(h, "silk_sharp", new BlockPos(3, 1, 3), CreatureFeatVerbs.SILK_HAND);
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(3, 1, 1);
        MockPlayers.check(h, List.of(plain, sharp), () -> {
            for (ServerPlayer p : List.of(plain, sharp)) {
                BlockPos at = h.absolutePos(p == plain ? a : b);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(h.getLevel(), at, Blocks.COBWEB.defaultBlockState(), p));
            }
            AABB nearA = new AABB(h.absolutePos(a)).inflate(1), nearB = new AABB(h.absolutePos(b)).inflate(1);
            if (!h.getLevel().getEntitiesOfClass(ItemEntity.class, nearA, i -> i.getItem().is(Items.COBWEB)).isEmpty()) {
                return "a bare hand took a cobweb whole without Silk Hand";
            }
            if (h.getLevel().getEntitiesOfClass(ItemEntity.class, nearB, i -> i.getItem().is(Items.COBWEB)).isEmpty()) {
                return "Silk Hand did not take the cobweb whole";
            }
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void masonsEarHearsBehindAWall(GameTestHelper h) {
        ServerPlayer plain = player(h, "ear_plain", new BlockPos(1, 1, 3));
        ServerPlayer sharp = player(h, "ear_sharp", new BlockPos(3, 1, 3), CreatureFeatVerbs.MASONS_EAR);
        Arena.open(h, new BlockPos(0, 1, 0), new BlockPos(4, 1, 2));
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(3, 1, 1);
        h.setBlock(a, Blocks.STONE);
        h.setBlock(b, Blocks.STONE);
        h.setBlock(new BlockPos(3, 1, 0), Blocks.WATER);
        MockPlayers.check(h, List.of(plain, sharp), () -> {
            boolean[] heard = new boolean[2];
            for (ServerPlayer p : List.of(plain, sharp)) {
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.setShiftKeyDown(true);
                var knock = new PlayerInteractEvent.LeftClickBlock(p, h.absolutePos(p == plain ? a : b), Direction.SOUTH,
                        PlayerInteractEvent.LeftClickBlock.Action.START);
                NeoForge.EVENT_BUS.post(knock);
                heard[p == plain ? 0 : 1] = knock.isCanceled();
            }
            if (heard[0]) return "a knock was read without Mason's Ear";
            if (!heard[1]) return "Mason's Ear did not read behind the stone";
            return null;
        });
    }
}
