package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Headless checks for the finite world's farm limits and (#16). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FiniteWorldGameTest {
    private FiniteWorldGameTest() {}

    private static void floor(GameTestHelper h) {
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    /** No player near: the zombie's sword (gear) is removed, its rotten flesh (basic loot) stays. */
    @GameTest(template = "empty")
    public static void loneDeathDropsOnlyBasicLoot(GameTestHelper h) {
        floor(h);
        Zombie z = h.spawn(EntityType.ZOMBIE, new BlockPos(0, 1, 0));
        z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        z.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.ROTTEN_FLESH));
        z.setDropChance(EquipmentSlot.MAINHAND, 2.0f);
        z.setDropChance(EquipmentSlot.OFFHAND, 2.0f);
        z.hurt(h.getLevel().damageSources().generic(), 1000f);
        h.runAfterDelay(2, () -> {
            AABB box = new AABB(h.absolutePos(BlockPos.ZERO)).inflate(6);
            List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, box);
            if (drops.stream().anyMatch(d -> d.getItem().is(Items.IRON_SWORD))) h.fail("Gear dropped with no player near");
            else if (drops.stream().noneMatch(d -> d.getItem().is(Items.ROTTEN_FLESH))) h.fail("Basic loot was removed too");
            else h.succeed();
        });
    }

    /**
     * Below the cap two cows breed; at the cap they don't. Counted from what stands near before each try, so a cow of
     * a neighbouring test inside the radius doesn't change the answer; the ground is loaded first ({@link Arena}).
     */
    @GameTest(template = "empty")
    public static void crowdedAnimalsDontBreed(GameTestHelper h) {
        FiniteWorldTable.Rules rules = FiniteWorldTable.INSTANCE.rules();
        int reach = (int) Math.ceil(rules.breedRadius()) + 2;
        Arena.whenLoaded(h, new BlockPos(-reach, 0, -reach), new BlockPos(reach, 2, reach), () -> {
            floor(h);
            int cap = rules.capFor(BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.COW));
            Cow a = h.spawn(EntityType.COW, new BlockPos(0, 1, 0)), b = h.spawn(EntityType.COW, new BlockPos(1, 1, 0));
            int start = FiniteWorld.crowd(a, rules.breedRadius());
            if (start + 1 > cap) { h.fail("The test ground already holds " + start + " cows (cap " + cap + ")"); return; }
            a.spawnChildFromBreeding(h.getLevel(), b);
            int afterOne = FiniteWorld.crowd(a, rules.breedRadius());
            if (afterOne != start + 1) { h.fail("Uncrowded cows did not breed (" + start + " -> " + afterOne + " cows)"); return; }
            for (int i = afterOne; i < cap; i++) h.spawn(EntityType.COW, new BlockPos(-1, 1, i % 3 - 1));
            Cow c = h.spawn(EntityType.COW, new BlockPos(1, 1, 1)), d = h.spawn(EntityType.COW, new BlockPos(0, 1, 1));
            int before = FiniteWorld.crowd(c, rules.breedRadius());
            c.spawnChildFromBreeding(h.getLevel(), d);
            int after = FiniteWorld.crowd(c, rules.breedRadius());
            if (before < cap) h.fail("Only " + before + " cows stood near for the crowded try (cap " + cap + ")");
            else if (after != before) h.fail("Crowded cows bred: " + before + " -> " + after + " (cap " + cap + ")");
            else h.succeed();
        });
    }

    /** A spawner makes its quota, then refuses and its cage goes out: no mob left to show (#778). */
    @GameTest(template = "empty")
    public static void spawnerRunsDry(GameTestHelper h) {
        FiniteWorldTable.SpawnerLimit limit = FiniteWorldTable.INSTANCE.spawners();
        if (!limit.enabled()) { h.succeed(); return; }
        BlockPos at = new BlockPos(0, 1, 0);
        h.setBlock(at, Blocks.SPAWNER);
        if (!(h.getBlockEntity(at) instanceof SpawnerBlockEntity spawner)) { h.fail("No spawner block entity"); return; }
        spawner.setEntityId(EntityType.ZOMBIE, h.getLevel().getRandom());
        for (int i = 0; i < limit.maxSpawns(); i++)
            if (!DrySpawners.spend(spawner)) { h.fail("Refused spawn " + (i + 1) + " of " + limit.maxSpawns()); return; }
        if (DrySpawners.spend(spawner)) h.fail("Spawned past its quota of " + limit.maxSpawns());
        else if (DrySpawners.left(spawner) != 0) h.fail("Dry spawner reports " + DrySpawners.left(spawner) + " left");
        else if (spawner.getSpawner().getOrCreateDisplayEntity(h.getLevel(), h.absolutePos(at)) != null) h.fail("The dry cage still shows a mob");
        else h.succeed();
    }
}
