package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.wiring.Wiring;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SyllabaryGameTest {
    private SyllabaryGameTest() {}

    static RuneEntity rune(ServerLevel world, BlockPos pos, UUID owner, ItemStack page, Direction face) {
        world.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
        world.setBlock(pos, Runes.RUNE.get().defaultBlockState(), 3);
        var rune = (RuneEntity)world.getBlockEntity(pos);
        var tag = new CompoundTag();
        tag.putUUID("Owner", owner);
        tag.putString("Face", face.getName());
        tag.put("Spell", page.save(world.registryAccess()));
        tag.putInt("Energy", 400);
        rune.loadAdditional(tag, world.registryAccess());
        rune.setChanged();
        return rune;
    }

    static Syllabary circle(ServerLevel world, BlockPos pos, UUID owner, ItemStack page) {
        for (int x = -3; x <= 3; x++) for (int z = 0; z <= 6; z++) {
            boolean rim = Math.abs(x) == 3 || z == 0 || z == 6;
            var floor = rim ? Blocks.POLISHED_BLACKSTONE : Blocks.STONE;
            world.setBlock(pos.offset(x, 0, z), floor.defaultBlockState(), 3);
            if (!rim) world.setBlock(pos.offset(x, 1, z), Blocks.STONE.defaultBlockState(), 3);
        }
        world.setBlock(pos, Runes.DESK.get().defaultBlockState().setValue(SyllabaryBlock.FACING, Direction.SOUTH), 3);
        var desk = (Syllabary)world.getBlockEntity(pos);
        desk.owner = owner;
        desk.ink = 24;
        desk.add(400);
        var center = desk.center();
        rune(world, center.north(), owner, new ItemStack(Items.PRISMARINE_SHARD), Direction.SOUTH);
        rune(world, center.south(), owner, new ItemStack(Items.QUARTZ), Direction.SOUTH);
        for (int side : new int[]{-1, 1}) {
            var column = center.east(side);
            rune(world, column.north(), owner, new ItemStack(Items.GOLD_NUGGET), Direction.SOUTH);
            rune(world, column, owner, side == -1 ? page : new ItemStack(Items.GOLD_NUGGET), Direction.SOUTH);
            rune(world, column.south(), owner, new ItemStack(Items.GOLD_NUGGET), side == -1 ? Direction.EAST : Direction.WEST);
        }
        return desk;
    }

    static byte[] drawing(boolean outer) {
        var image = new byte[128];
        for (int y = 4; y < 28; y++) for (int x = 4; x < 28; x++) {
            int dx = Math.abs(2*x - 31), dy = Math.abs(2*y - 31);
            if (outer ? Math.abs(dx + dy - 22) <= 2 || dx == 1 : dx == 1 || Math.abs(dx - dy) <= 1 && dy < 17) {
                int bit = y * 32 + x;
                image[bit >> 3] |= (byte)(1 << (bit & 7));
            }
        }
        return image;
    }

    static int count(RuneEntity rune) {
        return rune.saveWithoutMetadata(rune.getLevel().registryAccess()).getInt("Count");
    }

    @GameTest(template="syllabary_test", batch="syllabary", timeoutTicks=520)
    public static void nestedCircle(GameTestHelper h) {
        if (!Runes.SYLLABARY) { h.succeed(); return; }
        var world = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 1));
        var owner = new UUID(42, 15);
        var a = circle(world, pos, owner, new ItemStack(Wiring.TIMER_1S_ITEM.get()));
        var first = drawing(false);
        h.assertTrue(!a.encode(world, new byte[Syllabary.BYTES]), "Blank binding");
        a.ink = 1;
        h.assertTrue(!a.encode(world, first) && a.ink == 1, "Shortage leaves the well intact");
        a.ink = 24;
        h.assertTrue(a.encode(world, first), a.status(world));
        h.assertTrue(a.ink == 24 - Syllabary.price(first), "Ink debit");
        h.assertTrue(!a.encode(world, first), "Duplicate binding");
        var saved = a.saveWithoutMetadata(world.registryAccess());
        a.loadAdditional(saved, world.registryAccess());
        h.assertTrue(java.util.Arrays.equals(a.pixels, first), "Drawing survives reload");
        var b = circle(world, pos.east(12), owner, a.copy());
        h.assertTrue(b.encode(world, drawing(true)), b.status(world));
        var sign = rune(world, pos.east(27).above(), owner, b.copy(), Direction.EAST);
        var output = rune(world, sign.getBlockPos().east(), owner, new ItemStack(Wiring.TIMER_1S_ITEM.get()), Direction.EAST);
        var outside = rune(world, pos.east(28).north().above(), owner, b.copy(), Direction.EAST);
        h.assertTrue(Syllabary.source(world, outside) == null, "Outside the sphere");
        var inner = (RuneEntity)world.getBlockEntity(a.center().west());
        var trigger = sign.getBlockPos().west();
        world.setBlock(trigger.below(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        world.setBlock(trigger, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR), 3);
        Runnable toggle = () -> ((LeverBlock)Blocks.LEVER).pull(world.getBlockState(trigger), world, trigger, null);
        h.runAfterDelay(12, () -> {
            h.assertTrue(Syllabary.source(world, sign) == b && b.route(world, true).problem() == null, b.status(world));
            toggle.run();
            h.assertTrue(world.hasNeighborSignal(sign.getBlockPos()), "Powered lever reaches the outer sign");
        });
        h.runAfterDelay(16, () -> {
            var tag = sign.saveWithoutMetadata(world.registryAccess());
            h.assertTrue(sign.live(), "Outer sign is unpowered");
            h.assertTrue(tag.getBoolean("Input"), "Lever not sampled " + world.hasNeighborSignal(sign.getBlockPos()));
            h.assertTrue(sign.getBlockState().getValue(RuneBlock.ACTIVE), "No outer pulse · " + b.status(world));
        });
        h.runAfterDelay(24, () -> toggle.run());
        h.runAfterDelay(150, () -> {
            h.assertTrue(count(inner) == 1 && count(output) == 1, "Nested count " + count(inner) + " / " + count(output));
            a.add(-a.stored());
            toggle.run();
        });
        h.runAfterDelay(190, () -> {
            h.assertTrue(count(inner) == 1 && count(output) == 1, "Blocked while inner desk is empty");
            toggle.run();
            a.add(100);
        });
        h.runAfterDelay(205, () -> toggle.run());
        h.runAfterDelay(360, () -> {
            h.assertTrue(count(inner) == 2 && count(output) == 2, "Fresh pulse after recovery");
            h.assertTrue(b.charge == 399 && b.debt > 0, "Persistent upkeep");
            world.setBlock(a.getBlockPos().west(), Blocks.STONE.defaultBlockState(), 3);
            h.assertTrue(b.route(world, true).problem() != null, "Broken inner frame blocks the outer circle");
            h.succeed();
        });
    }
}
