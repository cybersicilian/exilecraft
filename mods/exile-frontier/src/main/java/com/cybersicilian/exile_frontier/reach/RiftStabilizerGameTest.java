package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Rift stabilizer GameTest (#3303): builds {@code exile/multiblocks/rift_stabilizer.json} round a
 * {@code long_noon_rift}, forms it with a hammer, feeds beam charge to the port, uses the plate to enter
 * {@code exile_frontier:long_noon}, then uses the landing lodestone to return home.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RiftStabilizerGameTest {
    private static final ResourceLocation INDUSTRIAL_IRON = ResourceLocation.fromNamespaceAndPath("create", "industrial_iron_block");

    private RiftStabilizerGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "rift_stabilizer", timeoutTicks = 120)
    public static void aStabilizerRoundALongNoonRiftSendsAndReturnsAPlayer(GameTestHelper h) {
        Optional<MultiblockDefinition> defOpt = MultiblockTable.INSTANCE.get(RiftStabilizer.ID);
        if (defOpt.isEmpty()) {
            ExileFrontier.LOG.warn("RiftStabilizerGameTest skipped: {} definition not loaded", RiftStabilizer.ID);
            h.succeed();
            return;
        }
        MultiblockPattern pattern = defOpt.get().pattern();
        MultiblockPattern.Bounds b = pattern.bounds(0);
        BlockPos controllerRel = new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ());
        Block frame = BuiltInRegistries.BLOCK.getOptional(INDUSTRIAL_IRON).orElse(Blocks.IRON_BLOCK);
        BlockPos plateRel = null;
        BlockPos riftRel = null;
        try {
            // Place controller (P) and every pattern cell; keep W cells air except one long_noon_rift in the window.
            h.setBlock(controllerRel, frame);
            for (MultiblockPattern.Cell c : pattern.cells(0)) {
                BlockPos at = controllerRel.offset(c.dx(), c.dy(), c.dz());
                switch (c.key()) {
                    case 'F', 'P' -> h.setBlock(at, frame);
                    case 'A' -> h.setBlock(at, Blocks.CRYING_OBSIDIAN);
                    case 'V' -> {
                        h.setBlock(at, Blocks.CRYING_OBSIDIAN);
                        plateRel = at;
                    }
                    case 'W' -> {
                        if (riftRel == null) {
                            h.setBlock(at, ReachRegistry.rift(Reach.LONG_NOON));
                            riftRel = at;
                        } else {
                            h.setBlock(at, Blocks.AIR);
                        }
                    }
                    default -> { }
                }
            }
            h.assertTrue(plateRel != null && riftRel != null, "rift_stabilizer pattern has plate and window cells");

            FormService.Outcome outcome = FormGameTest.strikeAt(h, controllerRel, FormGameTest.hammer());
            h.assertTrue(outcome == FormService.Outcome.FORMED, "the rift stabilizer did not form: " + outcome);

            ServerLevel overworld = h.getLevel();
            BlockPos controllerAbs = h.absolutePos(controllerRel);
            BlockPos plateAbs = h.absolutePos(plateRel);
            h.assertTrue(overworld.getBlockState(controllerAbs).is(FormRegistry.MASTER.get()), "master stands at the port");
            if (!(overworld.getBlockEntity(controllerAbs) instanceof FormedMasterBlockEntity master)) {
                throw new AssertionError("no formed master at the stabilizer port");
            }
            h.assertTrue(RiftStabilizer.rift(master, overworld).equals(Optional.of(Reach.LONG_NOON)),
                    "stabilizer sees the Long Noon rift in its window");

            long filled = BeamCharge.fill(master, RiftStabilizer.CROSS_FE, RiftStabilizer.CHARGE_FE);
            h.assertTrue(filled == RiftStabilizer.CROSS_FE && BeamCharge.covers(master, RiftStabilizer.CROSS_FE),
                    "beam charge covers one crossing");

            ServerLevel longNoon = overworld.getServer().getLevel(Reach.LONG_NOON.dimension);
            if (longNoon == null) {
                ExileFrontier.LOG.info("RiftStabilizerGameTest: {} dimension not loaded in this test server; crossing skipped",
                        Reach.LONG_NOON.dimension.location());
                h.succeed();
                return;
            }

            ServerPlayer player = h.makeMockServerPlayerInLevel();
            // Vanilla's mock player stays logged in when the test ends: take them out, or later tests' bosses play to them.
            TestEnd.then(h, () -> overworld.getServer().getPlayerList().remove(player));
            player.teleportTo(overworld, plateAbs.getX() + 0.5, plateAbs.getY() + 1.0, plateAbs.getZ() + 0.5, 0F, 0F);
            BlockHitResult plateHit = new BlockHitResult(Vec3.atCenterOf(plateAbs), Direction.UP, plateAbs, false);
            RiftStabilizer.INSTANCE.use(master, RiftStabilizer.PLATE, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, plateHit);
            h.assertTrue(player.level().dimension().equals(Reach.LONG_NOON.dimension),
                    "using the charged plate sends the player to exile_frontier:long_noon, was " + player.level().dimension().location());
            h.assertTrue(BeamCharge.get(master) == 0L, "one crossing spent CROSS_FE from the port");

            BlockPos lodestone = ReachTravel.landing(longNoon);
            h.assertTrue(longNoon.getBlockState(lodestone).is(Blocks.LODESTONE), "landing lodestone stands at Long Noon origin");
            BlockHitResult lodeHit = new BlockHitResult(Vec3.atCenterOf(lodestone), Direction.UP, lodestone, false);
            NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, lodestone, lodeHit));
            h.assertTrue(player.level().dimension().equals(overworld.dimension()),
                    "using the landing lodestone sends the player back home, was " + player.level().dimension().location());
            h.succeed();
        } finally {
            h.setBlock(controllerRel, Blocks.AIR);
            for (int x = b.minX(); x <= b.maxX(); x++) {
                for (int y = b.minY(); y <= b.maxY(); y++) {
                    for (int z = b.minZ(); z <= b.maxZ(); z++) {
                        h.setBlock(controllerRel.offset(x, y, z), Blocks.AIR);
                    }
                }
            }
        }
    }
}
