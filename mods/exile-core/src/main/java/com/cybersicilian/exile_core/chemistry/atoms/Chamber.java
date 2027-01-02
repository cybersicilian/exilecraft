package com.cybersicilian.exile_core.chemistry.atoms;

import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import java.util.ArrayList;
import java.util.List;

/** A fixed front datum keeps a controller in place while the right, back and roof walls move. */
record Chamber(int width, int height, int depth) {
    static final int MIN = 7;
    static final int MAX = 17;
    static final int FRONT = 3;

    Chamber {
        for (int n : new int[]{width, height, depth}) {
            if (n < MIN || n > MAX) throw new IllegalArgumentException("Chamber axis: " + n);
        }
    }

    long capacity() { return 65536L * (width - 2) * (height - 2) * (depth - 2); }

    MultiblockPattern pattern(MultiblockPattern template) {
        var layers = new ArrayList<List<String>>();
        for (int y = 0; y < height; y++) {
            var layer = new ArrayList<String>();
            for (int z = 0; z < depth; z++) {
                var row = new StringBuilder();
                for (int x = 0; x < width; x++) row.append(cell(x, y, z));
                layer.add(row.toString());
            }
            layers.add(layer);
        }
        return new MultiblockPattern(layers, 'C', template.keys(), template.addonSlots(), template.addons());
    }

    private char cell(int x, int y, int z) {
        if (z == depth - 1 && y == 1) {
            if (x == FRONT) return 'C';
            if (x == FRONT - 2) return 'I';
            if (x == FRONT + 2) return 'O';
        }
        if (y == 0 || y == height - 1) return 'S';
        boolean side = x == 0 || x == width - 1;
        boolean end = z == 0 || z == depth - 1;
        if (side && end) return 'S';
        if (side || end) return 'G';
        return 'A';
    }
}
