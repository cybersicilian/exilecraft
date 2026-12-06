package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.block.portal_frame.PortalFrameBlock;
import io.redspace.ironsspellbooks.block.portal_frame.PortalFrameBlockEntity;
import io.redspace.ironsspellbooks.registries.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Moon's portal road (#1291): an Iron's portal frame bound to a lodestone in another dimension (the Nether stands in
 * for the Moon) takes a player with at least 100 R there for 100 R, and refuses a player with less, any non-player, and
 * a frame whose lodestone is gone, spending nothing. Each case calls Iron's own {@code teleport}, as its frame tick does.
 * Registered only by {@code IronsResonance.tests}, when Iron's is loaded (no {@code @GameTestHolder}, as ScrollWashGameTest).
 */
@PrefixGameTestTemplate(false)
public final class LodestonePortalGameTest {
    private static final BlockPos FRAME = new BlockPos(1, 1, 1);
    private static final ResourceLocation ROOM = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "portal_test_room");

    private LodestonePortalGameTest() {}

    /** A frame in the test and a lodestone in the Nether above the test's spot, bound together. */
    private record Rig(PortalFrameBlockEntity frame, ServerLevel nether, BlockPos lodestone) {
        void clear() {
            nether.setBlockAndUpdate(lodestone, Blocks.AIR.defaultBlockState());
        }
    }

    private static Rig rig(GameTestHelper helper) {
        BlockState frame = BlockRegistry.PORTAL_FRAME.get().defaultBlockState().setValue(PortalFrameBlock.FACING, Direction.NORTH);
        helper.setBlock(FRAME, frame.setValue(PortalFrameBlock.HALF, DoubleBlockHalf.LOWER));
        helper.setBlock(FRAME.above(), frame.setValue(PortalFrameBlock.HALF, DoubleBlockHalf.UPPER));
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos at = helper.absolutePos(BlockPos.ZERO);
        BlockPos lodestone = new BlockPos(at.getX(), 100, at.getZ());
        for (BlockPos p : BlockPos.betweenClosed(lodestone.offset(-1, 0, -1), lodestone.offset(1, 2, 1))) {
            nether.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
        }
        nether.setBlockAndUpdate(lodestone, Blocks.LODESTONE.defaultBlockState());
        PortalFrameBlockEntity be = helper.getBlockEntity(FRAME);
        LodestonePortal.bind(be, GlobalPos.of(Level.NETHER, lodestone));
        helper.assertTrue(be.isPortalConnected() && LodestonePortal.anchor(be) != null, "the compass binds the frame");
        return new Rig(be, nether, lodestone);
    }

    /** A real (mock) player holding {@code r} R, with room for it. */
    private static ServerPlayer traveller(GameTestHelper helper, int r) {
        ServerPlayer p = MockPlayers.join(helper, "traveller");
        p.getAttribute(AttributeRegistry.MAX_MANA).addTransientModifier(new AttributeModifier(ROOM, 500, AttributeModifier.Operation.ADD_VALUE));
        ResonancePool.spend(p, ResonancePool.amount(p));
        ResonancePool.add(p, r);
        helper.assertTrue(ResonancePool.amount(p) == r, "the traveller holds " + r + " R, got " + ResonancePool.amount(p));
        return p;
    }

    private static void leave(GameTestHelper helper, ServerPlayer p) {
        MockPlayers.leave(p);
    }

    @GameTest(template = "empty")
    public static void aPlayerCrossesForAHundredR(GameTestHelper helper) {
        Rig rig = rig(helper);
        ServerPlayer p = traveller(helper, 150);
        p.getInventory().add(new ItemStack(Items.LODESTONE));
        rig.frame().teleport(p);
        helper.assertTrue(p.level().dimension() == Level.NETHER, "the player is in the lodestone's dimension");
        helper.assertTrue(p.blockPosition().distManhattan(rig.lodestone()) <= 2, "beside the lodestone, at " + p.blockPosition());
        helper.assertTrue(ResonancePool.amount(p) == 150 - LodestonePortal.COST, "one crossing takes 100 R, left " + ResonancePool.amount(p));
        helper.assertTrue(p.getInventory().countItem(Items.LODESTONE) == 1, "what the player carries goes with them");
        leave(helper, p);
        rig.clear();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aPlayerShortOfAHundredRStays(GameTestHelper helper) {
        Rig rig = rig(helper);
        ServerPlayer p = traveller(helper, LodestonePortal.COST - 1);
        rig.frame().teleport(p);
        helper.assertTrue(p.level() == helper.getLevel(), "a player with 99 R stays");
        helper.assertTrue(ResonancePool.amount(p) == LodestonePortal.COST - 1, "and nothing is taken");
        helper.assertTrue(rig.frame().isPortalConnected(), "the frame stays bound");
        leave(helper, p);
        rig.clear();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void noNonPlayerCrosses(GameTestHelper helper) {
        Rig rig = rig(helper);
        Pig pig = helper.spawn(EntityType.PIG, FRAME.east());
        ItemEntity item = helper.spawnItem(Items.LODESTONE, 2f, 2f, 1f);
        rig.frame().teleport(pig);
        rig.frame().teleport(item);
        helper.assertTrue(pig.level() == helper.getLevel() && !pig.isRemoved(), "a mob stays");
        helper.assertTrue(item.level() == helper.getLevel() && !item.isRemoved(), "a dropped item stays");
        rig.clear();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aFrameWithoutItsLodestoneGoesDark(GameTestHelper helper) {
        Rig rig = rig(helper);
        rig.clear();
        ServerPlayer p = traveller(helper, 150);
        rig.frame().teleport(p);
        helper.assertTrue(p.level() == helper.getLevel(), "no lodestone, no crossing");
        helper.assertTrue(ResonancePool.amount(p) == 150, "and nothing is spent");
        helper.assertFalse(rig.frame().isPortalConnected(), "the frame goes dark");
        helper.assertTrue(LodestonePortal.anchor(rig.frame()) == null, "and forgets the lodestone");
        leave(helper, p);
        helper.succeed();
    }
}
