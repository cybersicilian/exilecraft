package com.cybersicilian.exile_wilderness.world;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.cybersicilian.exile_core.rockhound.CrystalNestBlockEntity;
import com.cybersicilian.exile_core.rockhound.CrystalNests;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.Crystalback;
import com.cybersicilian.exile_wilderness.entity.GemCritterHomes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Gem pockets (#1513): each pocket's configured feature, placed in a block of solid stone with ground over it, digs a
 * hollow with crystal nests of its gem, each lit; one nest broken with a pick gives exactly one rough of that gem. A
 * pocket in another home's rock (granite, netherrack, end stone, banded stone) is tried in that rock's first block.
 * A pocket that names a crystalback (#1514) holds exactly one, of its gem and kept for good.
 * Pockets this run lacks (a mod not in the test run) are simply not registered.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class GemPocketGameTest {
    private static final int HALF = 6, HEIGHT = 22, ORIGIN_Y = 7;

    private GemPocketGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void everyPocketDigsALitVugOfItsNests(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<Map.Entry<ResourceKey<ConfiguredFeature<?, ?>>, ConfiguredFeature<?, ?>>> pockets = level.registryAccess()
                .registryOrThrow(Registries.CONFIGURED_FEATURE).entrySet().stream()
                .filter(e -> e.getKey().location().getNamespace().equals(ExileWilderness.MODID)
                        && e.getKey().location().getPath().startsWith("gem_pocket/")).toList();
        if (pockets.isEmpty()) { helper.fail("no gem pocket features are registered"); return; }
        List<String> failed = new ArrayList<>();
        ServerPlayer player = MockPlayers.join(helper, "gem_pockets");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        try {
            BlockPos base = helper.absolutePos(BlockPos.ZERO).offset(1800, 0, 1800);
            for (int i = 0; i < pockets.size(); i++) {
                String why = one(level, player, pockets.get(i).getValue(), base.offset(i * 32, 0, 0));
                if (why != null) failed.add(pockets.get(i).getKey().location().getPath() + ": " + why);
            }
        } finally {
            MockPlayers.leave(player);
        }
        if (failed.isEmpty()) helper.succeed();
        else helper.fail(failed.size() + " of " + pockets.size() + " pockets: " + String.join("; ", failed));
    }

    /** Places one pocket in a stone block at {@code at}; what went wrong, or null. */
    private static String one(ServerLevel level, ServerPlayer player, ConfiguredFeature<?, ?> feature, BlockPos at) {
        if (!(feature.config() instanceof GemPocketFeature.Config cfg)) return "not a gem pocket";
        var rock = level.registryAccess().registryOrThrow(Registries.BLOCK).getTag(cfg.in())
                .flatMap(t -> t.stream().findFirst()).map(h -> h.value().defaultBlockState()).orElse(Blocks.STONE.defaultBlockState());
        int floor = level.getMinBuildHeight() + 8;
        for (BlockPos p : BlockPos.betweenClosed(at.getX() - HALF, floor, at.getZ() - HALF, at.getX() + HALF, floor + HEIGHT - 1, at.getZ() + HALF)) {
            level.setBlock(p, rock, 2);
        }
        BlockPos origin = new BlockPos(at.getX(), floor + ORIGIN_Y, at.getZ());
        if (!feature.place(level, level.getChunkSource().getGenerator(), level.random, origin)) return "did not place in its own rock";
        List<CrystalNestBlockEntity> nests = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(origin.offset(-4, -4, -4), origin.offset(4, 4, 4))) {
            if (level.getBlockEntity(p) instanceof CrystalNestBlockEntity nest) nests.add(nest);
        }
        if (nests.isEmpty()) return "no nests";
        String critter = critter(level, cfg, origin);
        if (critter != null) return critter;
        CrystalNestBlockEntity nest = nests.get(0);
        BlockPos pos = nest.getBlockPos();
        if (nest.find().isEmpty() || nest.shown().isEmpty()) return "a nest holds no gem";
        if (level.getBlockState(pos).getLightEmission(level, pos) != CrystalNests.LIGHT) return "a nest gives no light";
        ItemStack shown = nest.shown().copy();
        player.gameMode.destroyBlock(pos);
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1.5));
        drops.forEach(ItemEntity::discard);
        if (drops.size() != 1 || drops.get(0).getItem().getCount() != 1) return "broken, it dropped " + drops.stream().map(ItemEntity::getItem).toList();
        ItemStack got = drops.get(0).getItem();
        boolean same = GemStacks.gem(shown).map(g -> GemStacks.gem(got).map(g::equals).orElse(false))
                .orElseGet(() -> ItemStack.isSameItem(shown, got));
        return same ? null : "dropped " + got + ", not its " + shown;
    }

    /** The pocket's crystalback, when its config names one with a home row: one, of its gem, persistent; else null. */
    private static String critter(ServerLevel level, GemPocketFeature.Config cfg, BlockPos origin) {
        List<Crystalback> found = level.getEntitiesOfClass(Crystalback.class, new AABB(origin).inflate(5));
        found.forEach(Crystalback::discard);
        if (cfg.critter().flatMap(GemCritterHomes::of).isEmpty()) return found.isEmpty() ? null : "a crystalback it doesn't name";
        if (found.size() != 1) return found.size() + " crystalbacks, not one";
        Crystalback c = found.get(0);
        if (!c.gem().equals(cfg.critter().get())) return "its crystalback is " + c.gem() + ", not " + cfg.critter().get();
        return c.isPersistenceRequired() ? null : "its crystalback would despawn";
    }
}
