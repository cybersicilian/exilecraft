package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.skills.Fishing;
import com.cybersicilian.exile_core.skills.FishingPerksGameTest;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The boss catch (#1165, Tide fork change 11): cast under a boss's conditions and it comes up at the bobber. The Maze
 * Mother is the case: an esca on the rod, Ice Maze water (a biome of Aquamirae's tag) 8 deep (data/tide/fishing/creatures/aquamirae/). Needs the
 * Tide fork and Aquamirae in the run ({@code -PwithTide -PwithAquamirae}); without them it passes as skipped. Tide is
 * reached by reflection, as everywhere in Core.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BossCatchGameTest {
    private BossCatchGameTest() {}

    private static final String AQUAMIRAE = "aquamirae";
    private static final ResourceLocation MAZE_MOTHER = ResourceLocation.fromNamespaceAndPath(Fishing.TIDE, "aquamirae/maze_mother");
    /** Aquamirae's Ice Maze is a biome tag its config fills (the deep frozen and cold oceans), not a biome. */
    private static final TagKey<Biome> ICE_MAZE = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(AQUAMIRAE, "ice_maze"));
    private static final String HOOK = "com.li64.tide.registries.entities.misc.fishing.TideFishingHook";
    private static final String SURFACING = "com.li64.tide.registries.entities.misc.fishing.CreatureSurfacing";
    /** The pool: water from y 2 to {@link #SURFACE}, 11 x 11 round the origin, in a glass basin. */
    private static final int R = 5, SURFACE = 9;

    /**
     * Outside the Ice Maze the Maze Mother does not bite; painted Ice Maze, it bites, and reeled in it comes up at the
     * bobber (after its warning) and the esca is spent.
     */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_boss_catch", timeoutTicks = 300)
    public static void theMazeMotherComesUpAtTheBobber(GameTestHelper h) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded(Fishing.TIDE) || !ModList.get().isLoaded(AQUAMIRAE)) { h.succeed(); return; } // skipped
        Arena.claim(h, new BlockPos(0, 5, 0), 12);
        pool(h);
        ServerLevel level = h.getLevel();
        ServerPlayer angler = FishingPerksGameTest.angler(h, "boss_catch");
        Vec3 stand = h.absoluteVec(new Vec3(-R - 2.5, 1, 0.5));
        angler.moveTo(stand.x, stand.y, stand.z);
        angler.setItemInHand(InteractionHand.MAIN_HAND, baitedRod(ResourceLocation.fromNamespaceAndPath(AQUAMIRAE, "esca")));
        ItemStack rod = angler.getMainHandItem();
        Vec3 bobber = h.absoluteVec(new Vec3(0.5, SURFACE + 0.5, 0.5));
        Entity hook = cast(level, angler, rod, bobber);
        BlockPos from = h.absolutePos(new BlockPos(-R - 3, -2, -R - 3)), to = h.absolutePos(new BlockPos(R + 3, SURFACE + 4, R + 3));
        Holder<Biome> before = level.getBiome(h.absolutePos(new BlockPos(0, SURFACE, 0)));
        h.startSequence().thenIdle(20).thenExecute(() -> {
            if (hookCreature(hook)) h.fail("the Maze Mother should not bite outside the Ice Maze");
            Holder<Biome> maze = level.registryAccess().registryOrThrow(Registries.BIOME).getTag(ICE_MAZE)
                    .flatMap(set -> set.stream().findFirst()).orElse(null);
            if (maze == null) h.fail("Aquamirae's #aquamirae:ice_maze tag is empty");
            FillBiomeCommand.fill(level, from, to, maze);
            if (!hookCreature(hook)) h.fail("with an esca in Ice Maze water 8 deep, the Maze Mother should bite");
            reelIn(hook, rod, level, angler);
        }).thenWaitUntil(() -> {
            if (mazeMothersAt(level, bobber).isEmpty()) h.fail("the Maze Mother has not come up at the bobber");
        }).thenExecute(() -> {
            if (!baitLeft(rod).isEmpty()) h.fail("the esca should be spent when she comes up");
            mazeMothersAt(level, bobber).forEach(Entity::discard);
            FillBiomeCommand.fill(level, from, to, before);
        }).thenSucceed();
    }

    /** A glass basin with water from y 2 to {@link #SURFACE}, {@link #R} out round the origin. */
    private static void pool(GameTestHelper h) {
        for (int x = -R - 1; x <= R + 1; x++) for (int z = -R - 1; z <= R + 1; z++) for (int y = 1; y <= SURFACE; y++) {
            boolean wall = Math.abs(x) > R || Math.abs(z) > R || y == 1;
            h.setBlock(new BlockPos(x, y, z), wall ? Blocks.GLASS : Blocks.WATER);
        }
    }

    /** A Tide hook of {@code angler}'s, set still in the water at {@code at} (Tide's own constructor, with no charge). */
    private static Entity cast(ServerLevel level, Player angler, ItemStack rod, Vec3 at) throws ReflectiveOperationException {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath(Fishing.TIDE, "fishing_bobber"));
        Entity hook = (Entity) Class.forName(HOOK).getConstructor(EntityType.class, Player.class, Level.class, int.class,
                int.class, float.class, ItemStack.class).newInstance(type, angler, level, 0, 0, 0f, rod);
        hook.setDeltaMovement(Vec3.ZERO);
        hook.moveTo(at.x, at.y, at.z);
        level.addFreshEntity(hook);
        return hook;
    }

    /** Tide's {@code CreatureSurfacing.hook}: the Maze Mother bites if her conditions hold at the hook now. */
    private static boolean hookCreature(Entity hook) {
        try {
            return (boolean) Class.forName(SURFACING).getMethod("hook", Entity.class, ResourceLocation.class).invoke(null, hook, MAZE_MOTHER);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Tide's CreatureSurfacing.hook", e);
        }
    }

    /** Reels in as the rod does on use ({@code TideFishingHook.retrieve}). */
    private static void reelIn(Entity hook, ItemStack rod, ServerLevel level, Player angler) {
        try {
            Class.forName(HOOK).getMethod("retrieve", ItemStack.class, ServerLevel.class, Player.class).invoke(hook, rod, level, angler);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Tide's TideFishingHook.retrieve", e);
        }
    }

    private static List<Entity> mazeMothersAt(ServerLevel level, Vec3 bobber) {
        EntityType<?> mother = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath(AQUAMIRAE, "maze_mother"));
        return level.getEntities((Entity) null, new AABB(bobber, bobber).inflate(3, 10, 3), e -> e.getType() == mother);
    }

    /** A Tide stone rod with {@code bait} in its bait slot (Tide's bait component, built by reflection). */
    private static ItemStack baitedRod(ResourceLocation bait) throws ReflectiveOperationException {
        ItemStack rod = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Fishing.TIDE, "stone_fishing_rod")));
        rod.set(baitType(), Class.forName("com.li64.tide.data.rods.BaitContents").getConstructor(List.class)
                .newInstance(List.of(new ItemStack(BuiltInRegistries.ITEM.get(bait)))));
        return rod;
    }

    @SuppressWarnings("unchecked")
    private static List<ItemStack> baitLeft(ItemStack rod) {
        Object contents = rod.get(baitType());
        if (contents == null) return List.of();
        try {
            return ((List<ItemStack>) contents.getClass().getMethod("items").invoke(contents)).stream().filter(s -> !s.isEmpty()).toList();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Tide's BaitContents.items", e);
        }
    }

    @SuppressWarnings("unchecked")
    private static DataComponentType<Object> baitType() {
        return (DataComponentType<Object>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath(Fishing.TIDE, "bait_contents"));
    }
}
