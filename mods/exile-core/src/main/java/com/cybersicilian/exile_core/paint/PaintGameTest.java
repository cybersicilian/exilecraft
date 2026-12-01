package com.cybersicilian.exile_core.paint;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.body.Grime;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Paint (#1555): it keeps through a chunk save and its sync; breaking or replacing a block clears it and a state change
 * keeps it; soap scrapes it; the roller paints nine for nine uses; the sprayer paints what you place; a piston and a
 * fall carry it; the recipes make the right pots.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PaintGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    private static final int RED = Paint.colour(DyeColor.RED);

    private PaintGameTest() {}

    private static int paintAt(GameTestHelper h, BlockPos rel) { return Paints.get(h.getLevel(), h.absolutePos(rel)); }

    @GameTest(template = "empty")
    public static void paintKeepsThroughAChunkSaveAndItsSync(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.setBlock(AT, Blocks.CALCITE);
        BlockPos pos = h.absolutePos(AT);
        int paint = Paint.withGlow(RED, true);
        Paints.set(level, pos, paint);
        LevelChunk chunk = level.getChunkAt(pos);
        CompoundTag saved = ChunkSerializer.write(level, chunk);
        RegionStorageInfo info = new RegionStorageInfo("paint_test", level.dimension(), "chunk");
        LevelChunk loaded = ((ImposterProtoChunk) ChunkSerializer.read(level, level.getPoiManager(), info, chunk.getPos(), saved)).getWrapped();
        ChunkPaint reloaded = loaded.getExistingDataOrNull(Paints.CHUNK.get());
        h.assertTrue(reloaded != null && reloaded.get(pos) == paint, "the paint keeps through a save: " + reloaded);

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        ChunkPaint server = new ChunkPaint();
        server.put(pos, paint);
        ChunkPaint.SYNC.write(buf, server, true);
        ChunkPaint sent = ChunkPaint.SYNC.read(chunk, buf, null);
        h.assertTrue(sent.get(pos) == paint, "the chunk's paint goes out in full when it is sent");
        server.put(pos.above(), RED);
        buf.clear();
        ChunkPaint.SYNC.write(buf, server, false);
        ChunkPaint.SYNC.read(chunk, buf, sent);
        h.assertTrue(sent.get(pos.above()) == RED && sent.get(pos) == paint, "a change goes out as a delta");

        Paints.set(level, pos, Paint.NONE);
        LevelChunk cleared = ((ImposterProtoChunk) ChunkSerializer.read(level, level.getPoiManager(), info, chunk.getPos(),
                ChunkSerializer.write(level, chunk))).getWrapped();
        ChunkPaint none = cleared.getExistingDataOrNull(Paints.CHUNK.get());
        h.assertTrue(none == null || none.get(pos) == Paint.NONE, "cleared paint stays cleared through a save");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void breakingClearsPaintAndAStateChangeKeepsIt(GameTestHelper h) {
        h.setBlock(AT, Blocks.REDSTONE_LAMP);
        Paints.set(h.getLevel(), h.absolutePos(AT), RED);
        h.setBlock(AT, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true));
        h.assertTrue(paintAt(h, AT) == RED, "a lamp lighting keeps its paint");
        h.getLevel().destroyBlock(h.absolutePos(AT), false);
        h.assertTrue(paintAt(h, AT) == Paint.NONE, "breaking the lamp clears its paint");
        h.setBlock(AT, Blocks.STONE);
        Paints.set(h.getLevel(), h.absolutePos(AT), RED);
        h.setBlock(AT, Blocks.DIRT);
        h.assertTrue(paintAt(h, AT) == Paint.NONE, "a block replaced by another loses its paint");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void soapScrapesPaintOff(GameTestHelper h) {
        ServerPlayer player = MockPlayers.join(h, "paint_soap");
        try {
            h.setBlock(AT, Blocks.CALCITE);
            BlockPos pos = h.absolutePos(AT);
            Paints.set(h.getLevel(), pos, Paint.withGhost(RED, true));
            ItemStack soap = BuiltInRegistries.ITEM.getTag(Grime.SOAPS).flatMap(t -> t.stream().findFirst())
                    .map(item -> new ItemStack(item, 2)).orElse(ItemStack.EMPTY);
            if (soap.isEmpty()) {
                soap = new ItemStack(Items.PAPER, 2);   // no soap mod in this run: the scrape itself
                PaintUse.scrape(h.getLevel(), pos, player, soap);
            } else {
                player.setItemInHand(InteractionHand.MAIN_HAND, soap);
                var e = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos, hit(pos, Direction.UP));
                PaintUse.soaped(e);
                h.assertTrue(e.isCanceled(), "soap on paint is the scrape, not the soap's own use");
            }
            h.assertTrue(paintAt(h, AT) == Paint.NONE, "soap scrapes the paint and its coats off");
            h.assertTrue(soap.getCount() == 1, "one soap is used up");
            h.assertFalse(PaintUse.scrape(h.getLevel(), pos, player, soap), "an unpainted block takes no soap");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }

    @GameTest(template = "empty")
    public static void theRollerPaintsNineForNineUses(GameTestHelper h) {
        ServerPlayer player = MockPlayers.join(h, "paint_roller");
        try {
            List<BlockPos> wall = new ArrayList<>();
            for (int x = 0; x <= 2; x++) for (int y = 1; y <= 3; y++) wall.add(new BlockPos(x, y, 2));
            wall.forEach(p -> h.setBlock(p, Blocks.CALCITE));
            h.setBlock(new BlockPos(1, 2, 3), Blocks.CALCITE);   // behind the wall: not in the face's plane
            ItemStack pot = PaintItem.of(PaintKind.BLUE);
            player.setItemInHand(InteractionHand.MAIN_HAND, pot);
            player.setShiftKeyDown(true);
            BlockPos centre = h.absolutePos(new BlockPos(1, 2, 2));
            pot.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(centre, Direction.NORTH)));
            int blue = Paint.colour(DyeColor.BLUE);
            for (BlockPos p : wall) h.assertTrue(paintAt(h, p) == blue, "the roller paints " + p);
            h.assertTrue(paintAt(h, new BlockPos(1, 2, 3)) == Paint.NONE, "only the nine in the clicked face");
            h.assertTrue(pot.getDamageValue() == 9, "nine blocks take nine uses, took " + pot.getDamageValue());

            ItemStack last = PaintItem.of(PaintKind.RED);
            last.setDamageValue(PaintItem.USES - 4);
            player.setItemInHand(InteractionHand.MAIN_HAND, last);
            last.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(centre, Direction.NORTH)));
            long red = wall.stream().filter(p -> paintAt(h, p) == RED).count();
            h.assertTrue(red == 4, "a pot with four uses left paints four, painted " + red);
            h.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "a pot run dry leaves its bottle");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }

    @GameTest(template = "empty")
    public static void theSprayerPaintsAPlacedBlock(GameTestHelper h) {
        ServerPlayer player = MockPlayers.join(h, "paint_sprayer");
        try {
            h.setBlock(AT, Blocks.STONE);
            player.moveTo(Vec3.atBottomCenterOf(h.absolutePos(AT.east(2))));
            player.setItemInHand(InteractionHand.OFF_HAND, PaintItem.of(PaintKind.GLOW_COAT));
            ItemStack bricks = new ItemStack(Items.BRICKS, 4);
            player.setItemInHand(InteractionHand.MAIN_HAND, bricks);
            bricks.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(h.absolutePos(AT), Direction.UP)));
            h.assertBlockPresent(Blocks.BRICKS, AT.above());
            h.assertTrue(Paint.glow(paintAt(h, AT.above())), "the placed bricks have the Glow Coat");
            h.assertTrue(player.getOffhandItem().getDamageValue() == 1, "one use for the placed block");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }

    @GameTest(template = "empty")
    public static void aPistonPushCarriesPaint(GameTestHelper h) {
        BlockPos piston = new BlockPos(0, 2, 1), block = piston.east();
        h.setBlock(piston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
        h.setBlock(block, Blocks.CALCITE);
        int lime = Paint.colour(DyeColor.LIME);
        Paints.set(h.getLevel(), h.absolutePos(piston), RED);
        Paints.set(h.getLevel(), h.absolutePos(block), lime);
        h.setBlock(piston.below(), Blocks.REDSTONE_BLOCK);
        h.succeedWhen(() -> {
            h.assertBlockPresent(Blocks.CALCITE, block.east());
            h.assertTrue(paintAt(h, block.east()) == lime, "the pushed block keeps its paint");
            h.assertTrue(paintAt(h, block) == Paint.NONE, "the piston's head takes none");
            h.assertTrue(paintAt(h, piston) == RED, "the piston keeps its own paint as it extends");
        });
    }

    @GameTest(template = "empty")
    public static void aFallingBlockCarriesPaint(GameTestHelper h) {
        BlockPos top = new BlockPos(1, 4, 1), floor = new BlockPos(1, 1, 1);
        h.setBlock(floor, Blocks.STONE);
        h.setBlock(floor.above(), Blocks.AIR);       // the one-block template's barrier ceiling is here
        h.setBlock(floor.above(2), Blocks.AIR);
        h.setBlock(top, Blocks.SAND);   // falls on its next tick, two ticks on
        int pink = Paint.colour(DyeColor.PINK);
        Paints.set(h.getLevel(), h.absolutePos(top), pink);
        h.succeedWhen(() -> {
            h.assertBlockPresent(Blocks.SAND, floor.above());
            h.assertTrue(paintAt(h, floor.above()) == pink, "the sand keeps its paint where it lands");
        });
    }

    @GameTest(template = "empty")
    public static void theRecipesMakeTheRightPots(GameTestHelper h) {
        assertMakes(h, List.of(new ItemStack(Items.RED_DYE), new ItemStack(Items.EGG), new ItemStack(Items.GLASS_BOTTLE)), PaintKind.RED);
        assertMakes(h, List.of(new ItemStack(Items.GLASS_BOTTLE), new ItemStack(Items.HONEYCOMB), new ItemStack(Items.LIGHT_BLUE_DYE)), PaintKind.LIGHT_BLUE);
        assertMakes(h, List.of(new ItemStack(Items.GLOW_INK_SAC), new ItemStack(Items.EGG), new ItemStack(Items.GLASS_BOTTLE)), PaintKind.GLOW_COAT);
        assertMakes(h, List.of(new ItemStack(Items.PHANTOM_MEMBRANE), new ItemStack(Items.HONEYCOMB), new ItemStack(Items.GLASS_BOTTLE)), PaintKind.GHOST_COAT);
        ItemStack made = PaintItem.of(PaintKind.RED);
        h.assertTrue(made.getMaxDamage() == PaintItem.USES, "a pot holds 32 uses");
        h.assertTrue(made.getHoverName().getContents() instanceof TranslatableContents t && t.getKey().equals("item.exile_core.paint.red"),
                "a pot of red paint is named for it: " + made.getHoverName());
        h.succeed();
    }

    private static void assertMakes(GameTestHelper h, List<ItemStack> items, PaintKind kind) {
        CraftingInput input = CraftingInput.of(3, 1, items);
        ItemStack made = h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel())
                .map(r -> r.value().assemble(input, h.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
        h.assertTrue(made.is(Paints.PAINT.get()) && PaintItem.kind(made) == kind, items + " should make " + kind + ", made " + made);
    }

    private static BlockHitResult hit(BlockPos pos, Direction face) {
        return new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false);
    }
}
