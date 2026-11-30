package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.hunt.HuntTrophies;
import com.mojang.authlib.GameProfile;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The ward (#299): a zombie trophy mounted in a town stops natural zombie spawns there and nowhere else, leaves raid
 * spawns alone, shows nearby players the zombie's weaknesses, and lapses when the trophy is gone.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TrophyWardGameTest {
    private static final ResourceLocation ZOMBIE = ResourceLocation.withDefaultNamespace("zombie");
    private static final GameProfile VISITOR =
            new GameProfile(UUID.fromString("4a7e0000-0000-4000-8000-0000000002ff"), "trophy_ward_test");

    private TrophyWardGameTest() {}

    /** #367: a trophy hanging before the town is founded wards it from the founding on. */
    @GameTest(template = "empty")
    public static void aTrophyHungBeforeTheTownWardsItOnceFounded(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        ResourceLocation stray = ResourceLocation.withDefaultNamespace("stray");
        level.setBlockAndUpdate(at, Blocks.SKELETON_SKULL.defaultBlockState());
        ItemStack trophy = new ItemStack(Items.SKELETON_SKULL);
        trophy.set(HuntTrophies.TROPHY.get(), stray);
        level.getBlockEntity(at).applyComponentsFromItemStack(trophy);
        String dim = level.dimension().location().toString();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, at.offset(5, 0, 0), "Old Skull");
        boolean warded = TrophyWard.blocks(EntityType.STRAY, dim, at.offset(20, 0, 0));
        town.settlement.ward.unmount(new com.cybersicilian.exile.rules.Pos(at.getX(), at.getY(), at.getZ()));
        level.removeBlock(at, false);
        TrophyWard.refresh(level.getServer());
        if (!warded) helper.fail("A stray trophy hanging before the town was founded should ward it");
        else helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aMountedTrophyWardsTheTown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        SettlementData.get(level.getServer()).found(level, at, "Ward Test");

        level.setBlockAndUpdate(at, Blocks.ZOMBIE_HEAD.defaultBlockState());
        ItemStack trophy = new ItemStack(Items.ZOMBIE_HEAD);
        trophy.set(HuntTrophies.TROPHY.get(), ZOMBIE);
        level.getBlockEntity(at).applyComponentsFromItemStack(trophy);
        if (TrophyWard.mount(level, at, null).isEmpty()) {
            helper.fail("The zombie trophy should mount in the town around it");
            return;
        }

        String dim = level.dimension().location().toString();
        BlockPos inTown = at.offset(40, 0, 0), outOfTown = at.offset(300, 0, 0);
        if (spawnCheck(level, EntityType.ZOMBIE, MobSpawnType.NATURAL, inTown) != MobSpawnEvent.SpawnPlacementCheck.Result.FAIL
                || !TrophyWard.blocks(EntityType.ZOMBIE, dim, inTown)) {
            helper.fail("A natural zombie spawn in town should be stopped");
            return;
        }
        if (spawnCheck(level, EntityType.ZOMBIE, MobSpawnType.NATURAL, outOfTown) == MobSpawnEvent.SpawnPlacementCheck.Result.FAIL) {
            helper.fail("The ward reaches past the town's bounds");
            return;
        }
        if (spawnCheck(level, EntityType.SPIDER, MobSpawnType.NATURAL, inTown) == MobSpawnEvent.SpawnPlacementCheck.Result.FAIL) {
            helper.fail("A zombie trophy should not ward off spiders");
            return;
        }
        if (spawnCheck(level, EntityType.ZOMBIE, MobSpawnType.EVENT, inTown) == MobSpawnEvent.SpawnPlacementCheck.Result.FAIL) {
            helper.fail("Raid (event) spawns should be untouched by the ward");
            return;
        }

        ServerPlayer visitor = FakePlayerFactory.get(level, VISITOR);
        visitor.moveTo(at.getX() + 10.5, at.getY(), at.getZ() + 0.5);
        if (!ExileServices.trophyWards().revealsNear(visitor, ZOMBIE)) {
            helper.fail("A player 10 blocks from the trophy should see the zombie's weaknesses");
            return;
        }
        // the bestiary (#364): the zombie's page shows its weaknesses and resistances to an unstudied visitor
        if (!Bestiary.revealed(visitor, ZOMBIE).containsAll(Set.of(Field.WEAKNESSES, Field.RESISTANCES))
                || Bestiary.view(visitor).pages().stream().noneMatch(pg -> pg.entity().equals(ZOMBIE.toString()))) {
            helper.fail("The bestiary should show the zombie's weaknesses 10 blocks from its trophy");
            return;
        }
        visitor.moveTo(at.getX() + 30.5, at.getY(), at.getZ() + 0.5);
        if (ExileServices.trophyWards().revealsNear(visitor, ZOMBIE)) {
            helper.fail("A player 30 blocks away should not");
            return;
        }
        if (Bestiary.revealed(visitor, ZOMBIE).contains(Field.WEAKNESSES)) {
            helper.fail("The bestiary should hide the zombie's weaknesses 30 blocks from its trophy");
            return;
        }

        // Taken down without a break event (a piston, a command): the next look finds it gone and lifts the ward.
        level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        visitor.moveTo(at.getX() + 2.5, at.getY(), at.getZ() + 0.5);
        if (ExileServices.trophyWards().revealsNear(visitor, ZOMBIE) || TrophyWard.blocks(EntityType.ZOMBIE, dim, inTown)) {
            helper.fail("A trophy that is gone should ward nothing");
            return;
        }
        helper.succeed();
    }

    private static MobSpawnEvent.SpawnPlacementCheck.Result spawnCheck(ServerLevel level, EntityType<?> type, MobSpawnType why, BlockPos pos) {
        var e = new MobSpawnEvent.SpawnPlacementCheck(type, level, why, pos, level.getRandom(), true);
        NeoForge.EVENT_BUS.post(e);
        return e.getResult();
    }
}
