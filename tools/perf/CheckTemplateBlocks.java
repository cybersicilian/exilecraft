package com.cybersicilian.exile_core.budget;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
        for (var p : List.of(origin.mutable(), new BlockPos(-1,0,0), new BlockPos(96,0,0),
                new BlockPos(0,96,0), new BlockPos(0,0,96), new BlockPos(Integer.MAX_VALUE,0,0))) {
            assert TemplatePositions.block(p, first, null) != TemplatePositions.block(p, first, null);
        }
        // Indices 0 and 65536 have separate primary entries and collide only in the fallback table.
        var far = TemplatePositions.get(16, 28, 21);
        assert TemplatePositions.block(far, first, null).pos() == far;
        assert TemplatePositions.block(origin, first, null) == hit;
        assert TemplatePositions.block(far, second, null).pos() == far;
        var back = TemplatePositions.block(origin, second, null);
        assert back != other && back.pos() == origin && back.state() == second;
        for (var p : List.of(new BlockPos(48,0,0), new BlockPos(0,32,0), new BlockPos(0,0,48),
                new BlockPos(95,95,95), new BlockPos(87,95,95), new BlockPos(95,87,95), new BlockPos(95,95,87))) {
            var record = TemplatePositions.block(p, first, null);
            assert TemplatePositions.get(p.getX(), p.getY(), p.getZ()) == p;
            assert record == TemplatePositions.block(p, first, null);
            assert TemplatePositions.block(p, first, tag).nbt() == tag;
            assert record == TemplatePositions.block(p, first, null);
            assert TemplatePositions.block(p, second, null).state() == second;
            assert record.state() == first && record.nbt() == null;
            var separate = new BlockPos(p.getX(), p.getY(), p.getZ());
            assert TemplatePositions.block(separate, second, null).pos() == separate;
            var mutable = p.mutable();
            var mutableInfo = TemplatePositions.block(mutable, second, null);
            assert mutableInfo.pos() == mutable && mutableInfo != TemplatePositions.block(mutable, second, null);
            mutable.move(1, 1, 1);
            assert TemplatePositions.get(p.getX(), p.getY(), p.getZ()) == separate;
        }
        var outside = TemplatePositions.get(95, 95, 95);
        TemplatePositions.clearBlocks();
        assert TemplatePositions.get(95, 95, 95) != outside;
        assert TemplatePositions.block(origin, first, null) != hit;
        TemplatePositions.clearBlocks();
    }

    private static void concurrent() throws Exception {
        var state = new BlockState();
        var next = new BlockState();
        try (var pool = Executors.newFixedThreadPool(3)) {
            List<Future<?>> work = new ArrayList<>();
            for (int worker = 0; worker < 3; worker++) {
                int id = worker;
                work.add(pool.submit(() -> {
                    for (int i = 0; i < 8192; i++) {
                        if (id == 0 && i % 1024 == 0) TemplatePositions.clearBlocks();
                        int x = (i & 15) + ((i & 16) == 0 ? 0 : 80);
                        int y = (i >> 5) & 15, z = (i >> 9) & 15;
                        var pos = TemplatePositions.get(x, y, z);
                        var token = (id & 1) == 0 ? state : next;
                        var info = TemplatePositions.block(pos, token, null);
                        assert info.state() == token && info.pos() == pos && info.nbt() == null;
                        assert pos.getX() == x && pos.getY() == y && pos.getZ() == z;
                    }
                }));
            }
            for (var future : work) future.get();
        }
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
            assert pos.getX() == coords.getInt(0) && pos.getY() == coords.getInt(1) && pos.getZ() == coords.getInt(2);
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
        String group = args.length == 4 ? args[3] : "small";
        String pattern = switch (group) {
            case "small" -> "(AdditionalStructures|Explorify|MoogsVoyager|dungeons-and-taverns-v)";
            case "medium" -> "(MoogsEndStructures|MoogsVoyager|YungsBetterJungleTemples|dungeons-and-taverns-v)";
            case "large" -> "(Incendium_|YungsBetterOceanMonuments|legendary_monsters)";
            default -> throw new IllegalArgumentException(group);
        };
        if (group.equals("large")) concurrent();
        boolean share = Boolean.parseBoolean(args[1]);
        int interval = Integer.parseInt(args[2]);
        long before = live();
        long start = cpu.getCurrentThreadCpuTime();
        int files = load(Path.of(args[0]), pattern, group, share, interval);
        long nanos = cpu.getCurrentThreadCpuTime() - start;
        assert entries > 0 && tagged > 0 && states.size() > 1;
        if (group.equals("medium")) assert files == 42 && entries == 2814276;
        if (group.equals("large")) assert files == 12 && entries == 5372071;
        long retained = live() - before;
        TemplatePositions.clearBlocks();
        long swept = live() - before;
        System.out.printf("compact=%s share=%s sweep=%d files=%d palettes=%d blocks=%d tagged=%d states=%d "
                        + "allocated=%d retained=%d swept=%d group=%s cpuNs=%d%n",
                Boolean.getBoolean("exilecraft.compact"), share, interval, files, held.size(), entries, tagged,
                states.size(), allocated, retained, swept, group, nanos);
    }

    private static int load(Path mods, String pattern, String group, boolean share, int interval) throws Exception {
        int files = 0;
        try (var listing = Files.list(mods)) {
            for (var path : listing.sorted().toList()) {
                if (!path.getFileName().toString().matches(pattern + ".*\\.jar")) continue;
                try (var jar = new ZipFile(path.toFile())) {
                    int n = 0;
                    for (var e : Collections.list(jar.entries())) {
                        String name = e.getName();
                        if (!name.contains("/structure/") || !name.endsWith(".nbt")) continue;
                        boolean selected = switch (group) {
                            case "small" -> e.getSize() <= 100000 && n < 64;
                            case "medium" -> e.getSize() > 100000 && e.getSize() <= 500000 && n < 16;
                            default -> name.equals("data/incendium/structure/sanctum/top.nbt")
                                    || name.equals("data/betteroceanmonuments/structure/start.nbt")
                                    || name.matches("data/legendary_monsters/structure/space_station_(main|part[1-9])[.]nbt");
                        };
                        if (!selected) continue;
                        n++;
                        try (var in = jar.getInputStream(e)) {
                            var reader = group.equals("small") ? NbtAccounter.create(32L << 20) : new TemplateInput();
                            var root = NbtIo.readCompressed(in, reader);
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
        return files;
    }
}
