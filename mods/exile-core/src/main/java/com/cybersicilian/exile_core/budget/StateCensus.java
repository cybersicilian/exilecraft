package com.cybersicilian.exile_core.budget;

import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * The pack's block-state budget (#1047). Every block state is an object that lives for the whole game, with its own
 * shape and cache arrays, so a mod that registers thousands of many-property blocks costs heap whether anyone builds
 * with them or not. At server start this writes {@code logs/exile-blockstates.tsv}: one line per namespace (blocks,
 * block states, items) sorted by states, then the 200 blocks with the most states, and logs the total.
 */
public final class StateCensus {
    private static final int TOP_BLOCKS = 200;

    private StateCensus() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> write());
    }

    /** Blocks, states and items for one namespace. */
    private record Tally(String namespace, int blocks, long states, int items) {}

    private record BlockStates(ResourceLocation id, int states) {}

    static void write() {
        Map<String, long[]> perMod = new HashMap<>(); // namespace -> {blocks, states, items}
        List<BlockStates> blocks = new ArrayList<>();
        long total = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            int states = block.getStateDefinition().getPossibleStates().size();
            long[] t = perMod.computeIfAbsent(id.getNamespace(), k -> new long[3]);
            t[0]++;
            t[1] += states;
            total += states;
            blocks.add(new BlockStates(id, states));
        }
        BuiltInRegistries.ITEM.keySet().forEach(id -> perMod.computeIfAbsent(id.getNamespace(), k -> new long[3])[2]++);

        List<Tally> tallies = new ArrayList<>();
        perMod.forEach((ns, t) -> tallies.add(new Tally(ns, (int) t[0], t[1], (int) t[2])));
        tallies.sort(Comparator.comparingLong(Tally::states).reversed());
        blocks.sort(Comparator.comparingInt(BlockStates::states).reversed());

        List<String> lines = new ArrayList<>();
        lines.add("namespace\tblocks\tstates\titems");
        tallies.forEach(t -> lines.add(t.namespace() + "\t" + t.blocks() + "\t" + t.states() + "\t" + t.items()));
        lines.add("");
        lines.add("block\tstates");
        blocks.stream().limit(TOP_BLOCKS).forEach(b -> lines.add(b.id() + "\t" + b.states()));
        try {
            Path out = Path.of("logs", "exile-blockstates.tsv");
            Files.createDirectories(out.getParent());
            Files.write(out, lines);
            ExileCore.LOGGER.info("Exile state census: {} blocks, {} block states, {} items (logs/exile-blockstates.tsv)",
                    blocks.size(), total, BuiltInRegistries.ITEM.size());
        } catch (IOException ex) {
            ExileCore.LOGGER.warn("Exile state census: could not write logs/exile-blockstates.tsv", ex);
        }
    }
}
