package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The fall into hell, headless. Run from the repository root with
 * {@code ./gradlew :exile-frontier:runGameTestServer}.
 *
 * <p>The game test server runs its ticks back to back and never promotes Nether chunks to entity ticking (a forced
 * chunk there reports {@code isPositionEntityTicking == false}), so nothing in the Nether moves in these tests. They
 * check what holds without that: the shaft's shape, the fall handler, the floor opening and, with a see-through portal
 * mod installed, the portal carrying an entity across (none is since Immersive Portals left the pack, #1228). The fall itself is checked in a client.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DescentDropGameTest {
    private DescentDropGameTest() {
    }

    private static BlockPos landing(ServerLevel nether, FoundryData town) {
        BlockPos landing = town.netherLanding();
        if (landing == null) {
            landing = FoundryBuilder.buildNetherLanding(nether, DescentGateBlock.LANDING);
            town.recordNetherLanding(landing);
        }
        return landing;
    }

    /** The shaft is open from the landing's roof to the exit, plugged above it, lit below; a fall down it is free. */
    @GameTest(template = "empty")
    public static void shaftBreaksTheFall(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos landing = landing(nether, FoundryData.get(helper.getLevel().getServer()));
        DescentDrop.buildShaft(nether, landing);
        BlockPos c = DescentDrop.column(landing);
        int exit = DescentDrop.exitY(nether, landing);
        helper.assertTrue(exit - landing.getY() == DescentDrop.DROP, "drop is " + (exit - landing.getY()));
        for (int y = landing.getY() + 5; y <= exit + 2; y++) {
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-1, 0, -1).atY(y), c.offset(1, 0, 1).atY(y))) {
                helper.assertTrue(nether.getBlockState(p).isAir(), "shaft blocked at " + p);
            }
        }
        helper.assertTrue(nether.getBlockState(c.atY(exit + 3)).is(Blocks.CHISELED_POLISHED_BLACKSTONE), "no plug");
        helper.assertTrue(nether.getBlockState(c.below()).is(Blocks.SHROOMLIGHT), "no glow on the landing");

        Pig pig = EntityType.PIG.create(nether);
        pig.moveTo(c.getX() + 0.5, landing.getY(), c.getZ() + 0.5);
        LivingFallEvent fall = new LivingFallEvent(pig, DescentDrop.DROP, 1.0F);
        DescentDrop.fall(fall);
        helper.assertTrue(fall.isCanceled(), "fall damage not cancelled in the column");
        pig.moveTo(c.getX() + 8.5, landing.getY(), c.getZ() + 0.5);
        LivingFallEvent outside = new LivingFallEvent(pig, DescentDrop.DROP, 1.0F);
        DescentDrop.fall(outside);
        helper.assertFalse(outside.isCanceled(), "fall damage cancelled outside the column");
        pig.discard();
        helper.succeed();
    }

    /** With a see-through portal mod: the gate opens the floor, a portal covers it, and a pig walked in is carried away. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void floorDropsIntoTheNether(GameTestHelper helper) {
        if (SeeThroughPortals.get().isEmpty()) {
            ExileFrontier.LOG.info("floorDropsIntoTheNether: no see-through portal mod in this run, nothing to check");
            helper.succeed();
            return;
        }
        ServerLevel overworld = helper.getLevel();
        ServerLevel nether = overworld.getServer().getLevel(Level.NETHER);
        FoundryData town = FoundryData.get(overworld.getServer());
        BlockPos landing = landing(nether, town);
        // A dais to open, raised off the test floor so the pit has room under it.
        BlockPos gate = helper.absolutePos(new BlockPos(3, 6, 3));
        for (BlockPos p : BlockPos.betweenClosed(gate.offset(-3, -1, -3), gate.offset(3, -1, 3))) {
            overworld.setBlock(p, Blocks.CRYING_OBSIDIAN.defaultBlockState(), Block.UPDATE_ALL);
        }
        overworld.setBlock(gate, FrontierRegistries.DESCENT_GATE.get().defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(DescentDrop.open(overworld, gate, nether, landing, town, SeeThroughPortals.get().get()),
                "the floor did not open");
        for (int d = 1; d <= 3; d++) {
            helper.assertTrue(overworld.getBlockState(gate.below(d)).isAir(), "pit not open " + d + " down");
        }
        helper.assertTrue(overworld.getBlockState(gate.below(4)).is(FrontierRegistries.FORGE_BRICKS.get()),
                "pit has no floor");
        helper.assertTrue(overworld.getBlockState(gate.offset(2, -1, 2)).is(Blocks.CHISELED_POLISHED_BLACKSTONE),
                "no chiseled corner on the rim");
        helper.assertTrue(overworld.getBlockState(gate.offset(2, -1, 0)).is(Blocks.GILDED_BLACKSTONE), "no gilded rim");
        helper.assertTrue(overworld.getBlockState(gate.offset(-2, 2, -2)).is(Blocks.SOUL_LANTERN), "no corner lantern");
        List<Entity> portals = overworld.getEntities((Entity) null, new AABB(gate).inflate(2),
                e -> !(e instanceof LivingEntity));
        helper.assertTrue(!portals.isEmpty(), "no portal entity over the hole");
        // Immersive Portals holds an entity up at a portal whose far side isn't loaded; in a world the player looking
        // in loads it, here nobody does, so load the shaft's top as they would.
        ChunkPos shaftTop = new ChunkPos(DescentDrop.column(landing));
        nether.setChunkForced(shaftTop.x, shaftTop.z, true);
        Pig pig = EntityType.PIG.create(overworld);
        pig.moveTo(gate.getX() + 0.5, gate.getY() + 1.5, gate.getZ() + 0.5);
        overworld.addFreshEntity(pig);
        // Game tests land at random far coordinates whose chunks are often never promoted to entity ticking; tick
        // the pig by hand there so it falls through the floor as it would in a world, and the portal too: Immersive
        // Portals carries ordinary entities across from the portal's own tick (ServerPortalTickEvent).
        helper.onEachTick(() -> {
            if (!pig.isRemoved() && !overworld.isPositionEntityTicking(pig.blockPosition())) {
                pig.tick();
            }
            for (Entity portal : portals) {
                if (!portal.isRemoved() && !overworld.isPositionEntityTicking(portal.blockPosition())) {
                    portal.tick();
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(pig.getRemovalReason() == Entity.RemovalReason.CHANGED_DIMENSION,
                    "pig not carried through: at " + pig.position() + ", removed " + pig.getRemovalReason()
                            + ", entity ticking " + overworld.isPositionEntityTicking(pig.blockPosition()));
            portals.forEach(Entity::discard);
            nether.setChunkForced(shaftTop.x, shaftTop.z, false);
            town.setDescentOpen(false);
        });
    }
}
