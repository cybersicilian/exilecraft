package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.forging.DrawGrid;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.forging.Temper;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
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
public class WorkpieceBlockEntity extends BlockEntity {
    /** Ticks between blows: holding use repeats every 4, so a held hammer rings every other repeat. */
    public static final int STRIKE_TICKS = 8;

    public enum Strike { NONE, STRUCK, DONE }

    private ItemStack piece = ItemStack.EMPTY;
    private long lastStrike = Long.MIN_VALUE / 2;
    private ItemStack shown = ItemStack.EMPTY;
    private @Nullable Work shownFor;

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

    /** Lifts the piece off (work and heat kept) and leaves the block empty. */
    public ItemStack takePiece() {
        ItemStack out = piece;
        piece = ItemStack.EMPTY;
        setChanged();
        return out;
    }

    /** Adds one more ingot of the same metal before the first strike; true when it went on. */
    boolean add(ServerPlayer player, ItemStack held, long now) {
        Optional<ForgeTable.Metal> metal = ForgeTable.metalFor(piece);
        if (metal.isEmpty() || held.has(Forge.FORGED.get()) || ForgeTable.metalFor(held).filter(metal.get()::equals).isEmpty()) {
            return false;
        }
        if (piece.has(Forge.WORK.get())) {
            Cue.no(player, worldPosition);   // already under the hammer: no more metal goes on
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

    /** Sneak-use: turns to the next part this much metal can make. Refused once the work has begun. */
    void cycle(ServerPlayer player, long now) {
        Optional<ForgeTable.Metal> metal = ForgeTable.metalFor(piece);
        if (metal.isEmpty()) {
            return;
        }
        Work work = piece.get(Forge.WORK.get());
        if (work != null && work.started()) {
            Cue.no(player, worldPosition);   // the work has begun: the part is set
            return;
        }
        List<ForgeTable.Part> parts = ForgeTable.partsFor(metal.get());
        if (parts.isEmpty()) {
            Cue.no(player, worldPosition);
            return;
        }
        int at = -1;
        for (int i = 0; work != null && i < parts.size(); i++) {
            if (parts.get(i).id().equals(work.part())) {
                at = i;
            }
        }
        ForgeTable.Part next = parts.get((at + 1) % parts.size());
        Work begun = begin(next, metal.get(), now);
        Cue.show(player, worldPosition, TinkersParts.part(next.result(), begun.material()));
        if (piece.getCount() < next.ingots()) {
            Cue.want(player, worldPosition, piece.copyWithCount(next.ingots() - piece.getCount()));
        }
        level.playSound(null, worldPosition, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.6F, 1.3F);
    }

    /** Starts (or restarts, before the first blow) the work on a part: its outline chalked, the lump at its root. */
    private Work begin(ForgeTable.Part part, ForgeTable.Metal metal, long now) {
        Work work = new Work(part.id(), BuiltInRegistries.ITEM.getKey(part.result()), metal.material(),
                DrawGrid.Work.lay(part.pattern(), part.rootX(), part.rootY()));
        piece.set(Forge.WORK.get(), work);
        sync(now);
        return work;
    }

    /** One hammer blow on sprite pixel (x, y). */
    public Strike blow(ServerPlayer player, int x, int y, long now) {
        Optional<ForgeTable.Metal> found = ForgeTable.metalFor(piece);
        Optional<ForgeTable.Anvil> anvil = ForgeTable.anvilAt(level.getBlockState(worldPosition.below()));
        if (found.isEmpty() || anvil.isEmpty()) {
            return Strike.NONE;
        }
        ForgeTable.Metal metal = found.get();
        if (anvil.get().tier() < metal.anvil()) {
            Cue.no(player, worldPosition.below());   // too soft an anvil for this metal
            return Strike.NONE;
        }
        if (now - lastStrike < STRIKE_TICKS) {
            return Strike.NONE;
        }
        Work work = piece.get(Forge.WORK.get());
        Optional<ForgeTable.Part> part = work == null ? firstFitting(metal) : ForgeTable.part(work.part());
        if (part.isEmpty()) {
            Cue.no(player, worldPosition);
            return Strike.NONE;
        }
        if (piece.getCount() < part.get().ingots()) {
            // Not enough metal for this part: a ghost of the ingots still missing.
            Cue.want(player, worldPosition, piece.copyWithCount(part.get().ingots() - piece.getCount()));
            return Strike.NONE;
        }
        if (work == null) {
            work = begin(part.get(), metal, now);
        }
        double temp = Heat.of(piece, now);
        DrawGrid.Temp heat = temp >= metal.workTemp() ? DrawGrid.Temp.WORKING
                : metal.coldWork() ? DrawGrid.Temp.WORK_HARDENING : DrawGrid.Temp.TOO_COLD;
        lastStrike = now;
        DrawGrid.Blow blow = DrawGrid.blow(work.draw(), x, y, heat);
        work = work.with(blow.work());
        ring(blow.mark(), x, y, temp);
        if (heat != DrawGrid.Temp.WORKING) {
            // Below working heat: the dial shows how far short it is (lift it back to the fire).
            Cue.glance(player, worldPosition, Cue.Gauge.HEAT, temp / metal.workTemp(), piece);
        }
        if (work.draw().done()) {
            finish(player, metal, part.get(), work, anvil.get());
            return Strike.DONE;
        }
        piece.set(Forge.WORK.get(), work);
        sync(now);
        return Strike.STRUCK;
    }

    /** What the smith hears and sees of a blow, at the pixel it landed on. */
    private void ring(DrawGrid.Mark mark, int x, int y, double temp) {
        ServerLevel server = (ServerLevel) level;
        int[] c = PixelFace.toBlock(WorkpieceBlock.smithFacing(getBlockState()), x, y);
        double px = worldPosition.getX() + (c[0] + 0.5) / PixelMask.SIZE;
        double py = worldPosition.getY() + 0.14;
        double pz = worldPosition.getZ() + (c[1] + 0.5) / PixelMask.SIZE;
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

    private Optional<ForgeTable.Part> firstFitting(ForgeTable.Metal metal) {
        return ForgeTable.partsFor(metal).stream().filter(p -> p.ingots() <= piece.getCount()).findFirst();
    }

    private void finish(ServerPlayer player, ForgeTable.Metal metal, ForgeTable.Part part, Work work,
                        ForgeTable.Anvil anvil) {
        ForgeQuality grade = DrawGrid.grade(work.draw(), Smith.qualityGrades(player), anvil.cap(),
                Smith.masterworkRoll(player));
        ItemStack made = TinkersParts.part(part.result(), metal.material());
        if (made.isEmpty()) {
            return;
        }
        Optional<Temper> temper = metal.treatment() == ForgeTable.Treatment.QUENCH ? Optional.of(Temper.SOFT)
                : Optional.empty();
        made.set(Forge.FORGED.get(), new Forged(grade, temper, player.getGameProfile().getName(), metal.id()));
        Carved marks = work.marks();
        if (marks.marked()) {
            made.set(Forge.CARVED.get(), marks);
        }
        Heat heat = piece.get(Forge.HEAT.get());
        if (heat != null) {
            made.set(Forge.HEAT.get(), heat);
        }
        ItemStack rest = piece.copyWithCount(piece.getCount() - part.ingots());
        rest.remove(Forge.WORK.get());
        piece = ItemStack.EMPTY;
        give(player, made);
        if (!rest.isEmpty()) {
            give(player, rest);
        }
        Smith.train(player, part.id() + "/" + metal.id(), part.ingots(), grade.ordinal());
        level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.9F, 1.4F);
        Cue.done((ServerLevel) level, worldPosition);
        level.removeBlock(worldPosition, false);
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    /**
     * A look at the piece (an empty hand, a laid or added ingot): before work begins, a heat dial towards working heat
     * with the metal in its face; once it has, a progress dial of how much of the part is drawn out, with the part.
     */
    public void glance(ServerPlayer player, long now) {
        Optional<ForgeTable.Metal> metal = ForgeTable.metalFor(piece);
        if (metal.isEmpty()) {
            return;
        }
        double temp = Heat.of(piece, now);
        Work work = piece.get(Forge.WORK.get());
        if (work == null || temp < metal.get().workTemp() && !metal.get().coldWork()) {
            Cue.glance(player, worldPosition, Cue.Gauge.HEAT, temp / metal.get().workTemp(), piece);
            return;
        }
        int target = Math.max(1, work.draw().piece().count());
        Cue.glance(player, worldPosition, Cue.Gauge.PROGRESS, (double) work.draw().metal().count() / target,
                TinkersParts.part(work.result(), work.material()));
    }

    /** The look line (an empty hand, or turning the wheel): the part, how much of it is drawn out, the heat. */
    public Component status(long now) {
        Work work = piece.get(Forge.WORK.get());
        int temp = (int) Heat.of(piece, now);
        Optional<ForgeTable.Part> part = work == null ? Optional.empty() : ForgeTable.part(work.part());
        if (work == null || part.isEmpty()) {
            return Component.translatable("exile_tinkers.forging.status_idle", piece.getCount(),
                    piece.getHoverName(), temp);
        }
        return Component.translatable("exile_tinkers.forging.status", partName(part.get()),
                work.draw().metal().count(), work.draw().piece().count(), temp);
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

    static Component partName(ForgeTable.Part part) {
        return part.result().getDescription();
    }

    private void sync(long now) {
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
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!piece.isEmpty()) {
            tag.put("Piece", piece.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        piece = tag.contains("Piece") ? ItemStack.parse(registries, tag.getCompound("Piece")).orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
