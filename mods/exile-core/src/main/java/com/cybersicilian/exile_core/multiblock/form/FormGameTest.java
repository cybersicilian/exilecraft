package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile.rules.multiblock.form.FormSpec;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Forming in a running server (#2298; {@code runGameTestServer}). Each test builds the trip hammer forge
 * ({@code data/exile_core/exile/multiblocks/trip_hammer_forge.json}) facing south from each key's first matcher, then
 * strikes it with the first item of {@code #exile_core:forming_hammers}. Without that definition or any hammer the
 * tests pass as skipped. Each runs in a batch of its own so frames never overlap, and clears its frame at the end.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FormGameTest {
    private FormGameTest() {}

    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "trip_hammer_forge");

    /** A built frame, in test coordinates: the controller, the replaced cells' blocks, the cell to strike, the hammer. */
    private record Frame(BlockPos controller, Map<BlockPos, BlockState> placed, BlockPos struck, ItemStack hammer,
                         MultiblockPattern.Bounds bounds) {}

    @GameTest(template = "empty", batch = "exile_form_strike")
    public static void aStruckFrameForms(GameTestHelper h) {
        Frame f = build(h);
        if (f == null) return;
        h.assertTrue(strike(h, f) == FormService.Outcome.FORMED, "a complete frame did not form");
        h.assertBlockPresent(FormRegistry.MASTER.get(), f.controller());
        f.placed().keySet().forEach(p -> { if (!p.equals(f.controller())) h.assertBlockPresent(FormRegistry.PART.get(), p); });
        clear(h, f);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "exile_form_break")
    public static void breakingOnePartGivesTheFrameBack(GameTestHelper h) {
        Frame f = build(h);
        if (f == null) return;
        h.assertTrue(strike(h, f) == FormService.Outcome.FORMED, "a complete frame did not form");
        h.getLevel().destroyBlock(h.absolutePos(f.struck()), true);
        f.placed().forEach((p, state) -> { if (!p.equals(f.struck())) h.assertBlockPresent(state.getBlock(), p); });
        h.assertBlockNotPresent(FormRegistry.PART.get(), f.struck());
        AABB around = new AABB(h.absolutePos(f.struck())).inflate(2);
        h.assertFalse(h.getLevel().getEntitiesOfClass(ItemEntity.class, around).isEmpty(), "the broken cell's block did not drop");
        clear(h, f);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "exile_form_incomplete")
    public static void anIncompleteFrameDoesNotForm(GameTestHelper h) {
        Frame f = build(h);
        if (f == null) return;
        BlockPos gap = f.placed().keySet().stream().filter(p -> !p.equals(f.struck()) && !p.equals(f.controller())).reduce((a, b) -> b).orElse(null);
        if (gap == null) { clear(h, f); h.succeed(); return; }
        h.setBlock(gap, Blocks.AIR);
        h.assertTrue(strike(h, f) != FormService.Outcome.FORMED, "a frame with a gap formed");
        h.assertBlockNotPresent(FormRegistry.MASTER.get(), f.controller());
        clear(h, f);
        h.succeed();
    }

    private static FormService.Outcome strike(GameTestHelper h, Frame f) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        return FormService.strike(h.getLevel(), h.absolutePos(f.struck()), player, f.hammer());
    }

    /** Builds the frame at rotation 0; null (and the test passed as skipped) when the definition or a hammer is missing. */
    @Nullable
    private static Frame build(GameTestHelper h) {
        Optional<MultiblockDefinition> def = MultiblockTable.INSTANCE.get(ID);
        Optional<FormSpec> spec = FormTable.INSTANCE.get(ID);
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        if (def.isEmpty() || spec.isEmpty() || hammer.isEmpty()) {
            ExileCore.LOGGER.warn("Form GameTest skipped: definition {}, form block or forming hammer missing", ID);
            h.succeed();
            return null;
        }
        MultiblockPattern pattern = def.get().pattern();
        MultiblockPattern.Bounds b = pattern.bounds(0);
        BlockPos controller = new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ());
        place(h, controller, pattern.keys().get(pattern.controller()));
        for (MultiblockPattern.Cell c : pattern.cells(0)) place(h, controller.offset(c.dx(), c.dy(), c.dz()), pattern.keys().get(c.key()));
        Map<BlockPos, BlockState> placed = new LinkedHashMap<>();
        BlockPos struck = controller;
        for (FormLayout.PartCell c : new FormLayout(pattern, 0, spec.get()).cells()) {
            BlockPos p = controller.offset(c.dx(), c.dy(), c.dz());
            BlockState s = h.getBlockState(p);
            if (s.isAir() && !p.equals(controller)) continue;
            placed.put(p, s);
            if (struck.equals(controller) && !p.equals(controller)) struck = p;
        }
        return new Frame(controller, placed, struck, hammer.get(), b);
    }

    /** Puts a cell's first matcher's block there (a tag's first block); air and "any" cells are left empty. */
    private static void place(GameTestHelper h, BlockPos p, @Nullable List<BlockMatcher> matchers) {
        if (matchers == null || matchers.isEmpty()) return;
        BlockMatcher m = matchers.get(0);
        ResourceLocation id = ResourceLocation.tryParse(m.value());
        switch (m.kind()) {
            case EXACT -> { if (id != null) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(block -> h.setBlock(p, block)); }
            case TAG -> { if (id != null) BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK, id))
                    .flatMap(set -> set.stream().findFirst()).ifPresent(block -> h.setBlock(p, block.value())); }
            case AIR -> h.setBlock(p, Blocks.AIR);
            case ANY -> {}
        }
    }

    private static void clear(GameTestHelper h, Frame f) {
        MultiblockPattern.Bounds b = f.bounds();
        h.setBlock(f.controller(), Blocks.AIR);   // the master first: the machine unforms before its cells are cleared
        for (int x = b.minX(); x <= b.maxX(); x++)
            for (int y = b.minY(); y <= b.maxY(); y++)
                for (int z = b.minZ(); z <= b.maxZ(); z++) h.setBlock(f.controller().offset(x, y, z), Blocks.AIR);
        h.killAllEntitiesOfClass(ItemEntity.class);
    }
}
