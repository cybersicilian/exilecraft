package com.cybersicilian.exile_genomics.library;

import com.cybersicilian.exile_core.holder.HolderItem;
import com.cybersicilian.exile_core.holder.HolderLines;
import com.cybersicilian.exile_genomics.ExileGenomics;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The seed library (#2684, docs/holders.md § Seed library): lines stay whole and sit beside their kind, a line comes
 * back out as a seed packet of it, hoppers put in but never take out, and a broken library drops its seeds packed.
 * Lines are told apart here by a custom name, which is a component like a genome.
 */
@GameTestHolder(ExileGenomics.MODID)
@PrefixGameTestTemplate(false)
public final class SeedLibraryGameTest {
    private static final BlockPos AT = new BlockPos(1, 1, 1);

    private SeedLibraryGameTest() {}

    private static ItemStack named(ItemStack stack, String name) {
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static SeedLibraryEntity place(GameTestHelper h) {
        h.setBlock(AT, SeedLibrary.BLOCK.get());
        return h.getLevel().getBlockEntity(h.absolutePos(AT)) instanceof SeedLibraryEntity e ? e : null;
    }

    @GameTest(template = "empty")
    public static void linesStayWholeBesideTheirKindAndComeOutAsAPacket(GameTestHelper h) {
        SeedLibraryEntity lib = place(h);
        if (lib == null) { h.fail("no seed library block entity"); return; }
        lib.insert(named(new ItemStack(Items.WHEAT_SEEDS, 5), "Goldrush"));
        lib.insert(new ItemStack(Items.BEETROOT_SEEDS, 3));
        lib.insert(new ItemStack(Items.WHEAT_SEEDS, 7));
        lib.insert(named(new ItemStack(Items.WHEAT_SEEDS, 2), "Goldrush"));   // joins the Goldrush line
        List<HolderLines.Line> lines = lib.lines();
        if (lines.size() != 3) { h.fail("expected three lines, got " + lines); return; }
        if (!lines.get(0).item().is(Items.WHEAT_SEEDS) || lines.get(0).count() != 7
                || !"Goldrush".equals(lines.get(0).item().getHoverName().getString())) {
            h.fail("the first line should be 7 Goldrush wheat seeds, got " + lines.get(0));
            return;
        }
        if (!lines.get(1).item().is(Items.WHEAT_SEEDS) || lines.get(1).count() != 7) {
            h.fail("plain wheat should sit beside the Goldrush line, got " + lines);
            return;
        }
        if (!lines.get(2).item().is(Items.BEETROOT_SEEDS)) { h.fail("beetroot should come after the wheat, got " + lines); return; }
        ItemStack packet = lib.takePacket(0);
        if (!packet.is(ExileGenomics.SEED_PACKET.get())) { h.fail("a line should come out as a seed packet, got " + packet); return; }
        HolderLines in = HolderItem.lines(packet);
        if (in.lines().size() != 1 || in.total() != 7
                || !"Goldrush".equals(in.lines().getFirst().item().getHoverName().getString())) {
            h.fail("the packet should hold the 7 Goldrush seeds whole, got " + in);
            return;
        }
        if (lib.lines().size() != 2) { h.fail("the emptied line should be gone, got " + lib.lines()); return; }
        int back = lib.insertPacket(packet);
        if (back != 7 || lib.lines().size() != 3) { h.fail("the packet should empty back in, moved " + back + ", lines " + lib.lines()); return; }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void hoppersPutInButNeverTakeOut(GameTestHelper h) {
        SeedLibraryEntity lib = place(h);
        if (lib == null) { h.fail("no seed library block entity"); return; }
        IItemHandler hopper = lib.hopper();
        ItemStack dirt = new ItemStack(Items.DIRT, 4);
        if (hopper.insertItem(0, dirt, false).getCount() != 4) { h.fail("dirt is not a seed and should be refused"); return; }
        ItemStack left = hopper.insertItem(0, new ItemStack(Items.WHEAT_SEEDS, 16), false);
        if (!left.isEmpty() || lib.lines().size() != 1 || lib.lines().getFirst().count() != 16) {
            h.fail("16 wheat seeds should go in from a hopper, left " + left + ", lines " + lib.lines());
            return;
        }
        if (!hopper.extractItem(0, 64, false).isEmpty() || lib.lines().getFirst().count() != 16) {
            h.fail("nothing should come out through a hopper");
            return;
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void brokenItDropsItsSeedsInPackets(GameTestHelper h) {
        SeedLibraryEntity lib = place(h);
        if (lib == null) { h.fail("no seed library block entity"); return; }
        lib.insert(new ItemStack(Items.WHEAT_SEEDS, 20));
        lib.insert(new ItemStack(Items.MELON_SEEDS, 4));
        h.destroyBlock(AT);
        h.runAfterDelay(2, () -> {
            List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(AT)).inflate(2));
            long packets = drops.stream().filter(e -> e.getItem().is(ExileGenomics.SEED_PACKET.get())).count();
            boolean loose = drops.stream().anyMatch(e -> e.getItem().is(Items.WHEAT_SEEDS) || e.getItem().is(Items.MELON_SEEDS));
            if (packets != 2 || loose) h.fail("expected two seed packets and no loose seeds, got " + drops);
            else h.succeed();
        });
    }
}
