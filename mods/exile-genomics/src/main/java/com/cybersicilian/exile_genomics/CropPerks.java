package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.FarmPerks;
import com.cybersicilian.exile_core.skills.ForagePerks;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.bus.api.EventPriority;
import net.minecraft.core.Direction;

/**
 * The breeder's perks, where crops carry genes (#2421; ids in Core's {@code FarmPerks} and {@code ForagePerks}):
 * <ul>
 *   <li><b>Hand Pollination</b>: crouch and touch, bare-handed, a crop still in flower (bred, not yet ripe) to take its
 *       pollen, then another of the same species to brush it on. That crop's seed then has the first as its only father,
 *       whatever stands beside it ({@link #fathers}). Pollen held goes stale after {@value #POLLEN_TICKS} ticks; the
 *       brushed pollen serves the crop's next harvest.</li>
 *   <li><b>Backcross</b>: a hybrid you harvest whose father is a true-bred line gives seed of that line, so a cross
 *       returns to its parent in one generation instead of segregating ({@link #backcross}).</li>
 *   <li><b>Wild Seed</b>: planting stock a forager takes from a wild patch ({@code wild_*}, Farmer's Delight's and the
 *       like) carries a fresh landrace genome rolled from the patch's own climate, a line for the breeder to start from.</li>
 *   <li><b>Seed Saving</b> (Ian's card 2026-12-06, in Cold Frames' place): a ripe crop harvested by hand gives one of its
 *       seeds as an exact copy of the best plant in its row (the most yield, within {@value #ROW} blocks along the row's
 *       line), so a good line is kept in the field without the gene lab. It takes the place of a seed, never adds one.</li>
 *   <li><b>Farming {@value #KEEPER_LEVEL}</b> (the skill's last unlock): a crop pollinated by its own genome gives seed
 *       that copies it, so a hybrid field's seed stays that hybrid ({@link #keepsLines}).</li>
 * </ul>
 */
final class CropPerks {
    /** How long pollen taken on a hand stays good. */
    static final long POLLEN_TICKS = 1200;

    /** Pollen on a farmer's hand: its genome, where it was taken, and until when it is good. */
    record Held(Genome genome, BlockPos from, long until) {}

    private static final Map<UUID, Held> HANDS = new ConcurrentHashMap<>();

    /** Seed Saving: how far along its row a crop looks for the best plant. */
    static final int ROW = 8;

    /** Seed Saving: the best genome of the row, read as the crop is broken (it is gone by the time it drops). */
    record Saved(BlockPos pos, Genome best, long at) {}

    private static final Map<UUID, Saved> SAVING = new ConcurrentHashMap<>();

    private CropPerks() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(CropPerks::onTouch);
        NeoForge.EVENT_BUS.addListener(CropPerks::onWildDrops);
        NeoForge.EVENT_BUS.addListener(CropPerks::onHarvest);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, CropPerks::onSavedDrops);
    }

    /** Seed Saving: the best plant of the row, read while the harvested crop still stands. */
    private static void onHarvest(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p) || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockState state = e.getState();
        if (!(state.getBlock() instanceof CropBlock) || !CropGenetics.mature(state) || !CropGenetics.bred(level, state)
                || !p.getMainHandItem().isEmpty() || p.isShiftKeyDown() || !ExileSkills.has(p, FarmPerks.SEED_SAVING)) return;
        Optional<GeneSet> set = CropGenetics.set(level);
        if (set.isEmpty()) return;
        bestOfRow(level, e.getPos(), state, set.get())
                .ifPresent(best -> SAVING.put(p.getUUID(), new Saved(e.getPos().immutable(), best, level.getGameTime())));
    }

    /** Seed Saving: one dropped seed of the harvested crop becomes the row's best plant. */
    private static void onSavedDrops(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p)) return;
        Saved saved = SAVING.remove(p.getUUID());
        if (saved == null || !saved.pos().equals(e.getPos()) || e.getLevel().getGameTime() - saved.at() > 1) return;
        for (ItemEntity drop : e.getDrops()) {
            ItemStack stack = drop.getItem();
            Optional<Genome> g = CropGenetics.seedGenome(stack);
            if (g.isEmpty() || !g.get().species().equals(saved.best().species())) continue;
            ItemStack kept = CropGenetics.withGenome(stack.copyWithCount(1), saved.best());
            if (stack.getCount() == 1) drop.setItem(kept);
            else {
                drop.setItem(stack.copyWithCount(stack.getCount() - 1));
                e.getDrops().add(new ItemEntity(e.getLevel(), drop.getX(), drop.getY(), drop.getZ(), kept));
            }
            return;
        }
    }

    /** The highest-yield ripe genome along the longer row through {@code pos} (east-west or north-south). */
    static Optional<Genome> bestOfRow(ServerLevel level, BlockPos pos, BlockState state, GeneSet set) {
        String species = CropGenetics.species(state);
        List<BlockPos> best = List.of();
        for (Direction axis : new Direction[] {Direction.EAST, Direction.SOUTH}) {
            List<BlockPos> row = new java.util.ArrayList<>(List.of(pos));
            for (Direction d : new Direction[] {axis, axis.getOpposite()}) {
                for (int i = 1; i <= ROW; i++) {
                    BlockPos at = pos.relative(d, i);
                    if (!level.hasChunkAt(at)) break;
                    BlockState s = level.getBlockState(at);
                    if (!(s.getBlock() instanceof CropBlock) || !CropGenetics.species(s).equals(species)) break;
                    row.add(at);
                }
            }
            if (row.size() > best.size()) best = row;
        }
        Genome top = null;
        double topYield = -1;
        for (BlockPos at : best) {
            BlockState s = level.getBlockState(at);
            if (!CropGenetics.mature(s)) continue;
            Optional<Genome> g = CropGenetics.genomeAt(level, at, s);
            if (g.isEmpty()) continue;
            double y = set.stat(g.get(), CropGenetics.YIELD);
            if (y > topYield) { top = g.get(); topYield = y; }
        }
        return Optional.ofNullable(top);
    }

    /** The Farming level whose unlock keeps a line's genes exactly (farming.json's level-99 unlock, #1015). */
    static final int KEEPER_LEVEL = 99;

    /** Whether {@code p}'s hand harvests keep a self-pollinated line exactly ({@link CropHarvest.Hands#keepsLine}). */
    static boolean keepsLines(ServerPlayer p) {
        return NicheActs.real(p) && ExileXp.of(p).level(Skill.FARMING) >= KEEPER_LEVEL;
    }

    /** Whether {@code p}'s harvests backcross. */
    static boolean backcrosses(ServerPlayer p) {
        return NicheActs.real(p) && p.isShiftKeyDown() && ExileSkills.has(p, FarmPerks.BACKCROSS);
    }

    /** A backcross: a hybrid crop with a true-bred father of the same species. */
    static boolean backcross(GeneSet set, Genome crop, Genome father) {
        return crop.species().equals(father.species()) && !set.trueBred(crop) && set.trueBred(father);
    }

    /** The pollen donors of the crop at {@code pos}: the hand-brushed father alone, else its neighbours. */
    static List<Genome> fathers(ServerLevel level, BlockPos pos, BlockState state) {
        String species = CropGenetics.species(state);
        Optional<Genome> brushed = PlantedGenes.pollenAt(level, pos).filter(g -> g.species().equals(species));
        return brushed.isPresent() ? List.of(brushed.get()) : CropHarvest.donors(level, pos, state);
    }

    /** Hand Pollination: the crouched, bare-handed touch on a flowering crop. */
    private static void onTouch(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown()
                || !p.getMainHandItem().isEmpty() || !NicheActs.real(p) || !(p.level() instanceof ServerLevel level)) return;
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CropBlock) || CropGenetics.mature(state) || !ExileSkills.has(p, FarmPerks.HAND_POLLINATION)) return;
        Optional<Genome> genome = CropGenetics.genomeAt(level, pos, state);
        if (genome.isEmpty()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        long now = level.getGameTime();
        Held held = HANDS.get(p.getUUID());
        boolean brush = held != null && now < held.until() && !held.from().equals(pos)
                && held.genome().species().equals(genome.get().species());
        Vec3 at = Vec3.atCenterOf(pos).add(0, 0.2, 0);
        if (brush) {
            HANDS.remove(p.getUUID());
            PlantedGenes.pollinate(level, pos, held.genome());
            Cue.burst(level, at, SoundEvents.AZALEA_LEAVES_PLACE, 0.6F, 1.4F, ParticleTypes.WAX_ON, 6);
        } else {
            HANDS.put(p.getUUID(), new Held(genome.get(), pos.immutable(), now + POLLEN_TICKS));
            Cue.burst(level, at, SoundEvents.AZALEA_LEAVES_HIT, 0.5F, 1.6F, ParticleTypes.FALLING_NECTAR, 4);
        }
    }

    /** Wild Seed: planting stock from a wild patch broken by a forager takes a landrace of the patch's climate. */
    private static void onWildDrops(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || !NicheActs.real(p) || !wildPatch(e.getState())
                || !ExileSkills.has(p, ForagePerks.WILD_SEED)) return;
        ServerLevel level = e.getLevel();
        Optional<GeneSet> set = CropGenetics.set(level);
        if (set.isEmpty()) return;
        for (ItemEntity drop : e.getDrops()) {
            ItemStack stack = drop.getItem();
            if (!(stack.getItem() instanceof BlockItem item) || stack.has(ExileGenomics.GENOME.get())) continue;
            BlockState crop = item.getBlock().defaultBlockState();
            if (!CropGenetics.bred(level, crop)) continue;
            Genome fresh = CropGenetics.landrace(level, e.getPos(), CropGenetics.species(crop), set.get(), CropGenetics.random(level.random));
            drop.setItem(CropGenetics.withGenome(stack.copy(), fresh));
        }
    }

    /** A wild patch: a block named {@code wild_*} that is not itself a crop (it never grows). */
    static boolean wildPatch(BlockState state) {
        return !(state.getBlock() instanceof CropBlock)
                && BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().startsWith("wild_");
    }
}
