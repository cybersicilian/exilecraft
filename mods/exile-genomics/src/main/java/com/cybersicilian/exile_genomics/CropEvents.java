package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile_core.api.CropTraits;
import com.cybersicilian.exile_core.api.ExileServices;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;

/**
 * Where crops meet their genes in the world (#54): planting records a seed's genome, growth follows the growth stat,
 * and Exile Core's frost and dry-field rules ask the hardiness traits ({@link CropTraits}). Drops are
 * {@link CropHarvest}'s.
 */
final class CropEvents {
    private CropEvents() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CropEvents::onPlace);
        NeoForge.EVENT_BUS.addListener(CropEvents::onBreak);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, CropEvents::onGrowPre);
        NeoForge.EVENT_BUS.addListener(CropEvents::onGrowPost);
        ExileServices.installCropTraits(new CropTraits() {
            @Override public boolean frostHardy(ServerLevel level, BlockPos pos, BlockState state) {
                return has(level, pos, state, CropGenetics.FROST_HARDY);
            }

            @Override public boolean droughtHardy(ServerLevel level, BlockPos pos, BlockState state) {
                return has(level, pos, state, CropGenetics.DROUGHT_HARDY);
            }

            @Override public ItemStack pinnedSeed(ServerLevel level, BlockPos pos, Item seed) {
                return PinnedPackets.draw(level, pos, seed);   // a hired farmhand replants from a pin (#2713)
            }

            @Override public boolean plantPinned(ServerLevel level, BlockPos pos, BlockState young, Item seed) {
                return PinnedPackets.plantPinned(level, pos, young, seed);
            }

            @Override public boolean identifySeed(net.minecraft.server.level.ServerPlayer p, ItemStack seed) {
                ServerLevel level = p.serverLevel();
                if (!(seed.getItem() instanceof net.minecraft.world.item.BlockItem item)) return false;
                BlockState plant = item.getBlock().defaultBlockState();
                var set = CropGenetics.set(level);
                if (!CropGenetics.bred(level, plant) || set.isEmpty()) return false;
                String species = CropGenetics.species(plant);
                var known = CropGenetics.seedGenome(seed).filter(g -> g.species().equals(species));
                Genome line = known.orElseGet(() -> CropGenetics.landrace(level, p.blockPosition(), species,
                        set.get(), CropGenetics.random(level.random)));
                var name = seed.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
                if (name != null) line = line.named(name.getString());
                if (known.isEmpty()) {
                    ItemStack tested = CropGenetics.withGenome(seed.split(1), line);
                    p.getInventory().placeItemBackInInventory(tested);
                }
                BreedersLoupe.tell(p, set.get(), line, plant.getBlock().getName());
                return true;
            }

            @Override public void planted(ServerLevel level, BlockPos pos, BlockState state, ItemStack seed) {
                PinnedPackets.placed(level, pos);
                CropGenetics.planted(level, pos, state, seed);
            }
        });
    }

    static boolean has(ServerLevel level, BlockPos pos, BlockState state, String trait) {
        Optional<GeneSet> set = CropGenetics.set(level);
        return set.isPresent() && CropGenetics.genomeAt(level, pos, state).map(g -> set.get().has(g, trait)).orElse(false);
    }

    /**
     * A seed planted by a player (or a deployer's fake player): its genome goes on the chunk. While the place event
     * runs, NeoForge has put the hand's stack back as it was before use, so the seed's components are still there.
     */
    static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        BlockState state = e.getPlacedBlock();
        // RightClickHarvest checks permission on the standing crop. The held seed did not plant it.
        if (e.isCanceled() || e.getBlockSnapshot().getState() == state) return;
        PinnedPackets.placed(level, e.getPos());
        if (!CropGenetics.bred(level, state)) {
            PlantedGenes.remove(level, e.getPos());
            return;
        }
        if (!(e.getEntity() instanceof Player player)) return;
        ItemStack seed = seedInHand(player, CropGenetics.seedItem(level, e.getPos(), state).getDefaultInstance());
        if (!seed.isEmpty()) CropGenetics.planted(level, e.getPos(), state, seed);
    }

    static ItemStack seedInHand(Player player, ItemStack kind) {
        if (ItemStack.isSameItem(player.getMainHandItem(), kind)) return player.getMainHandItem();
        if (ItemStack.isSameItem(player.getOffhandItem(), kind)) return player.getOffhandItem();
        return ItemStack.EMPTY;
    }

    /** The drops are worked out after the break event; forget the crop a tick later if nothing grows there now. */
    static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !CropGenetics.bred(level, e.getState())) return;
        BlockPos pos = e.getPos().immutable();
        // execute() runs inline on the server thread, before either the drops or the replant.
        var server = level.getServer();
        server.tell(new net.minecraft.server.TickTask(server.getTickCount(), () -> {
            if (!CropGenetics.bred(level, level.getBlockState(pos))) PlantedGenes.remove(level, pos);
        }));
    }

    /** A slow crop (growth below 1) skips that share of its growth chances. Core's own refusals come first. */
    static void onGrowPre(CropGrowEvent.Pre e) {
        if (!(e.getLevel() instanceof ServerLevel level) || e.getResult() == CropGrowEvent.Pre.Result.DO_NOT_GROW) return;
        double g = growth(level, e.getPos(), e.getState());
        if (g < 1 && level.random.nextDouble() >= g) e.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
    }

    /** A fast crop (growth above 1) may grow a second stage: growth 1.5 grows half again as fast. */
    static void onGrowPost(CropGrowEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        BlockState now = e.getState();
        if (!(now.getBlock() instanceof CropBlock crop) || crop.isMaxAge(now)) return;
        double g = growth(level, e.getPos(), now);
        if (g > 1 && level.random.nextDouble() < g - 1 && level.getBlockState(e.getPos()) == now
                && level.setBlock(e.getPos(), crop.getStateForAge(crop.getAge(now) + 1), Block.UPDATE_CLIENTS)) {
            com.cybersicilian.exile_core.world.FieldWater.grew(level, e.getPos(), now);
        }
    }

    static double growth(ServerLevel level, BlockPos pos, BlockState state) {
        Optional<GeneSet> set = CropGenetics.set(level);
        if (set.isEmpty()) return 1;
        Optional<Genome> g = CropGenetics.genomeAt(level, pos, state);
        return g.map(x -> set.get().stat(x, CropGenetics.GROWTH)).orElse(1.0);
    }
}
