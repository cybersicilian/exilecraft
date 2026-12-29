package com.cybersicilian.exile_core.budget;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.zip.ZipFile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/** Real template NBT, positions and records. One offline state token per exact saved palette entry. */
public final class CheckTemplateBlocks {
    private static final List<StructureBlockInfo[]> held = new ArrayList<>();
    private static final HashMap<CompoundTag, BlockState> states = new HashMap<>();
    private static final com.sun.management.ThreadMXBean cpu =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static long allocated, entries, tagged;

    private static long live() {
        System.gc();
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    private static void check() {
        var first = new BlockState();
        var second = new BlockState();
        var origin = TemplatePositions.get(0, 0, 0);
        var hit = TemplatePositions.block(origin, first, null);
        assert hit == TemplatePositions.block(origin, first, null);
        var other = TemplatePositions.block(origin, second, null);
        assert other != hit && other.state() == second;
        var tag = new CompoundTag();
        var data = TemplatePositions.block(origin, first, tag);
        assert data.nbt() == tag && data != TemplatePositions.block(origin, first, tag);
        tag.putInt("v", 1);
        assert hit.nbt() == null && TemplatePositions.block(origin, first, null).nbt() == null;
        for (var p : List.of(origin.mutable(), new BlockPos(-1,0,0), new BlockPos(48,0,0),
                new BlockPos(0,32,0), new BlockPos(0,0,48))) {
            assert TemplatePositions.block(p, first, null) != TemplatePositions.block(p, first, null);
        }
        // The same state at local indices 0 and 65536 occupies the same slot.
        var far = TemplatePositions.get(16, 28, 21);
        assert TemplatePositions.block(far, first, null).pos() == far;
        var back = TemplatePositions.block(origin, first, null);
        assert back != hit && back.pos() == origin && back.state() == first;
        TemplatePositions.clearBlocks();
        assert back != TemplatePositions.block(origin, first, null);
        TemplatePositions.clearBlocks();
    }

    private static void read(ListTag palette, ListTag blocks, boolean share) {
        var tokens = new BlockState[palette.size()];
        for (int i = 0; i < tokens.length; i++)
            tokens[i] = states.computeIfAbsent(palette.getCompound(i), k -> new BlockState());
        var records = new StructureBlockInfo[blocks.size()];
        long start = cpu.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < records.length; i++) {
            var b = blocks.getCompound(i);
            var coords = b.getList("pos", Tag.TAG_INT);
            var pos = TemplatePositions.get(coords.getInt(0), coords.getInt(1), coords.getInt(2));
            var state = tokens[b.getInt("state")];
            var tag = b.contains("nbt") ? b.getCompound("nbt") : null;
            if (tag != null) tagged++;
            var info = share ? TemplatePositions.block(pos, state, tag) : new StructureBlockInfo(pos, state, tag);
            assert info.pos() == pos && info.state() == state && info.nbt() == tag;
            records[i] = info;
        }
        allocated += cpu.getCurrentThreadAllocatedBytes() - start;
        entries += records.length;
        held.add(records);
    }

    public static void main(String[] args) throws Exception {
        check();
        boolean share = Boolean.parseBoolean(args[1]);
        int interval = Integer.parseInt(args[2]);
        int files = 0;
        long before = live();
        try (var listing = Files.list(Path.of(args[0]))) {
            for (var path : listing.sorted().toList()) {
                if (!path.getFileName().toString().matches("(AdditionalStructures|Explorify|MoogsVoyager|dungeons-and-taverns-v).*\\.jar")) continue;
                try (var jar = new ZipFile(path.toFile())) {
                    int n = 0;
                    for (var e : Collections.list(jar.entries())) {
                        if (!e.getName().contains("/structure/") || !e.getName().endsWith(".nbt") || e.getSize()>100000) continue;
                        if (++n > 64) break;
                        try (var in = jar.getInputStream(e)) {
                            var root = NbtIo.readCompressed(in, NbtAccounter.create(32L << 20));
                            var blocks = root.getList("blocks", Tag.TAG_COMPOUND);
                            if (root.contains("palettes")) {
                                for (var p : root.getList("palettes", Tag.TAG_LIST)) read((ListTag)p, blocks, share);
                            } else read(root.getList("palette", Tag.TAG_COMPOUND), blocks, share);
                            files++;
                            if (interval > 0 && files % interval == 0) TemplatePositions.clearBlocks();
                        }
                    }
                }
            }
        }
        assert entries > 0 && tagged > 0 && states.size() > 1;
        long retained = live() - before;
        System.out.printf("compact=%s share=%s sweep=%d files=%d palettes=%d blocks=%d tagged=%d states=%d allocated=%d retained=%d%n",
                Boolean.getBoolean("exilecraft.compact"), share, interval, files, held.size(), entries, tagged, states.size(), allocated, retained);
    }
}
