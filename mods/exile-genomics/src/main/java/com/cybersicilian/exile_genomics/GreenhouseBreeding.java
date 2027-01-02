package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.greenhouse.GreenhouseHub;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.process.hub.Carry;
import com.cybersicilian.exile_core.process.hub.HubStores;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The greenhouse's breeding hub (#2678, docs/process-command-centers.md): the formed greenhouse's plate runs crosses.
 * The Recipe band offers every pair of two lines of one crop in the house's chests (any container within
 * {@link #RADIUS} of the stove), loose or kept in seed packets (#2751); a pick queues a cross. The courier ({@code process/hub/Courier}) carries a seed of each
 * parent to two free beds side by side, with no other crop of the kind beside them, and plants them as a hand does
 * ({@link CropGenetics#planted}). The crops grow on their own clock: random ticks under the house's climate, their
 * growth gene, nothing from the hub. When both are ripe the hub harvests them through the loot tables, so each seed is
 * a child of the two ({@link CropHarvest}); the seed goes to the plate and is read there through a Breeder's Loupe kept
 * in the chests; one seed of the best line is replanted in the first bed and the rest go to a chest. One carry at a
 * time; at most {@link StageBoard#MAX_ROWS} crosses. Board: {@link CrossBoard}. State in the machine's data.
 */
public final class GreenhouseBreeding implements GreenhouseHub {
    /** How far from the stove the house's chests are found, across and down/up. */
    static final int RADIUS = 6, BELOW = 2, ABOVE = 3;
    /** How often an idle courier looks for its next carry and the beds are checked for ripeness. */
    static final int DECIDE_EVERY = 10;
    /** Most cards on the Recipe band. */
    static final int MAX_PICKS = 16;
    /** Why a cross waits (keys under {@code exile_core.hub.why.}). */
    static final String NO_BED = "no_bed", MISSING = "missing", LOUPE = "loupe", LOST = "lost", CHESTS_FULL = "chests_full";
    static final String CARRY = "cross_carry", IDLE = "cross_idle", NEXT = "cross_next";

    /** A line in the chests: one seed of it (genes on it) and its genome. */
    public record Line(ItemStack seed, Genome genome) {}

    /** A card: two lines of one crop. */
    public record Pick(Line a, Line b) {}

    // --- the hub ------------------------------------------------------------------------------------------------

    @Override
    public void tick(FormedMachine house, ServerLevel level) {
        BioticGrowth.tick(house, level);
        CompoundTag data = house.data();
        if (!data.contains(GreenhouseCross.TAG)) return;
        List<GreenhouseCross> crosses = GreenhouseCross.all(data, level.registryAccess());
        boolean changed = false;
        Optional<Carry> carry = Carry.read(data, CARRY, level.registryAccess());
        if (carry.isPresent()) {
            Optional<Carry> on = carry.get().step(level);
            if (on.isPresent()) on.get().write(data, CARRY, level.registryAccess());
            else {
                data.remove(CARRY);
                arrive(level, house, crosses, carry.get());
                data.putInt(IDLE, 0);
                changed = true;
            }
        } else {
            int idle = data.getInt(IDLE);   // counted here, not from the game time, so a GameTest can tick it in a loop
            if (idle > 0) data.putInt(IDLE, idle - 1);
            else {
                changed = plan(level, house, crosses);
                data.putInt(IDLE, DECIDE_EVERY);
            }
        }
        if (changed) {
            GreenhouseCross.saveAll(data, crosses, level.registryAccess());
            house.changed();
        }
    }

    @Override
    public MachinePanel.Recipe recipe(FormedMachine house) {
        if (!(house.level() instanceof ServerLevel level)) return MachinePanel.Recipe.NONE;
        Optional<GeneSet> set = CropGenetics.set(level);
        if (set.isEmpty()) return MachinePanel.Recipe.NONE;
        List<ItemStack> cards = new ArrayList<>();
        for (Pick p : picks(level, house)) cards.add(card(set.get(), p));
        return cards.isEmpty() ? MachinePanel.Recipe.NONE : new MachinePanel.Recipe(cards, false, true);
    }

    @Override
    public List<MachinePanel.Job> jobs(FormedMachine house) {
        List<MachinePanel.Job> jobs = new ArrayList<>(CrossBoard.jobs(house));
        BioticGrowth.job(house).ifPresent(jobs::add);
        return jobs;
    }

    @Override
    public boolean use(FormedMachine house, ServerPlayer player, net.minecraft.world.InteractionHand hand) {
        return BioticGrowth.use(house, player, hand);
    }

    @Override
    public void unforming(FormedMachine house, ServerLevel level) {
        BioticGrowth.unforming(house, level);
    }

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine house) { return CrossBoard.gauges(house); }

    @Override
    public MachinePanel.State stopped(FormedMachine house) { return CrossBoard.stopped(house); }

    /** A click on a card queues that cross; the last crosses' done rows go. */
    @Override
    public boolean act(FormedMachine house, ServerPlayer player, String action, String arg, int value) {
        if (!MachinePanels.PICK.equals(action) || !(house.level() instanceof ServerLevel level)) return false;
        if (!pick(level, house, value, player.getUUID())) {
            Cue.no(player, house.controllerPos(), Why.MISSING);
            return false;
        }
        return true;
    }

    /** Queues the cross on card {@code index}; false when there is no such card or the board is full. */
    public static boolean pick(ServerLevel level, FormedMachine house, int index, UUID picker) {
        List<Pick> picks = picks(level, house);
        if (index < 0 || index >= picks.size()) return false;
        CompoundTag data = house.data();
        List<GreenhouseCross> crosses = GreenhouseCross.all(data, level.registryAccess());
        crosses.removeIf(c -> c.step == GreenhouseCross.Step.DONE);
        if (crosses.size() >= StageBoard.MAX_ROWS) return false;
        int id = data.getInt(NEXT);
        data.putInt(NEXT, id + 1);
        Pick p = picks.get(index);
        crosses.add(new GreenhouseCross(id, picker, p.a().seed(), p.b().seed()));
        GreenhouseCross.saveAll(data, crosses, level.registryAccess());
        house.changed();
        return true;
    }

    // --- picks --------------------------------------------------------------------------------------------------

    /** Every pair of two lines of one crop in the house's chests, loose or in packets, in scan order, at most {@link #MAX_PICKS}. */
    public static List<Pick> picks(ServerLevel level, FormedMachine house) {
        List<Line> lines = new ArrayList<>();
        for (ItemStack s : HubStores.contents(bins(level, house))) {   // seed packets' lines too (#2751)
            Optional<Genome> g = CropGenetics.seedGenome(s);
            if (g.isEmpty() || crop(g.get().species()) == null) continue;
            if (lines.stream().noneMatch(l -> ItemStack.isSameItem(l.seed(), s) && l.genome().equals(g.get())))
                lines.add(new Line(s.copyWithCount(1), g.get()));
        }
        List<Pick> out = new ArrayList<>();
        for (int i = 0; i < lines.size() && out.size() < MAX_PICKS; i++)
            for (int j = i + 1; j < lines.size() && out.size() < MAX_PICKS; j++)
                if (lines.get(i).genome().species().equals(lines.get(j).genome().species())) out.add(new Pick(lines.get(i), lines.get(j)));
        return out;
    }

    /** A card: the first parent's seed, named for both lines ("Bountiful × Brisk"). */
    static ItemStack card(GeneSet set, Pick p) {
        ItemStack card = p.a().seed().copyWithCount(1);
        card.set(DataComponents.CUSTOM_NAME, Component.translatable("exile_genomics.greenhouse.cross",
                lineName(set, p.a().genome()), lineName(set, p.b().genome())));
        return card;
    }

    static Component lineName(GeneSet set, Genome g) {
        return g.line().<Component>map(Component::literal).orElseGet(() -> GenomeText.summary(set, g));
    }

    // --- the courier --------------------------------------------------------------------------------------------

    /** One pass: ripe crosses are harvested, and the first cross that needs a carry gets it. True when anything changed. */
    private static boolean plan(ServerLevel level, FormedMachine house, List<GreenhouseCross> crosses) {
        boolean changed = false;
        List<HubStores.Bin> bins = null;
        BlockPos plate = house.controllerPos();
        for (GreenhouseCross c : crosses) {
            String why = c.why;
            GreenhouseCross.Step step = c.step;
            if (c.step == GreenhouseCross.Step.GROW) {
                changed |= ripen(level, house, c);
            } else if (c.step != GreenhouseCross.Step.DONE) {
                if (bins == null) bins = bins(level, house);
                Carry go = next(level, house, crosses, c, bins, plate);
                if (go != null) {
                    go.write(house.data(), CARRY, level.registryAccess());
                    c.why = "";
                    return true;
                }
            }
            changed |= !why.equals(c.why) || step != c.step;
        }
        return changed;
    }

    /** The carry {@code c} wants now, or null (with its why set when it is stuck). */
    private static Carry next(ServerLevel level, FormedMachine house, List<GreenhouseCross> crosses, GreenhouseCross c,
                              List<HubStores.Bin> bins, BlockPos plate) {
        String kind = c.step.name() + ":" + c.id;
        switch (c.step) {
            case PLANT_A, PLANT_B -> {
                boolean first = c.step == GreenhouseCross.Step.PLANT_A;
                if (first && (c.bedA == null || c.bedB == null || !free(level, c.bedA) || !free(level, c.bedB))) {
                    c.bedA = c.bedB = null;
                    if (!chooseBeds(level, house, crosses, c)) { c.why = NO_BED; return null; }
                }
                if (!first && (c.bedB == null || !free(level, c.bedB)) && !rebed(level, house, crosses, c)) { c.why = NO_BED; return null; }
                ItemStack parent = first ? c.a : c.b;
                Optional<HubStores.Taken> got = HubStores.takeOrUnpack(level, bins, sameLine(parent), 1);   // loose first, else out of a packet
                if (got.isEmpty()) { c.why = MISSING; return null; }
                BlockPos bed = c.step == GreenhouseCross.Step.PLANT_A ? c.bedA : c.bedB;
                return Carry.start(kind, got.get().stack(), got.get().from().at(), Objects.requireNonNull(bed));
            }
            case SEED -> {
                ItemStack shown = c.harvest.isEmpty() ? c.a : c.harvest.get(0);
                return Carry.start(kind, shown.copy(), c.bedA == null ? plate : c.bedA, plate);
            }
            case READ -> {
                if (HubStores.count(bins, s -> s.is(ExileGenomics.BREEDERS_LOUPE.get())) == 0) { c.why = LOUPE; return null; }
                read(level, c);
                return next(level, house, crosses, c, bins, plate);
            }
            case REPLANT -> {
                BlockPos bed = c.bedA != null && free(level, c.bedA) ? c.bedA : freeBeds(level, house, crosses, c).stream().findFirst().orElse(null);
                if (bed == null) { c.why = NO_BED; return null; }
                c.bedA = bed;
                return Carry.start(kind, c.best.copy(), plate, bed);
            }
            case STORE -> {
                c.harvest.removeIf(ItemStack::isEmpty);
                if (c.harvest.isEmpty()) { c.step = GreenhouseCross.Step.DONE; return null; }
                Optional<HubStores.Bin> to = HubStores.roomForFolding(level, bins, c.harvest.get(0));   // packet room counts (#2799)
                if (to.isEmpty()) { c.why = CHESTS_FULL; return null; }
                return Carry.start(kind, c.harvest.get(0).copy(), plate, to.get().at());
            }
            default -> { return null; }
        }
    }

    /**
     * The carry is set down: a parent planted, the seed at the plate, the best replanted, the rest in a chest. What goes
     * back to the chests folds into a seed packet holding its line, else lies loose (#2795); STORE counts that packet
     * room as well as loose room before it carries (#2799).
     */
    private static void arrive(ServerLevel level, FormedMachine house, List<GreenhouseCross> crosses, Carry carry) {
        int colon = carry.kind().indexOf(':');
        int id = colon < 0 ? -1 : Integer.parseInt(carry.kind().substring(colon + 1));
        GreenhouseCross c = crosses.stream().filter(x -> x.id == id).findFirst().orElse(null);
        List<HubStores.Bin> bins = bins(level, house);
        if (c == null) {   // its cross is gone: the item goes back to a chest
            HubStores.storeFolding(level, bins, carry.from(), carry.item().copy());
            return;
        }
        switch (c.step) {
            case PLANT_A, PLANT_B -> {
                if (!plant(level, carry.to(), carry.item(), c.species())) {   // the bed was taken meanwhile: the next pass chooses again
                    HubStores.storeFolding(level, bins, carry.from(), carry.item().copy());
                    return;
                }
                if (c.step == GreenhouseCross.Step.PLANT_A) c.step = GreenhouseCross.Step.PLANT_B;
                else {
                    c.step = GreenhouseCross.Step.GROW;
                    c.plantedAt = level.getGameTime();
                }
            }
            case SEED -> c.step = GreenhouseCross.Step.READ;
            case REPLANT -> {
                if (plant(level, carry.to(), carry.item(), c.species())) c.step = GreenhouseCross.Step.STORE;
            }
            case STORE -> {
                ItemStack first = c.harvest.remove(0);
                HubStores.storeFolding(level, bins, carry.to(), first);
                if (c.harvest.isEmpty()) c.step = GreenhouseCross.Step.DONE;
            }
            default -> HubStores.storeFolding(level, bins, carry.from(), carry.item().copy());
        }
    }

    // --- the beds -----------------------------------------------------------------------------------------------

    /** Both parents ripe: each is harvested through its loot (each seed a child of the two), the beds cleared. */
    static boolean ripen(ServerLevel level, FormedMachine house, GreenhouseCross c) {
        CropBlock crop = crop(c.species());
        if (crop == null || c.bedA == null || c.bedB == null) return false;
        BlockState sa = level.getBlockState(c.bedA), sb = level.getBlockState(c.bedB);
        if (!sa.is(crop) || !sb.is(crop)) {   // a parent was taken by hand: start again from the chests
            c.step = GreenhouseCross.Step.PLANT_A;
            c.bedA = c.bedB = null;
            c.why = LOST;
            return true;
        }
        if (!crop.isMaxAge(sa) || !crop.isMaxAge(sb)) return false;
        List<ItemStack> drops = new ArrayList<>(Block.getDrops(sa, level, c.bedA, null));   // both while both stand: each is the other's donor
        drops.addAll(Block.getDrops(sb, level, c.bedB, null));
        for (BlockPos p : List.of(c.bedA, c.bedB)) {
            level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
            PlantedGenes.remove(level, p);
        }
        level.playSound(null, c.bedA, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 1f, 1f);
        drops.sort((x, y) -> Boolean.compare(CropGenetics.seedGenome(y).isPresent(), CropGenetics.seedGenome(x).isPresent()));
        c.harvest.addAll(drops);
        c.step = GreenhouseCross.Step.SEED;
        CropGenetics.set(level).ifPresent(set -> {   // the picker's first harvest of a true line pays, as by hand
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(c.picker);
            if (p != null) {
                CropGenetics.seedGenome(c.a).ifPresent(g -> CropHarvest.payTrueLine(p, set, g));
                CropGenetics.seedGenome(c.b).ifPresent(g -> CropHarvest.payTrueLine(p, set, g));
            }
        });
        return true;
    }

    /** Reads the harvest: one seed of the best line comes out of it. */
    static void read(ServerLevel level, GreenhouseCross c) {
        Optional<GeneSet> set = CropGenetics.set(level);
        int best = -1;
        double top = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < c.harvest.size(); i++) {
            Optional<Genome> g = CropGenetics.seedGenome(c.harvest.get(i));
            if (g.isEmpty() || set.isEmpty()) continue;
            double s = score(set.get(), g.get());
            if (s > top) { top = s; best = i; }
        }
        c.best = best < 0 ? c.a.copy() : c.harvest.get(best).split(1);
        c.step = GreenhouseCross.Step.REPLANT;
        if (c.bedA != null) level.playSound(null, c.bedA, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.6f, 1.2f);
    }

    /** The best line: most yield times growth, a hardiness a tenth more each, a true-bred line first on a tie. */
    public static double score(GeneSet set, Genome g) {
        double s = set.stat(g, CropGenetics.YIELD) * set.stat(g, CropGenetics.GROWTH);
        if (set.has(g, CropGenetics.FROST_HARDY)) s *= 1.1;
        if (set.has(g, CropGenetics.DROUGHT_HARDY)) s *= 1.1;
        return s + (set.trueBred(g) ? 1e-9 : 0);
    }

    /** Two free beds side by side with no other crop of the kind beside either, so they only cross with each other. */
    private static boolean chooseBeds(ServerLevel level, FormedMachine house, List<GreenhouseCross> crosses, GreenhouseCross c) {
        CropBlock crop = crop(c.species());
        if (crop == null) return false;
        List<BlockPos> free = freeBeds(level, house, crosses, c);
        Set<BlockPos> open = new HashSet<>(free);
        for (BlockPos p : free) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos q = p.relative(d);
                if (!open.contains(q) || pollinated(level, p, q, crop) || pollinated(level, q, p, crop)) continue;
                c.bedA = p;
                c.bedB = q;
                return true;
            }
        }
        return false;
    }

    /** A new free bed for the second parent beside the first, when its own was taken by hand. */
    private static boolean rebed(ServerLevel level, FormedMachine house, List<GreenhouseCross> crosses, GreenhouseCross c) {
        CropBlock crop = crop(c.species());
        if (crop == null || c.bedA == null) return false;
        c.bedB = null;
        Set<BlockPos> open = new HashSet<>(freeBeds(level, house, crosses, c));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos q = c.bedA.relative(d);
            if (open.contains(q) && !pollinated(level, q, c.bedA, crop) && !pollinated(level, c.bedA, q, crop)) {
                c.bedB = q;
                return true;
            }
        }
        return false;
    }

    /** Whether a crop of the kind other than {@code partner} stands beside {@code p}. */
    private static boolean pollinated(ServerLevel level, BlockPos p, BlockPos partner, CropBlock crop) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = p.relative(d);
            if (!n.equals(partner) && level.getBlockState(n).is(crop)) return true;
        }
        return false;
    }

    /** The house's free beds (air over farmland inside it), less those another cross has chosen. */
    static List<BlockPos> freeBeds(ServerLevel level, FormedMachine house, List<GreenhouseCross> crosses, GreenhouseCross self) {
        Set<BlockPos> taken = new HashSet<>();
        BioticGrowth.bed(house).ifPresent(taken::add);
        for (GreenhouseCross o : crosses) {
            if (o == self || o.step == GreenhouseCross.Step.DONE) continue;
            if (o.bedA != null) taken.add(o.bedA);
            if (o.bedB != null && o.step.ordinal() <= GreenhouseCross.Step.GROW.ordinal()) taken.add(o.bedB);
        }
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : GreenhouseHub.interior(house)) {
            BlockPos crop = p.above();
            if (level.getBlockState(p).is(Blocks.FARMLAND) && !taken.contains(crop) && free(level, crop)) out.add(crop);
        }
        return out;
    }

    static boolean free(ServerLevel level, BlockPos crop) {
        return level.getBlockState(crop).isAir() && level.getBlockState(crop.below()).is(Blocks.FARMLAND);
    }

    /** Plants {@code seed} at {@code at} as a hand would: the crop at its first age, the seed's genes recorded. */
    static boolean plant(ServerLevel level, BlockPos at, ItemStack seed, String species) {
        CropBlock crop = crop(species);
        if (crop == null || !free(level, at)) return false;
        BlockState state = crop.getStateForAge(0);
        if (!state.canSurvive(level, at)) return false;
        if (!level.setBlockAndUpdate(at, state)) return false;
        PinnedPackets.placed(level, at);
        CropGenetics.planted(level, at, state, seed);
        level.playSound(null, at, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1f, 1f);
        return true;
    }

    /** The crop block a species names, or null when it is no bred crop. */
    static CropBlock crop(String species) {
        if (species.isEmpty()) return null;
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(species));
        return block instanceof CropBlock crop && block.defaultBlockState().is(net.minecraft.tags.BlockTags.CROPS)
                && !block.defaultBlockState().is(CropGenetics.NO_GENES) ? crop : null;
    }

    static Predicate<ItemStack> sameLine(ItemStack line) {
        Optional<Genome> g = CropGenetics.seedGenome(line);
        return s -> ItemStack.isSameItem(s, line) && g.isPresent() && CropGenetics.seedGenome(s).equals(g);
    }

    /** The house's chests: every container in reach of the stove, never a formed machine's cell. */
    static List<HubStores.Bin> bins(ServerLevel level, FormedMachine house) {
        return HubStores.around(level, house.controllerPos(), RADIUS, BELOW, ABOVE, be -> false);
    }
}
