package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile_tinkers.forge.trip.HammerMotion;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.api.WorkPreview;
import com.cybersicilian.exile_core.hints.ScenePose;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile.rules.forging.DrawGrid;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.forging.MeltFlaws;
import com.cybersicilian.exile.rules.forging.Temper;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.cybersicilian.exile_tinkers.gunsmith.GunForms;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The piece on the anvil: one stack of ingots of one metal, carrying its own {@link Heat} and, once a part is chosen,
 * its {@link Work}: the metal drawn out over the part's sprite, pixel by pixel ({@link DrawGrid}). All forging state
 * lives on that stack, so lifting the piece keeps it. Blows are server side; the stack goes to the client for the
 * renderer.
 */
@KeepsState.Exempt("A worksite: metal laid on an anvil; breaking it drops the metal with its work.")
public class WorkpieceBlockEntity extends BlockEntity implements Tell, ScenePose, WorkPreview {
    /** Ticks between blows: holding use repeats every 4, so a held hammer rings every other repeat. */
    public static final int STRIKE_TICKS = 8;

    public enum Strike { NONE, STRUCK, DONE }

    private ItemStack piece = ItemStack.EMPTY;
    // Remote clients do not load the server's forging tables.
    private double workingHeat;
    private boolean coldWork;
    private long lastStrike = Long.MIN_VALUE / 2;
    private ItemStack shown = ItemStack.EMPTY;
    private @Nullable Work shownFor;
    private ItemStack target = ItemStack.EMPTY;
    private @Nullable Work targetFor;
    /** The smithy hub that laid this piece (#2674): the finished part goes back to it, not to the smith's pack. */
    private @Nullable BlockPos hub;

    public WorkpieceBlockEntity(BlockPos pos, BlockState state) {
        super(Forge.WORKPIECE_ENTITY.get(), pos, state);
    }

    public ItemStack piece() {
        return piece;
    }

    /** Sets a freshly laid piece. */
    void lay(ItemStack metal, long now) {
        piece = metal.copy();
        sync(now);
    }

    /** Ponder (#2544): a forgeable metal laid on the empty anvil, as the smith lays it. */
    @Override
    public boolean pose(ItemStack used) {
        if (!piece.isEmpty() || ForgeTable.metalFor(used).isEmpty()) {
            return false;
        }
        lay(used.copyWithCount(1), level == null ? 0 : level.getGameTime());
        return true;
    }

    /** Lifts the piece off (work and heat kept) and leaves the block empty. */
    public ItemStack takePiece() {
        ItemStack out = piece;
        piece = ItemStack.EMPTY;
        setChanged();
        return out;
    }

    // Both a cast blank and a lifted piece are ingot stacks. Neither is loose stock.
    private static boolean stock(ItemStack held) {
        return !held.isEmpty() && !held.has(Forge.WORK.get()) && !held.has(Forge.FORGED.get());
    }

    /** Adds one more ingot of the same metal before the first strike; true when it went on. */
    boolean add(ServerPlayer player, ItemStack held, long now) {
        Optional<ForgeTable.Metal> metal = ForgeTable.metalFor(piece);
        if (metal.isEmpty() || !stock(held) || ForgeTable.metalFor(held).filter(metal.get()::equals).isEmpty()) {
            return false;
        }
        Work selected = piece.get(Forge.WORK.get());
        if (piece.getCount() >= piece.getMaxStackSize() || selected != null && (selected.cast() || selected.started()
                || ForgeTable.part(selected.part()).map(p -> Smith.ingots(player, p) <= piece.getCount()).orElse(true))) {
            Cue.no(player, worldPosition, Why.BUSY);
            return true;
        }
        double here = Heat.of(piece, now) * piece.getCount();
        double added = Heat.of(held, now);
        ItemStack one = held.split(1);
        piece.grow(one.getCount());
        Heat.set(piece, (here + added) / piece.getCount(), now, Smith.heatRetention(player));
        level.playSound(null, worldPosition, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
        sync(now);
        glance(player, now);
        return true;
    }

    /**
     * Folds one ingot of a second metal into the piece before the first blow (#302, Smithing 30): the part comes off
     * patterned with its layers ({@link Folds}). With no part chosen yet, the wheel's first is chalked; the fold stays
     * through the wheel. True when {@code held} is a fold partner of this metal (refused or not).
     */
    boolean fold(ServerPlayer player, ItemStack held, long now) {
        Optional<ForgeTable.Metal> metal = ForgeTable.metalFor(piece);
        if (!stock(held)) return false;
        Optional<Folds.Fold> fold = metal.flatMap(m -> Folds.with(m, held));
        if (fold.isEmpty()) {
            return false;
        }
        Work work = piece.get(Forge.WORK.get());
        if (work != null && (work.started() || work.fold().isPresent())) {
            Cue.no(player, worldPosition, Why.BUSY);
            return true;
        }
        if (!Smith.canFold(player)) {
            Cue.no(player, worldPosition, Why.UNSKILLED);
            return true;
        }
        if (work == null) {
            Optional<ForgeTable.Part> first = ForgeTable.partsFor(metal.get()).stream().findFirst();
            if (first.isEmpty()) {
                Cue.no(player, worldPosition, Why.WRONG_TOOL);
                return true;
            }
            work = begin(first.get(), metal.get(), now);
        }
        held.shrink(1);
        piece.set(Forge.WORK.get(), work.folded(fold.get().id()));
        level.playSound(null, worldPosition, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 0.7F);
        sync(now);
        glance(player, now);
        return true;
    }

    /** First tap chalks the shape without charging wear or scoring an invisible target as a miss. */
    boolean chalk(ServerPlayer player, long now) {
        if (piece.has(Forge.WORK.get())) return false;
        Optional<ForgeTable.Metal> metal = ForgeTable.metalFor(piece);
        if (metal.isEmpty()) return false;
        Optional<ForgeTable.Part> first = firstFitting(player, metal.get());
        if (first.isEmpty()) cycle(player, now);
        else {
            begin(first.get(), metal.get(), now);
            chalkSound(player, now);
        }
        lastStrike = now;
        return true;
    }

    /** Sneak-use: turn the wheel before the first blow. Larger outlines can be topped up. */
    void cycle(ServerPlayer player, long now) {
        Optional<ForgeTable.Metal> metal = ForgeTable.metalFor(piece);
        if (metal.isEmpty()) {
            return;
        }
        Work work = piece.get(Forge.WORK.get());
        if (work != null && (work.started() || work.cast())) {
            Cue.no(player, worldPosition, Why.BUSY);   // under way, or a blank whose part the cast set (#301)
            return;
        }
        // the wheel shows the profiles this smith can draw (#2912); the straight part is always on it
        List<ForgeTable.Part> parts = ForgeTable.partsFor(metal.get()).stream()
                .filter(p -> Smith.canProfile(player, p.profile())).toList();
        if (parts.isEmpty()) {
            Cue.no(player, worldPosition, Why.WRONG_TOOL);
            return;
        }
        int at = -1;
        for (int i = 0; work != null && i < parts.size(); i++) {
            if (parts.get(i).id().equals(work.part())) {
                at = i;
            }
        }
        begin(parts.get((at + 1) % parts.size()), metal.get(), now);
        chalkSound(player, now);
    }

    private void chalkSound(ServerPlayer player, long now) {
        glance(player, now);
        level.playSound(null, worldPosition, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.6F, 1.3F);
    }

    /**
     * A smithy hub lays {@code metal} here for {@code part} (#2674): the block set as a hand lays it, the part's outline
     * chalked as the part wheel would (a piece already under way keeps its work), and the finished part caught by the
     * hub at {@code hub} ({@link com.cybersicilian.exile_tinkers.forge.trip.SmithyHub#caught}). False when the cell is
     * taken or the stack is no forgeable metal.
     */
    public static boolean layForHub(ServerLevel level, BlockPos at, Direction facing, ItemStack metal, ForgeTable.Part part,
                                    BlockPos hub, long now) {
        Optional<ForgeTable.Metal> kind = ForgeTable.metalFor(metal);
        if (kind.isEmpty() || !level.getBlockState(at).canBeReplaced()) {
            return false;
        }
        level.setBlock(at, Forge.WORKPIECE.get().defaultBlockState().setValue(WorkpieceBlock.FACING, facing), Block.UPDATE_ALL);
        if (!(level.getBlockEntity(at) instanceof WorkpieceBlockEntity entity)) {
            return false;
        }
        entity.hub = hub.immutable();
        entity.lay(metal, now);
        if (!metal.has(Forge.WORK.get())) {
            entity.begin(part, kind.get(), now);
        }
        level.playSound(null, at, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.9F, 0.9F);
        return true;
    }

    /** The hub that laid this piece, or null for a hand-laid one. */
    public @Nullable BlockPos hub() {
        return hub;
    }

    /**
     * Starts (or restarts, before the first blow) the work on a part: its outline chalked, the lump at its root. A fold
     * already laid in is kept.
     */
    private Work begin(ForgeTable.Part part, ForgeTable.Metal metal, long now) {
        Work was = piece.get(Forge.WORK.get());
        Work work = new Work(part.id(), BuiltInRegistries.ITEM.getKey(part.result()), metal.material(),
                DrawGrid.Work.lay(part.pattern(), part.rootX(), part.rootY()), false,
                was == null ? Optional.empty() : was.fold(),   // a fold laid in stays through the part wheel
                PixelMask.EMPTY);   // plain ingots carry no flaws: purity is on the melt only (#304)
        piece.set(Forge.WORK.get(), work);
        sync(now);
        return work;
    }

    /** One hammer blow on sprite pixel (x, y). */
    public Strike blow(ServerPlayer player, int x, int y, long now) {
        Optional<ForgeTable.Metal> found = ForgeTable.metalFor(piece);
        Optional<ForgeTable.Anvil> anvil = ForgeTable.anvilAt(level, worldPosition.below());
        if (found.isEmpty() || anvil.isEmpty()) {
            return Strike.NONE;
        }
        ForgeTable.Metal metal = found.get();
        if (anvil.get().tier() < metal.anvil()) {
            Cue.no(player, worldPosition.below(), Why.WRONG_TOOL);
            return Strike.NONE;
        }
        if (now - lastStrike < STRIKE_TICKS) {
            return Strike.NONE;
        }
        Work work = piece.get(Forge.WORK.get());
        Optional<ForgeTable.Part> part = work == null ? firstFitting(player, metal) : ForgeTable.part(work.part());
        if (part.isEmpty()) {
            if (work == null && !ForgeTable.partsFor(metal).isEmpty()) Cue.want(player, worldPosition, piece.copyWithCount(1));
            else Cue.no(player, worldPosition, Why.WRONG_TOOL);
            return Strike.NONE;
        }
        if (piece.getCount() < Smith.ingots(player, part.get())) {
            shortOf(player, part.get());
            return Strike.NONE;
        }
        double temp = Heat.of(piece, now);
        if (temp >= metal.workTemp() || metal.coldWork()) {
            coldWarned = false;
        } else if (!coldWarned) {
            // the first blow below working heat is knocked back with the heat mark; the next lands, and may crack (#2677)
            coldWarned = true;
            lastStrike = now;
            Cue.no(player, worldPosition, Why.HEAT);
            return Strike.NONE;
        }
        if (work == null) {
            work = begin(part.get(), metal, now);
        }
        DrawGrid.Temp heat = temp >= metal.workTemp() ? DrawGrid.Temp.WORKING
                : metal.coldWork() ? DrawGrid.Temp.WORK_HARDENING : DrawGrid.Temp.TOO_COLD;
        if (heat == DrawGrid.Temp.TOO_COLD) Cue.no(player, worldPosition, Why.HEAT);
        lastStrike = now;
        // a blow on slag the melt left works that flaw out; anywhere else it is the grid's own blow (#304)
        MeltFlaws.Struck struck = work.flaws().blow(work.draw(), x, y, heat);
        DrawGrid.Blow blow = struck.blow();
        work = work.with(blow.work()).withFlaws(struck.flaws());
        ring(blow.mark(), x, y, temp);
        Beats.beat(player, WorkBeat.STRIKE, "smithy");   // the body's beat (#2884)
        // a smith who reads flaws (Smithing 60) isn't done until they are worked out; below that the slag stays in
        if (work.flaws().done(work.draw(), smithing(player))) {
            finish(player, metal, part.get(), work, anvil.get());
            // A missing part provider cannot complete the work. Keep the metal.
            if (piece.isEmpty()) return Strike.DONE;
        }
        piece.set(Forge.WORK.get(), work);
        sync(now);
        sweetSpot(player);
        return Strike.STRUCK;
    }

    /** Whether the last blow was refused as too cold (not saved): the next cold one lands. */
    private boolean coldWarned;

    /** Sprite pixel (x, y) on the anvil face, in the world, {@code lift} above the block's floor. */
    private Vec3 onFace(int x, int y, double lift) {
        int[] c = PixelFace.toBlock(WorkpieceBlock.smithFacing(getBlockState()), x, y);
        return new Vec3(worldPosition.getX() + (c[0] + 0.5) / PixelMask.SIZE, worldPosition.getY() + lift,
                worldPosition.getZ() + (c[1] + 0.5) / PixelMask.SIZE);
    }

    /**
     * Edge Sense ({@link Smith#EDGE_SENSE}, #2421): a spark, sent to this smith alone, on the pixel the best next blow
     * takes ({@link DrawGrid#bestBlow}), the one that draws the metal farthest along. Nothing without the perk.
     */
    private void sweetSpot(ServerPlayer player) {
        Work work = piece.get(Forge.WORK.get());
        if (work != null) {   // the melt's flaws, as dark specks only a smith who reads them sees (#304)
            PixelMask slag = work.flaws().shown(smithing(player)).and(work.draw().metal());
            for (int i = 0; i < PixelMask.SIZE * PixelMask.SIZE && !slag.isEmpty(); i++) {
                if (slag.has(i % PixelMask.SIZE, i / PixelMask.SIZE)) {
                    Vec3 s = onFace(i % PixelMask.SIZE, i / PixelMask.SIZE, 0.14);
                    ((ServerLevel) level).sendParticles(player, ParticleTypes.SMOKE, true, s.x, s.y, s.z, 1,
                            0.0, 0.0, 0.0, 0.0);
                }
            }
        }
        int[] at = work == null || !Smith.edgeSense(player) ? null
                : work.flaws().bestBlow(work.draw(), smithing(player));
        if (at == null) {
            return;
        }
        Vec3 p = onFace(at[0], at[1], 0.16);
        ((ServerLevel) level).sendParticles(player, ParticleTypes.ELECTRIC_SPARK, true, p.x, p.y, p.z, 2,
                0.0, 0.01, 0.0, 0.0);
    }

    private static int smithing(ServerPlayer player) {
        return com.cybersicilian.exile_core.skills.ExileSkills.level(player, com.cybersicilian.exile.rules.Skill.SMITHING);
    }

    /** What the smith hears and sees of a blow, at the pixel it landed on. */
    private void ring(DrawGrid.Mark mark, int x, int y, double temp) {
        ServerLevel server = (ServerLevel) level;
        Vec3 at = onFace(x, y, 0.14);
        double px = at.x;
        double py = at.y;
        double pz = at.z;
        float pitch = 0.9F + server.random.nextFloat() * 0.3F;
        switch (mark) {
            case DREW -> {
                level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, pitch);
                if (temp >= WorkpieceBlock.GLOW_AT) {
                    server.sendParticles(ParticleTypes.LAVA, px, py, pz, 1, 0.02, 0.0, 0.02, 0.0);
                }
            }
            case THINNED -> level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.4F,
                    pitch + 0.6F);   // a high, thin ring: there was nothing under it to move
            case CRACKED -> {
                level.playSound(null, worldPosition, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 0.6F, 0.7F);
                server.sendParticles(ParticleTypes.SMOKE, px, py, pz, 4, 0.02, 0.01, 0.02, 0.01);
            }
            case BURRED -> {
                level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 0.6F);
                server.sendParticles(ParticleTypes.CRIT, px, py, pz, 3, 0.02, 0.01, 0.02, 0.05);
            }
            case MISSED -> level.playSound(null, worldPosition, SoundEvents.ANVIL_STEP, SoundSource.BLOCKS, 0.5F,
                    1.4F);
        }
    }

    private Optional<ForgeTable.Part> firstFitting(ServerPlayer player, ForgeTable.Metal metal) {
        return ForgeTable.partsFor(metal).stream().filter(p -> Smith.canProfile(player, p.profile()))
                .filter(p -> Smith.ingots(player, p) <= piece.getCount()).findFirst();
    }

    private void finish(ServerPlayer player, ForgeTable.Metal metal, ForgeTable.Part part, Work work,
                        ForgeTable.Anvil anvil) {
        // the anvil's cap, and the smithy tier's (#2132): a finer room and anvil let a finer part off it
        // slag left in the part caps its grade, a step below Superior per flaw (#304)
        ItemStack made = TinkersParts.part(part.result(), metal.material());
        if (made.isEmpty()) {
            return;
        }
        GunForms.stamp(made, "forging", part.id());
        ForgeQuality grade = work.flaws().grade(work.draw(), Smith.qualityGrades(player) + GunForms.grades(player, made),
                SmithyTier.cap(level, worldPosition.below(), anvil, player), Smith.masterworkRoll(player));
        Optional<Temper> temper = metal.treatment() == ForgeTable.Treatment.QUENCH ? Optional.of(Temper.SOFT)
                : Optional.empty();
        made.set(Forge.FORGED.get(), new Forged(grade, temper, Characters.name(player), metal.id())
                .withFold(work.fold().filter(f -> Smith.damascus(player)))   // the fold's trait, with Damascus (#302)
                .withProfile(part.profile()));   // the outline it was drawn out to (#2912)
        Carved marks = work.marks();
        if (marks.marked()) {
            made.set(Forge.CARVED.get(), marks);
        }
        Heat heat = piece.get(Forge.HEAT.get());
        if (heat != null) {
            made.set(Forge.HEAT.get(), heat);
        }
        if (temper.isPresent()) {   // steel comes off soft: its quench card, the first time (#1885)
            com.cybersicilian.exile_core.hints.ExileHints.fire(player, "exile_tinkers:quench", made);
        }
        ItemStack rest = CastBlank.rest(piece, piece.getCount() - Smith.ingots(player, part));
        piece = ItemStack.EMPTY;
        // A hub-laid piece goes back to its hub (#2674), which carries it on; otherwise into the smith's pack.
        boolean caught = hub != null && com.cybersicilian.exile_tinkers.forge.trip.SmithyHub.caught(level, hub, made, rest);
        HammerMotion.product(HammerMotion.owner(level, worldPosition, hub), made, caught);
        if (!caught) {
            give(player, made);
            if (!rest.isEmpty()) {
                give(player, rest);
            }
        }
        Smith.train(player, part.id() + "/" + metal.id(), part.ingots(), grade.ordinal());
        PressedParts.learn(player, part, metal);   // forged by hand once: their press may make it (#303)
        level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.9F, 1.4F);
        Cue.done((ServerLevel) level, worldPosition);
        SmithyPanel.made(level, worldPosition.below());   // the smithy panel's Record (#2589)
        level.removeBlock(worldPosition, false);
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    /**
     * Read at rest while a player looks (cue/Tell, #2541): the heat dial, full once the metal is hot enough to work,
     * with the part being drawn (or the metal) in its face; the click glance adds the drawn-work dial beside it.
     */
    @Override
    public @Nullable Tell.Dial dial() {
        if (level == null || piece.isEmpty()) {
            return null;
        }
        if (workingHeat <= 0) return null;
        ItemStack face = shown().isEmpty() ? piece : shown();
        return Tell.Dial.of(Cue.Gauge.HEAT, Heat.workShare(Heat.of(piece, level.getGameTime()), workingHeat), face);
    }

    /**
     * Hot enough to work (or a metal that takes cold work): strike it with a hammer. Too cold: lift it off with empty
     * hands to heat it at a fire, a named stroke ({@code stroke:heat}) the forge's card lights as its heating step.
     */
    @Override
    public @Nullable Step next() {
        if (level == null || piece.isEmpty() || workingHeat <= 0) return null;
        return workable(level.getGameTime()) ? new Step.Stroke(s -> s.is(Forge.HAMMERS), hammer())
                : new Step.Stroke("heat", ItemStack::isEmpty, List.of());
    }

    /** A hammer for the WORK mark's ghost: the first in the hammers tag (an empty ghost would read as bare hands). */
    private static List<ItemStack> hammer() {
        return BuiltInRegistries.ITEM.getTag(Forge.HAMMERS).flatMap(set -> set.stream().findFirst())
                .map(h -> List.of(new ItemStack(h))).orElse(List.of());
    }

    @Override
    public List<Tell.Figure> figures() {
        if (level == null || piece.isEmpty()) {
            return List.of();
        }
        long celsius = Math.round(Heat.of(piece, level.getGameTime()));
        return List.of(Tell.Figure.of(Tell.Figure.HEAT, Items.BLAZE_POWDER, String.format("%,d \u00b0C", celsius)));
    }

    private void shortOf(ServerPlayer player, ForgeTable.Part part) {
        int need = Smith.ingots(player, part);
        if (piece.getCount() >= need) return;
        Cue.want(player, worldPosition, new ItemStack(piece.getItem(), need - piece.getCount()));
        Cue.glance(player, worldPosition, Cue.Gauge.FILL, piece.getCount() / (double) need, new ItemStack(piece.getItem()));
    }

    /** Show heat relative to working temperature and drawn work as separate, adjacent dials. */
    public void glance(ServerPlayer player, long now) {
        Vec3 center = Vec3.atCenterOf(worldPosition);
        ForgeTable.metalFor(piece).ifPresent(metal -> Cue.glance(player, center.add(-0.3, 0, 0),
                Cue.Gauge.HEAT, Heat.workShare(Heat.of(piece, now), metal.workTemp()), piece));
        Work work = piece.get(Forge.WORK.get());
        if (work != null) {
            ForgeTable.part(work.part()).ifPresent(part -> shortOf(player, part));
            Cue.glance(player, center.add(0.3, 0, 0), Cue.Gauge.PROGRESS,
                    work.draw().metal().count() / (double) Math.max(1, work.draw().piece().count()), shown());
            sweetSpot(player);
        }
    }

    /**
     * Client side, for the renderer: the whole finished part, shown turning above the anvil so the smith sees what they
     * are forging. Empty before a part is chosen.
     */
    @Override
    public ItemStack target() {
        Work work = piece.get(Forge.WORK.get());
        if (work == null) {
            return ItemStack.EMPTY;
        }
        if (!work.equals(targetFor)) {
            target = TinkersParts.part(work.result(), work.material());
            targetFor = work;
        }
        return target;
    }

    /**
     * Client side, for the renderer: the part as far as it is drawn out, the pixels not yet reached left out and the
     * thinned ones darker, through the same marks the finished part carries. Empty before a part is chosen.
     */
    public ItemStack shown() {
        Work work = piece.get(Forge.WORK.get());
        if (work == null) {
            return ItemStack.EMPTY;
        }
        if (!work.equals(shownFor)) {
            ItemStack part = TinkersParts.part(work.result(), work.material());
            if (!part.isEmpty()) {
                part.set(Forge.CARVED.get(), work.marks());
            }
            shown = part;
            shownFor = work;
        }
        return shown;
    }

    public boolean workable(long now) {
        return coldWork || workingHeat <= 0 || Heat.of(piece, now) >= workingHeat;
    }

    private void readMetal() {
        ForgeTable.Metal metal = ForgeTable.metalFor(piece).orElse(null);
        workingHeat = metal == null ? 0 : metal.workTemp();
        coldWork = metal != null && metal.coldWork();
    }

    private void sync(long now) {
        readMetal();
        setChanged();
        if (level == null) {
            return;
        }
        BlockState state = getBlockState();
        boolean glowing = !piece.isEmpty() && Heat.of(piece, now) >= WorkpieceBlock.GLOW_AT;
        if (state.hasProperty(WorkpieceBlock.GLOWING) && state.getValue(WorkpieceBlock.GLOWING) != glowing) {
            level.setBlock(worldPosition, state.setValue(WorkpieceBlock.GLOWING, glowing), Block.UPDATE_ALL);
        } else {
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
        SmithyPanel.refresh(level, worldPosition.below());   // the anvil's plate: heat and the part drawn (#2589)
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!piece.isEmpty()) {
            tag.put("Piece", piece.save(registries));
        }
        if (hub != null) {
            tag.put("Hub", NbtUtils.writeBlockPos(hub));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        piece = tag.contains("Piece") ? ItemStack.parse(registries, tag.getCompound("Piece")).orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY;
        hub = NbtUtils.readBlockPos(tag, "Hub").orElse(null);
        if (tag.contains("WorkingHeat")) {
            workingHeat = tag.getDouble("WorkingHeat");
            coldWork = tag.getBoolean("ColdWork");
        } else readMetal();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.putDouble("WorkingHeat", workingHeat);
        tag.putBoolean("ColdWork", coldWork);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
