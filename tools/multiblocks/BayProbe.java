package com.cybersicilian.exile_core.multiblock.form;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/** Run against the compiled mod and its game-test classpath. No world or registries required. */
public final class BayProbe {
    public static void main(String[] args) throws Exception {
        int cases = 0;
        for (String file : args) {
            var json = JsonParser.parseString(Files.readString(Path.of(file)));
            for (var entry : json.getAsJsonObject().entrySet()) {
                var plan = Bays.parse(entry.getValue().getAsJsonObject());
                for (Direction front : new Direction[]{Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST}) {
                    var grid = new HashMap<BlockPos, ResourceLocation>();
                    BlockPos origin = new BlockPos(-37, 95, 51);
                    for (int i = 0; i <= plan.limit(); i++) {
                        int n = Bays.count(grid::get, origin, front, plan);
                        if (n != i) throw new AssertionError(file + " expected " + i + " got " + n);
                        for (var cell : plan.cells()) {
                            var p = cell.offset().offset(plan.step().multiply(i));
                            var q = switch (front) {
                                case SOUTH -> p;
                                case WEST -> new BlockPos(-p.getZ(), p.getY(), p.getX());
                                case NORTH -> new BlockPos(-p.getX(), p.getY(), -p.getZ());
                                case EAST -> new BlockPos(p.getZ(), p.getY(), -p.getX());
                                default -> throw new AssertionError();
                            };
                            var before = grid.put(origin.offset(q), cell.block());
                            if (before != null && !before.equals(cell.block())) throw new AssertionError("Conflicting repeats " + file);
                        }
                    }
                    if (Bays.count(grid::get, origin, front, plan) != plan.limit()) throw new AssertionError("Cap " + file);
                    for (var cell : plan.cells()) {
                        var pos = Bays.at(origin, front, cell.offset());
                        var saved = grid.remove(pos);
                        if (Bays.count(grid::get, origin, front, plan) != 0) throw new AssertionError("Unloaded " + file);
                        grid.put(pos, ResourceLocation.parse("minecraft:bedrock"));
                        if (Bays.count(grid::get, origin, front, plan) != 0) throw new AssertionError("Incorrect material " + file);
                        grid.put(pos, saved);
                    }
                    cases++;
                }
            }
        }
        if (cases != 60) throw new AssertionError(cases);
        System.out.println(cases + " rotated bay plans passed growth, gap, wrong material, unload and cap checks");
    }
}
