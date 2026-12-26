package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.wild.GrazerTrack;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Salt licks (#787): a grazer finds the lick on the ground round it, and it goes only at dawn and dusk. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SaltLickGameTest {
    private SaltLickGameTest() {}

    @GameTest(template = "empty", batch = "salt_lick")
    public static void grazerFindsTheLickOnTheGround(GameTestHelper h) {
        BlockPos lick = new BlockPos(6, 1, 4);
        h.setBlock(lick, Blocks.CALCITE);
        BlockPos found = SaltLicks.findLick(h.getLevel(), h.absolutePos(new BlockPos(0, 1, 0)));
        h.assertTrue(h.absolutePos(lick).equals(found), "found " + found + ", expected the calcite at " + h.absolutePos(lick));
        BlockPos origin = h.absolutePos(new BlockPos(0, 1, 0));
        for (int i = 0; i < 4; i++) {
            BlockPos site = new BlockPos(2 + (i & 1), 1, 2 + (i >>> 1));
            h.setBlock(site, Blocks.CALCITE);
            boolean foundSite = false;
            for (int sample = 0; sample < 4; sample++)
                foundSite |= h.absolutePos(site).equals(SaltLicks.findLick(h.getLevel(), origin, sample));
            h.assertTrue(foundSite, "four looks from one spot include column class " + i);
            h.setBlock(site, Blocks.AIR);
        }
        h.assertTrue(SaltLicks.atDawnOrDusk(23500) && SaltLicks.atDawnOrDusk(500) && SaltLicks.atDawnOrDusk(12500),
                "dawn and dusk are lick times");
        h.assertFalse(SaltLicks.atDawnOrDusk(6000) || SaltLicks.atDawnOrDusk(18000), "noon and midnight are not");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "salt_lick")
    public static void hoofprintsNeedAReachableLick(GameTestHelper h) {
        var level = h.getLevel();
        var animal = net.minecraft.world.entity.EntityType.COW.create(level);
        var data = new LickTracks();
        BlockPos pos = h.absolutePos(new BlockPos(3, 1, 3));
        level.setBlockAndUpdate(pos, Blocks.CALCITE.defaultBlockState());
        var from = GrazerTrack.From.WEST;
        animal.moveTo(pos.getX() - 1.25, pos.getY() + 1, pos.getZ() + 0.5, 0, 0);
        level.setBlockAndUpdate(pos.west().above(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.west().above(2), Blocks.STONE.defaultBlockState());
        h.assertFalse(data.recordVisit(level, pos, animal, from, 23_500), "arrival through a wall");
        animal.moveTo(pos.getX() + 0.5, pos.getY() - 1, pos.getZ() + 0.5, 0, 0);
        h.assertFalse(data.recordVisit(level, pos, animal, from, 23_500), "arrival from below");
        animal.moveTo(pos.getX() + 1.5, pos.getY() + 1, pos.getZ() + 0.5, 0, 0);
        h.assertFalse(data.recordVisit(level, pos, animal, from, 6_000), "midday arrival");
        h.assertTrue(data.find(pos.asLong(), 23_500) == null, "a failed approach left a print");
        h.assertTrue(data.recordVisit(level, pos, animal, from, 23_500), "no print on the open side");
        h.assertFalse(data.recordVisit(level, pos, animal, from, 23_500), "the same visit counted twice");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "salt_lick")
    public static void tracksBelongToTheSiteAndFade(GameTestHelper h) {
        var registry = h.getLevel().registryAccess();
        var data = new LickTracks();
        var first = new LickTracks.Sign(ResourceLocation.parse("minecraft:cow"),
                new GrazerTrack(23_500, GrazerTrack.From.WEST));
        var next = new LickTracks.Sign(ResourceLocation.parse("minecraft:goat"),
                new GrazerTrack(24_300, GrazerTrack.From.NORTH));
        for (long site = 0; site < LickTracks.MAX_SITES; site++) data.remember(site, first);
        h.assertFalse(data.remember(0L, first), "duplicate visit");
        h.assertTrue(data.remember(0L, next), "new arrival at existing site");
        data.remember(LickTracks.MAX_SITES, next);
        var loaded = LickTracks.load(data.save(new CompoundTag(), registry), registry);
        h.assertTrue(loaded.find(1L, 24_300) == null, "evict the oldest untouched site");
        h.assertTrue(next.equals(loaded.find(0L, 24_300)), "last arrival survives reload");
        h.assertTrue(first.equals(loaded.find(2L, 24_300)), "another lick keeps its own tracks");
        h.assertTrue(loaded.find(0L, 24_300 + GrazerTrack.LIFETIME) == null, "expires after two days");
        h.assertTrue(loaded.find(2L, 23_499) == null && loaded.find(2L, 23_500) == null, "rolled-back trail returned");
        CompoundTag broken = new CompoundTag();
        ListTag signs = new ListTag();
        CompoundTag row = new CompoundTag();
        row.putLong("site", 0L);
        row.putString("species", "minecraft:cow");
        row.putLong("when", 23_500);
        row.putString("from", "impossible");
        signs.add(row);
        broken.put("visits", signs);
        h.assertTrue(LickTracks.load(broken, registry).find(0L, 23_500) == null, "accepted a bad bearing");
        h.succeed();
    }
}
