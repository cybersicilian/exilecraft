package com.cybersicilian.exile_core.world.gen;

import java.nio.file.Files;
import java.nio.file.Path;

/** Prints a plan's fitted grades: a file holds width and depth, a row of plot floors, then the marked columns as 0 and 1. */
final class HouseProbe {
    public static void main(String[] args) throws Exception {
        String[] part = Files.readString(Path.of(args[0])).trim().split("\\s+");
        int w = Integer.parseInt(part[0]), d = Integer.parseInt(part[1]);
        int[] floors = new int[w/16 * (d/16)], grade = new int[w*d];
        for (int i=0;i<floors.length;i++) floors[i] = Integer.parseInt(part[i+2]);
        boolean[] level = new boolean[w*d];
        for (int i=0;i<level.length;i++) level[i] = part[floors.length+2].charAt(i)=='1';
        var grid = new TerraceGrid(w,d,floors);
        for (int i=0;i<grade.length;i++) grade[i] = grid.shift(i%w,i/w);
        HouseGrades.fit(w,level,grade);
        var out = new StringBuilder();
        for (int g : grade) out.append(g).append(' ');
        System.out.println(out);
    }
}
