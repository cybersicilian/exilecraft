package com.cybersicilian.exile_wilderness.world.landform;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Named landforms (#1038), the Minecraft half: a tor placed from its configured feature records its site on the chunk
 * at its centre, a player standing on it is on that site and one 40 blocks off is not, a deadfall records nothing, and
 * the site comes back unchanged through the codec its chunk is saved with. Its name is drawn by Geography, which the
 * void test world lacks; SiteNameTest covers that.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class LandformSiteGameTest {
    private LandformSiteGameTest() {
    }

    @GameTest(template = "empty")
    public static void aTorRecordsItsSite(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(BlockPos.ZERO).offset(1600, 0, 1600);
        BlockPos tor = place(level, "tor", base);
        BlockPos log = place(level, "deadfall", base.offset(96, 0, 0));
        if (tor == null || log == null) {
            helper.fail("The tor and deadfall configured features should be registered");
            return;
        }
        LandformSite site = LandformSite.at(level, tor);
        if (site == null || !site.kind().equals("tor") || site.x() != tor.getX() || site.z() != tor.getZ()) {
            helper.fail("Standing on a tor should be standing on its site, got " + site);
            return;
        }
        if (LandformSite.at(level, tor.offset(40, 0, 0)) != null) {
            helper.fail("40 blocks off a tor is not on it");
            return;
        }
        if (LandformSite.at(level, log) != null) {
            helper.fail("A deadfall is not a named place");
            return;
        }
        Tag saved = LandformSite.CODEC.encodeStart(NbtOps.INSTANCE, site).getOrThrow();
        if (!site.equals(LandformSite.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow())) {
            helper.fail("The site should come back unchanged from its chunk's save");
            return;
        }
        helper.succeed();
    }

    /** Lays a field of stone in the void and places the landform on it; the centre it is built round, or null. */
    private static BlockPos place(ServerLevel level, String id, BlockPos near) {
        ConfiguredFeature<?, ?> feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .get(ExileWilderness.id(id));
        if (feature == null) {
            return null;
        }
        int cx = (near.getX() & ~15) + 8;
        int cz = (near.getZ() & ~15) + 8;
        int top = level.getMinBuildHeight() + 12;
        for (BlockPos p : BlockPos.betweenClosed(cx - 24, level.getMinBuildHeight(), cz - 24, cx + 24, top - 1, cz + 24)) {
            level.setBlock(p, p.getY() == top - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.STONE.defaultBlockState(), 2);
        }
        BlockPos centre = new BlockPos(cx, top, cz);
        feature.place(level, level.getChunkSource().getGenerator(), level.random, centre);
        return centre;
    }
}
