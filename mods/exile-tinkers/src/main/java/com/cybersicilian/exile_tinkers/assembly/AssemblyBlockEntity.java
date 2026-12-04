package com.cybersicilian.exile_tinkers.assembly;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.assembly.Fitting;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.TableEffects;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_tinkers.forge.ForgedTools;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The parts laid on a bench and the joint being made of them ({@link Fitting.Joint}). The parts, the tool they are
 * set to make (a ghost, {@link #preview}) and the joint go to the client, whose renderer draws the head swaying over
 * the handle and, once seated, leaning by its tilt.
 */
@KeepsState.Exempt("A worksite: parts laid on a bench; breaking it returns them.")
public class AssemblyBlockEntity extends BlockEntity {
    /** The most parts a Tinkers tool takes. */
    public static final int MAX_PARTS = 4;
    /** Smithing XP for a tool put together, raised by its grade; the first of each tool counts five times. */
    static final double XP_PER_TOOL = 4.0;

    private final List<ItemStack> parts = new ArrayList<>();
    @Nullable
    private ResourceLocation plan;
    private ItemStack preview = ItemStack.EMPTY;
    private Fitting.Joint joint = Fitting.Joint.fresh(0);

    public AssemblyBlockEntity(BlockPos pos, BlockState state) {
        super(Assembly.ASSEMBLY_ENTITY.get(), pos, state);
    }

    public List<ItemStack> parts() {
        return parts;
    }

    public ItemStack preview() {
        return preview;
    }

    public Fitting.Joint joint() {
        return joint;
    }

    /** This bench's offset into the sway, so two benches side by side don't swing together. */
    public int phase() {
        return (int) Math.floorMod(worldPosition.asLong() * 31L, Fitting.SWAY_PERIOD);
    }

    /** Lays another part beside the ones there; false when it won't take it (full, or the head is already seated). */
    boolean add(ServerPlayer player, ItemStack stack) {
        if (joint.seated() || parts.size() >= MAX_PARTS || !ToolPlans.isPart(stack)) {
            Cue.no(player, worldPosition);
            return false;
        }
        parts.add(stack.copyWithCount(1));
        stack.consume(1, player);
        level.playSound(null, worldPosition, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.6F, 1.3F);
        replan(Optional.empty());
        return true;
    }

    /** An empty-hand use: turn to the next tool these parts make, and show its ghost. */
    void cycle(ServerPlayer player) {
        List<ToolPlans.Plan> plans = ToolPlans.plans(level, parts);
        if (joint.seated() || plans.size() < 2) {
            if (!preview.isEmpty()) {
                Cue.show(player, worldPosition, preview);
            } else {
                Cue.no(player, worldPosition);
            }
            return;
        }
        int at = 0;
        for (int i = 0; i < plans.size(); i++) {
            if (plans.get(i).id().equals(plan)) {
                at = i;
            }
        }
        replan(Optional.of(plans.get((at + 1) % plans.size())));
        level.playSound(null, worldPosition, SoundEvents.WOOD_STEP, SoundSource.BLOCKS, 0.4F, 1.4F);
        Cue.show(player, worldPosition, preview);
    }

    /**
     * A hammer blow {@code offset} blocks to the smith's right of the centre at game time {@code now}; true when it
     * struck the joint (and so wears the hammer).
     */
    boolean strike(ServerPlayer player, double offset, long now) {
        Optional<ToolPlans.Plan> chosen = plan == null ? Optional.empty() : ToolPlans.plan(level, parts, plan);
        if (chosen.isEmpty()) {
            Cue.no(player, worldPosition);   // these parts don't make a tool yet
            return false;
        }
        boolean steady = TableEffects.has(player, TableEffects.STEADY_HANDS);
        double sway = Fitting.sway(now, phase());
        boolean seating = !joint.seated();
        joint = Fitting.strike(joint, Fitting.Side.of(offset), sway, steady);
        ServerLevel server = (ServerLevel) level;
        Vec3 at = Vec3.atCenterOf(worldPosition).add(0, -0.4, 0);
        if (seating) {
            server.playSound(null, worldPosition, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.9F, 0.8F);
        } else {
            server.playSound(null, worldPosition, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.25F,
                    1.6F + 0.1F * joint.driven());
            server.playSound(null, worldPosition, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.8F, 0.9F);
        }
        server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, preview), at.x, at.y, at.z, 4,
                0.12, 0.02, 0.12, 0.04);
        if (joint.locked()) {
            finish(player, chosen.get());
        } else {
            sync();
        }
        return true;
    }

    /** The joint is locked: build the tool, grade it, and pop it up off the bench. */
    private void finish(ServerPlayer player, ToolPlans.Plan chosen) {
        ItemStack tool = chosen.build();
        ServerLevel server = (ServerLevel) level;
        if (tool.isEmpty()) {
            Cue.no(player, worldPosition);
            joint = Fitting.Joint.fresh(parts.size());
            sync();
            return;
        }
        ForgeQuality fit = Fitting.grade(joint.tilt());
        ToolStack stack = ToolStack.from(tool);
        if (ForgedTools.apply(stack, chosen.ordered(), Optional.of(fit))) {
            stack.rebuildStats();
            stack.updateStack(tool);
        }
        ForgeQuality grade = ForgedTools.grade(chosen.ordered(), Optional.of(fit));
        ExileXp.awardFirst(player, Skill.SMITHING, XP_PER_TOOL * parts.size() * (1.0 + 0.25 * grade.ordinal()),
                "assemble:" + BuiltInRegistries.ITEM.getKey(tool.getItem()));
        parts.clear();
        Cue.done(server, worldPosition);
        server.removeBlock(worldPosition, false);
        Block.popResource(server, worldPosition, tool);
    }

    /** Everything laid here, for lifting back or for breaking the block. */
    List<ItemStack> takeAll() {
        List<ItemStack> out = new ArrayList<>(parts);
        parts.clear();
        return out;
    }

    /** Re-reads which tool the parts make: the given plan, the current one if still made, or the first. */
    private void replan(Optional<ToolPlans.Plan> to) {
        List<ToolPlans.Plan> plans = ToolPlans.plans(level, parts);
        ToolPlans.Plan pick = to.orElse(null);
        if (pick == null) {
            pick = plans.stream().filter(p -> p.id().equals(plan)).findFirst()
                    .orElse(plans.isEmpty() ? null : plans.getFirst());
        }
        plan = pick == null ? null : pick.id();
        preview = pick == null ? ItemStack.EMPTY : pick.build();
        joint = Fitting.Joint.fresh(parts.size());
        sync();
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeShared(tag, registries);
        if (plan != null) {
            tag.putString("Plan", plan.toString());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        parts.clear();
        for (Tag t : tag.getList("Parts", Tag.TAG_COMPOUND)) {
            ItemStack.parse(registries, t).ifPresent(parts::add);
        }
        preview = tag.contains("Preview")
                ? ItemStack.parse(registries, tag.getCompound("Preview")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        plan = tag.contains("Plan") ? ResourceLocation.tryParse(tag.getString("Plan")) : null;
        joint = new Fitting.Joint(tag.getBoolean("Seated"), tag.getInt("Tilt"), tag.getInt("Driven"),
                tag.contains("Drives") ? tag.getInt("Drives") : Fitting.drivesFor(parts.size()));
    }

    /** What the client needs to draw the bench: the parts, the tool's ghost and the joint. */
    private void writeShared(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (ItemStack part : parts) {
            list.add(part.save(registries));
        }
        tag.put("Parts", list);
        if (!preview.isEmpty()) {
            tag.put("Preview", preview.save(registries));
        }
        tag.putBoolean("Seated", joint.seated());
        tag.putInt("Tilt", joint.tilt());
        tag.putInt("Driven", joint.driven());
        tag.putInt("Drives", joint.drives());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeShared(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
