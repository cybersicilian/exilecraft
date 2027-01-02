package com.cybersicilian.exile.rules.multiblock.plan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * Spend available substitutes in declared order, pricing shortfalls at the minimum.
 * Splitting a symbol in the drawing must never narrow the set accepted in the world.
 * The extra characters are local to a drawing, never persisted as formation keys.
 */
public record StockPalette(List<List<String>> layers, Map<Character, Character> aliases) {
    public static BlockPlan allocate(BlockPlan base, char key, List<String> allowed,
                                     ToIntFunction<String> carried) {
        if (allowed.isEmpty() || base.unresolved().contains(key)) return base;
        var remaining = new LinkedHashMap<String, Integer>();
        for (String block : allowed) remaining.putIfAbsent(block, Math.max(0, carried.applyAsInt(block)));
        var cells = new ArrayList<BlockPlan.Cell>(base.cells().size());
        for (var cell : base.cells()) {
            if (cell.key() != key) {
                cells.add(cell);
                continue;
            }
            String choice = allowed.getFirst();
            for (var option : remaining.entrySet()) {
                if (option.getValue() > 0) {
                    choice = option.getKey();
                    option.setValue(option.getValue() - 1);
                    break;
                }
            }
            cells.add(new BlockPlan.Cell(cell.x(), cell.y(), cell.z(), key, choice));
        }
        return new BlockPlan(base.sizeX(), base.sizeY(), base.sizeZ(), cells, base.unresolved());
    }

    /** The first concrete choice keeps its glyph. Allocate another only for a different choice. */
    public static StockPalette draw(List<List<String>> layers, Set<Character> reserved, BlockPlan plan,
                                    Map<Character,String> chosen) {
        var glyphs = new HashMap<Character,Map<String,Character>>();
        var aliases = new HashMap<Character,Character>();
        int next = 0xe000;
        Map<Integer,char[]> lines = new HashMap<>();
        for (var c : plan.cells()) {
            var first = chosen.putIfAbsent(c.key(), c.block());
            if (first == null || first.equals(c.block())) continue;
            var variants = glyphs.computeIfAbsent(c.key(), ignored -> new HashMap<>());
            Character glyph = variants.get(c.block());
            if (glyph == null) {
                while (next <= 0xf8ff && reserved.contains((char)next)) next++;
                if (next > 0xf8ff) throw new IllegalArgumentException("Plan exceeds alternate material limit");
                glyph = (char)next++;
                variants.put(c.block(), glyph);
                aliases.put(glyph, c.key());
                chosen.put(glyph, c.block());
            }
            int line = c.y() * plan.sizeZ() + c.z();
            lines.computeIfAbsent(line, ignored -> layers.get(c.y()).get(c.z()).toCharArray())[c.x()] = glyph;
        }
        if (aliases.isEmpty()) return new StockPalette(layers, Map.of());
        List<List<String>> edited = new ArrayList<>(layers.size());
        for (int y = 0; y < layers.size(); y++) {
            var row = new ArrayList<>(layers.get(y));
            for (int z = 0; z < row.size(); z++) {
                var text = lines.get(y * plan.sizeZ() + z);
                if (text != null) row.set(z, new String(text));
            }
            edited.add(List.copyOf(row));
        }
        return new StockPalette(List.copyOf(edited), Map.copyOf(aliases));
    }
}
