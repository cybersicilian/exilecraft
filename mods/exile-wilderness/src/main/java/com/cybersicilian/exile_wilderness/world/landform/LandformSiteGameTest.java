package com.cybersicilian.exile_wilderness.world.landform;

import com.cybersicilian.exile_core.world.WarmSprings;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

    /** Travertine terraces (#1783): stepped pools that hold their water and read warm, and a site of their own. */
    @GameTest(template = "empty")
    public static void terracePoolsHoldAndReadWarm(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = place(level, "travertine_terraces", helper.absolutePos(BlockPos.ZERO).offset(1600, 0, 1800));
        if (at == null) {
            helper.fail("The travertine terraces should be registered");
            return;
        }
        Set<Integer> levels = new HashSet<>();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-22, -2, -22), at.offset(22, 12, 22))) {
            if (!level.getBlockState(p).is(Blocks.WATER)) {
                continue;
            }
            levels.add(p.getY());
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (level.getBlockState(p.relative(side)).isAir()) {
                    helper.fail("A terrace pool would spill at " + p);
                    return;
                }
            }
            if (levels.size() == 1 && !WarmSprings.near(level, p.above())) {
                helper.fail("A terrace pool should read warm at " + p);
                return;
            }
        }
        if (levels.size() < 3) {
            helper.fail("The pools should step up the mound, found water at " + levels);
            return;
        }
        LandformSite site = LandformSite.at(level, at);
        if (site == null || !site.kind().equals("travertine_terraces")) {
            helper.fail("The terraces should be a named place, got " + site);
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
