package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockLookup;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile.rules.multiblock.form.FormSearch;
import com.cybersicilian.exile.rules.multiblock.form.FormSpec;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Forming (#2298, docs/multiblocks.md § How forming works): strike any block of a complete frame with a forming tool
 * and it becomes one machine; strike an incomplete one and the cue kit's ghosts show what it lacks, where. Uses on a
 * formed machine go to its behaviour with the part under the crosshair. Unforming is {@link FormUnform}.
 */
public final class FormService {
    private FormService() {}

    /** What a strike did. */
    public enum Outcome { FORMED, SHOWN, NONE }

    /** Block flags while forming: tell clients, but wake no neighbour (nothing pops off, nothing drops). */
    static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int MAX_GHOSTS = 12;
    /**
     * The hint trigger a forming fires for its maker, the machine's definition id as subject: progression nodes and
     * hints that ask for a formed machine (Landfall's windmill, #2700) match it, as a placed block matches {@code place}.
     */
    public static final String FORMED_HINT = "exile_core:formed";

    private record Candidate(ResourceLocation id, MultiblockDefinition def, FormSpec spec, boolean anchored, int size, boolean modular) {
        Optional<FormSearch.Result> search(ServerLevel level, BlockPos at, BlockLookup around) {
            if (!anchored) {
                int r = 2 * def.reach();
                if (!level.hasChunksAt(at.offset(-r, 0, -r), at.offset(r, 0, r))) return Optional.empty();
                return FormSearch.strike(def.pattern(), around);
            }
            // A plant may contain thousands of identical blocks. Match four loaded
            // orientations at its unique desk, never every possible translation.
            FormSearch.Missing best = null;
            var pattern = def.pattern();
            for (int r = 0; r < 4; r++) {
                var b = pattern.bounds(r);
                if (!level.hasChunksAt(at.offset(b.minX(), 0, b.minZ()), at.offset(b.maxX(), 0, b.maxZ()))) continue;
                var placement = new FormSearch.Placement(0, 0, 0, r);
                var missing = FormSearch.missing(pattern, around, r);
                if (missing.isEmpty()) return Optional.of(new FormSearch.Found(placement));
                if (best == null || missing.size() < best.cells().size()) best = new FormSearch.Missing(placement, missing);
            }
            return Optional.ofNullable(best);
        }
    }

    /** Whether the stack forms anything at all. */
    public static boolean isTool(ItemStack stack) {
        if (stack.isEmpty()) return false;
        for (FormSpec s : FormTable.INSTANCE.all().values()) if (toolMatches(s.tool(), stack)) return true;
        return false;
    }

    /** {@code tool} is an item id or {@code #tag}. */
    public static boolean toolMatches(String tool, ItemStack stack) {
        boolean tag = tool.startsWith("#");
        ResourceLocation id = ResourceLocation.tryParse(tag ? tool.substring(1) : tool);
        if (id == null || stack.isEmpty()) return false;
        return tag ? stack.is(TagKey.create(Registries.ITEM, id)) : BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id);
    }

    /**
     * Strikes {@code struck}: forms the first complete frame it belongs to (sized templates of one group largest first),
     * or shows the nearest candidate's missing blocks to the player, or does nothing when the block belongs to no frame.
     */
    public static Outcome strike(ServerLevel level, BlockPos struck, Player player, ItemStack tool) {
        return strike(level, struck, player, spec -> toolMatches(spec.tool(), tool));
    }

    /** The strike with the tool test given: GameTests on a runtime with no hammer item pass {@code spec -> true}. */
    static Outcome strike(ServerLevel level, BlockPos struck, Player player, Predicate<FormSpec> struckWith) {
        BlockLookup around = MultiblockService.lookup(level, struck);
        Candidate bestFor = null;
        FormSearch.Missing best = null;
        for (Candidate c : candidates(struckWith, around)) {
            Optional<FormSearch.Result> result = c.search(level, struck, around);
            if (result.isEmpty()) continue;
            switch (result.get()) {
                case FormSearch.Found f -> {
                    if (c.def().properties().has("deployment")) {
                        if (!(player instanceof ServerPlayer sp)) return Outcome.SHOWN;
                        return Deployment.launch(level, struck, sp, c.def(), f.placement())
                                ? Outcome.FORMED : Outcome.SHOWN;
                    }
                    if (form(level, struck, c, f.placement(), player)) return Outcome.FORMED;
                }
                case FormSearch.Missing m -> {
                    if (best == null || m.cells().size() < best.cells().size()) { best = m; bestFor = c; }
                }
            }
        }
        if (best != null && player instanceof ServerPlayer sp && ghosts(level, sp, struck, bestFor, best)) return Outcome.SHOWN;
        return Outcome.NONE;
    }

    /**
     * Plumb Line ({@code engineering.plumb_line}): the ghosts of what the nearest frame {@code placed} belongs to still
     * lacks, whatever tool forms it, and never forms it. False when the block is in no frame, or the frame is whole.
     */
    public static boolean show(ServerLevel level, BlockPos placed, ServerPlayer player) {
        BlockLookup around = MultiblockService.lookup(level, placed);
        Candidate bestFor = null;
        FormSearch.Missing best = null;
        for (Candidate c : candidates(spec -> true, around)) {
            Optional<FormSearch.Result> result = c.search(level, placed, around);
            if (result.isPresent() && result.get() instanceof FormSearch.Missing m
                    && (best == null || m.cells().size() < best.cells().size())) {
                best = m;
                bestFor = c;
            }
        }
        return best != null && ghosts(level, player, placed, bestFor, best);
    }

    private static List<Candidate> candidates(Predicate<FormSpec> struckWith, BlockLookup around) {
        List<Candidate> out = new ArrayList<>();
        FormTable.INSTANCE.all().forEach((id, spec) -> {
            if (struckWith.test(spec)) MultiblockTable.INSTANCE.get(id).ifPresent(def -> {
                boolean anchored = net.minecraft.util.GsonHelper.getAsBoolean(def.properties(), "strike_controller", false);
                var pattern = def.pattern();
                var key = pattern.keys().get(pattern.controller());
                if (anchored && (key == null || !BlockMatcher.anyMatches(key, around.at(0,0,0)))) return;
                int size = pattern.cells(0).size();
                out.add(new Candidate(id, def, spec, anchored, size, false));
                var modular = FramePlans.alternative(def, spec);
                if (modular != null) out.add(new Candidate(id, modular, spec, anchored, modular.pattern().cells(0).size(), true));
            });
        });
        out.sort(Comparator.comparingInt(Candidate::size).reversed().thenComparing(c -> c.id().toString()).thenComparing(c -> !c.modular()));
        return out;
    }

    private static boolean form(ServerLevel level, BlockPos struck, Candidate c, FormSearch.Placement p, Player player) {
        BlockPos controller = struck.offset(p.cx(), p.cy(), p.cz());
        FormLayout layout;
        try {
            layout = new FormLayout(c.def().pattern(), p.rotation(), c.spec());
        } catch (IllegalArgumentException ex) {
            ExileCore.LOGGER.error("Multiblock {} can't form: {}", c.id(), ex.getMessage());
            return false;
        }
        var plan = c.modular() ? FramePlans.get(c.id(), c.spec()) : null;
        if (c.modular() && plan == null) return false;
        if (!DressingFrames.available(level, c.id(), controller)) return false;
        if (!KeptStores.available(level,controller,layout,plan)) return false;
        // If a modular footing is underway, a failed grade/shape check must
        // never turn the upper machine into its unframed legacy counterpart.
        if (!c.modular()) {
            var alternative=FramePlans.alternative(c.def(),c.spec());
            var profile=FramePlans.get(c.id(),c.spec());
            if (alternative!=null && profile!=null && (!profile.posts().isEmpty()
                    || alternative.pattern().layers().size()>c.def().pattern().layers().size())) {
                char key=profile.frame().charAt(0);
                for (var frame:alternative.pattern().cellsOf(key,p.rotation())) {
                    var at=controller.offset(frame.dx(),frame.dy(),frame.dz());
                    if (!level.isLoaded(at) || level.getBlockState(at).getBlock() instanceof MachineFrame) return false;
                }
            }
        }
        Map<BlockPos, BlockState> originals = new LinkedHashMap<>();
        Map<BlockPos, CompoundTag> saved = new LinkedHashMap<>();
        for (FormLayout.PartCell cell : layout.cells()) {
            BlockPos offset = new BlockPos(cell.dx(), cell.dy(), cell.dz());
            BlockPos at = controller.offset(offset);
            BlockState state = level.getBlockState(at);
            if (FormedParts.isFormed(state)) return false;   // already part of a machine
            if ((state.getBlock() instanceof MachineFrame) != (plan != null && cell.key() == plan.frame().charAt(0))) return false;
            if (state.isAir() && !offset.equals(BlockPos.ZERO)) continue;
            if (state.getBlock() instanceof MachineFrame frame
                    && !plan.grades().contains(MachineFrame.GRADES[frame.grade])) return false;
            if (MachineFrame.staged(state)) {
                if (plan==null || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                        || !FrameAssembly.fits(part,plan,offset,p.rotation())) return false;
                // The same physical part and its rack survive binding. Never nest paid items in originalData.
                originals.put(offset,MachineFrame.loose(state));
                continue;
            }
            originals.put(offset, state);
            BlockEntity be = level.getBlockEntity(at);
            if (be != null) saved.put(offset, be.saveWithId(level.registryAccess()));
        }
        FormedBehaviour behaviour = FormBehaviours.of(c.id()).orElse(null);
        originals.forEach((offset, state) -> {
            if (offset.equals(BlockPos.ZERO)) return;
            BlockPos at = controller.offset(offset);
            if (!MachineFrame.staged(level.getBlockState(at))) level.removeBlockEntity(at); // do not spill a chest
            var bound = state.getBlock() instanceof MachineFrame ? state.setValue(MachineFrame.BOUND,true)
                    .setValue(MachineFrame.CLAD,MachineFrame.integrated(plan,c.spec().model(),offset,p.rotation()))
                    : FormedBlock.formedFrom(FormRegistry.PART.get().defaultBlockState(),state,level,at);
            level.setBlock(at,bound,QUIET);
            if (level.getBlockEntity(at) instanceof FormedPartBlockEntity part) {
                part.set(controller,state,saved.get(offset));
                if (part.fitted()) level.invalidateCapabilities(at);
            }
        });
        BlockState controllerWas = originals.get(BlockPos.ZERO);
        level.removeBlockEntity(controller);
        boolean ticks = behaviour != null && behaviour.ticks();
        level.setBlock(controller, FormedBlock.formedFrom(FormRegistry.MASTER.get().defaultBlockState().setValue(FormedMasterBlock.TICKING, ticks),
                controllerWas, level, controller), QUIET);
        if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) return false;
        master.form(c.id(), p.rotation(), c.spec().model(), originals, saved.get(BlockPos.ZERO));
        if (behaviour != null) behaviour.formed(master);
        master.reconnect(behaviour);
        master.changed();
        if (player instanceof ServerPlayer sp) {
            com.cybersicilian.exile_core.multiblock.works.Works.claim(sp, controller);   // on its maker's Works page (#2553)
            com.cybersicilian.exile_core.hints.ExileHints.fire(sp, FORMED_HINT, c.id().toString(),
                    new com.cybersicilian.exile_core.hints.HintTip.Where(com.cybersicilian.exile_core.multiblock.panel.MachinePanels.name(master),
                            com.cybersicilian.exile_core.hints.HintTip.Anchor.block(controller)));
        }
        Cue.burst(level, Vec3.atCenterOf(controller), SoundEvents.ANVIL_USE, 0.8f, 0.8f, ParticleTypes.CLOUD, 16);
        FormedBody.dust(level, controller, originals);   // the frame's blocks draw in; the client plays the rest (#2547)
        return true;
    }

    /** The cue kit's ghosts at the nearest missing cells; false when the frame is already formed (its cells read as parts). */
    private static boolean ghosts(ServerLevel level, ServerPlayer player, BlockPos struck, Candidate c, FormSearch.Missing m) {
        BlockPos controller = struck.offset(m.placement().cx(), m.placement().cy(), m.placement().cz());
        List<MultiblockPattern.Cell> cells = new ArrayList<>(m.cells());
        for (MultiblockPattern.Cell cell : cells)
            if (FormedParts.isFormed(level.getBlockState(controller.offset(cell.dx(), cell.dy(), cell.dz())))) return false;
        cells.sort(Comparator.comparingDouble(cell -> controller.offset(cell.dx(), cell.dy(), cell.dz()).distSqr(struck)));
        for (MultiblockPattern.Cell cell : cells.subList(0, Math.min(MAX_GHOSTS, cells.size())))
            Cue.want(player, controller.offset(cell.dx(), cell.dy(), cell.dz()), wanted(c.def().pattern().keys().get(cell.key())));
        return true;
    }

    /** Blocks that would fill a cell, as items for the ghost (none for air: a plain knock says "clear this"). */
    private static ItemStack[] wanted(@Nullable List<BlockMatcher> matchers) {
        List<ItemStack> out = new ArrayList<>();
        if (matchers != null) for (BlockMatcher m : matchers) {
            ResourceLocation id = ResourceLocation.tryParse(m.value());
            if (id == null || out.size() >= 8) continue;
            switch (m.kind()) {
                case EXACT -> BuiltInRegistries.BLOCK.getOptional(id).ifPresent(b -> out.add(new ItemStack(b)));
                case TAG -> BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK, id)).ifPresent(set -> {
                    for (var h : set) if (out.size() < 8) out.add(new ItemStack(h.value()));
                });
                default -> {}
            }
        }
        return out.toArray(ItemStack[]::new);
    }

    /** A use on a formed cell: the behaviour gets the part under the crosshair; no behaviour, the use passes. */
    public static ItemInteractionResult use(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (hit != null && FrameSocket.preview(stack)) return FrameSocket.showFit(level,pos,player,hit.getDirection());
        Optional<FormedMasterBlockEntity> found = FormedParts.master(level, pos);
        if (found.isPresent() && com.cybersicilian.exile_core.multiblock.panel.MachinePanels.usePlate(found.get(), pos, player, hand, stack, hit))
            return ItemInteractionResult.SUCCESS;   // the control part's plate opens the machine panel (#2552)
        // Remote clients lack the server's process table. Claim the click before a held block predicts placement.
        if (level.isClientSide() && found.isPresent() && found.get().data().getBoolean(HandProcess.MARKER))
            return ItemInteractionResult.SUCCESS;
        Optional<FormedBehaviour> behaviour = found.flatMap(m -> FormBehaviours.of(m.definition()));
        if (found.isEmpty() || behaviour.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        FormedMasterBlockEntity master = found.get();
        return behaviour.get().use(master, partAt(master, pos), player, hand, stack, hit);
    }

    /** The part of {@code master}'s machine at world {@code pos}; the frame for a cell no part names. */
    static String partAt(FormedMasterBlockEntity master, BlockPos pos) {
        BlockPos o = pos.subtract(master.controllerPos());
        return master.knownLayout().flatMap(l -> l.partAt(o.getX(), o.getY(), o.getZ()))
                .map(FormLayout.PartCell::part).orElse(FormSpec.FRAME);
    }

    /**
     * The tell of the formed cell at {@code pos}: its machine's behaviour reads the part looked at (#2624). Registered
     * with {@code cue/Tells} as a source, so every formed machine's part can tell at rest.
     */
    @Nullable
    public static com.cybersicilian.exile_core.cue.Tell tellAt(ServerLevel level, BlockPos pos) {
        Optional<FormedMasterBlockEntity> found = FormedParts.master(level, pos);
        if (found.isEmpty()) return null;
        FormedMasterBlockEntity master = found.get();
        return FormBehaviours.of(master.definition()).map(b -> {
            com.cybersicilian.exile_core.cue.Tell own = b.tell(master, partAt(master, pos));
            return own != null ? own : FormTells.fromPanel(b, master);   // no tell of its own: its panel's (#2627)
        }).orElse(null);
    }
}
