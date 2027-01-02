package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.hints.ScenePose;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.pottery.ClayForm;
import com.cybersicilian.exile.rules.pottery.ClayPattern;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Clay being formed on the ground: the voxels laid so far ({@link ClayForm}, from the rules), the clay banked, and
 * the form chosen (its pattern is kept here too, so the client can draw the ghost and a reload can't change a piece
 * half made).
 */
@KeepsState.Exempt("A worksite: clay being formed on the ground; breaking it returns the clay.")
public class ClayFormingBlockEntity extends BlockEntity implements ScenePose {
    private ClayForm form = new ClayForm();
    private ResourceLocation formId;
    private ClayPattern pattern;
    private ResourceLocation result;
    private int count = 1;
    /** Set when the piece is finished, so removing the block hands back no clay. */
    boolean finished;
    /** {@link #aimShape} and {@link #formShape}, built when first asked for after a change. */
    private VoxelShape aim, laid;

    public ClayFormingBlockEntity(BlockPos pos, BlockState state) {
        super(PotteryRegistry.CLAY_FORMING_BE.get(), pos, state);
    }

    public ClayForm form() { return form; }

    public ClayPattern pattern() { return pattern; }

    public ResourceLocation result() { return result; }

    /**
     * The shape you aim at: every laid voxel, and the working layer's cells still to fill. Aim lands on the clay you
     * see, not on a slab over the whole spot, so the column a pinch or an add picks is the one under the crosshair.
     */
    public VoxelShape aimShape() {
        if (aim != null) return aim;
        VoxelShape shape = voxels(true);
        aim = shape.isEmpty() ? Block.box(0, 0, 0, 16, 1, 16) : shape;
        return aim;
    }

    /**
     * The clay actually laid, as one merged shape: the outline drawn round the work as it is pinched (ClayAim), so the
     * line hugs what is left of the clay rather than a block or the ghost of the form. Empty when nothing is laid.
     */
    public VoxelShape formShape() {
        if (laid == null) laid = voxels(false);
        return laid;
    }

    /** Every laid voxel, and with {@code ghost} the working layer's cells still to fill, one box per run along x. */
    private VoxelShape voxels(boolean ghost) {
        VoxelShape shape = Shapes.empty();
        int working = !ghost || pattern == null ? -1 : form.workingLayer(pattern);
        for (int y = 0; y < ClayPattern.MAX_LAYERS; y++) {
            long cells = form.layer(y) | (y == working ? form.missing(pattern, y) : 0L);
            for (int z = 0; z < ClayPattern.SIZE; z++) {
                // one box per run along x keeps the union small
                for (int x = 0; x < ClayPattern.SIZE; x++) {
                    if ((cells & ClayPattern.bit(x, z)) == 0) continue;
                    int end = x;
                    while (end + 1 < ClayPattern.SIZE && (cells & ClayPattern.bit(end + 1, z)) != 0) end++;
                    shape = Shapes.joinUnoptimized(shape, Block.box(x * 2, y * 2, z * 2, (end + 1) * 2, (y + 1) * 2, (z + 1) * 2), BooleanOp.OR);
                    x = end;
                }
            }
        }
        return shape.isEmpty() ? shape : shape.optimize();
    }

    /** Picks the first form when the clay is first laid. */
    public void start() {
        List<PotteryTables.Form> forms = PotteryTables.forms();
        if (!forms.isEmpty()) choose(forms.get(0));
        form.addBall();
        changed();
    }

    /**
     * Ponder (#2544): the first clay ball lays the board on its first form; each later ball builds the form up by its
     * next layer, as pressing clay column by column does, so the scene shows the piece rising. Never finishes it.
     */
    @Override
    public boolean pose(ItemStack used) {
        if (!used.is(PotteryRegistry.CLAY)) return false;
        if (pattern == null) {
            start();
            return pattern != null;
        }
        int layer = form.workingLayer(pattern);
        boolean any = false;
        for (int x = 0; x < ClayPattern.SIZE; x++) {
            for (int z = 0; z < ClayPattern.SIZE; z++) {
                ClayForm.Add r = form.add(pattern, x, z);
                if (r == ClayForm.Add.NEEDS_CLAY) {
                    form.addBall();
                    r = form.add(pattern, x, z);
                }
                any |= r == ClayForm.Add.ADDED;
                if (form.matches(pattern) || form.workingLayer(pattern) != layer) {
                    changed();
                    return true;
                }
            }
        }
        changed();
        return any;
    }

    private void choose(PotteryTables.Form f) {
        formId = f.id();
        pattern = f.pattern();
        result = f.result();
        count = f.count();
    }

    /** Steps to the next (or previous) form in the table and says which it is. */
    public void cycle(ServerPlayer player, boolean back) {
        List<PotteryTables.Form> forms = PotteryTables.forms();
        if (forms.isEmpty()) {
            Cue.no(player, worldPosition, Why.EMPTY);
            return;
        }
        int i = -1;
        for (int k = 0; k < forms.size(); k++) if (forms.get(k).id().equals(formId)) i = k;
        int next = Math.floorMod(i + (back ? -1 : 1), forms.size());
        choose(forms.get(next));
        changed();
        // a ghost of the piece this form makes rises over the clay; the outline on the board shows its shape
        if (result != null) Cue.show(player, worldPosition, new ItemStack(BuiltInRegistries.ITEM.get(result)));
    }

    private Component resultName() {
        return result == null ? Component.literal("?") : BuiltInRegistries.ITEM.get(result).getDescription();
    }

    /** Lays a voxel at column (x, z), banking a clay ball from {@code held} when the bank is empty. */
    public void add(ServerPlayer player, ItemStack held, int x, int z) {
        if (pattern == null) {
            Cue.no(player, worldPosition, Why.CHOOSE);
            return;
        }
        if (form.strayOnly(pattern) != 0) {
            // Every cell the layer wants is filled; only stray clay holds the piece back, and more clay won't help.
            stray(player);
            return;
        }
        int y = form.workingLayer(pattern);
        ClayForm.Add r = form.add(pattern, x, z);
        if (r == ClayForm.Add.NEEDS_CLAY) {
            if (!player.getAbilities().instabuild) held.shrink(1);
            form.addBall();
            r = form.add(pattern, x, z);
        }
        if (r != ClayForm.Add.ADDED) return;
        Beats.beat(player, WorkBeat.KNEAD, "pottery");
        if (level != null) level.playSound(null, worldPosition, SoundEvents.MUD_PLACE, SoundSource.BLOCKS, 0.5f, 1.4f);
        squish(x, y, z, true);
        if (form.matches(pattern)) finish(player);
        else {
            changed();
            if (form.strayOnly(pattern) != 0) stray(player);
        }
    }

    /**
     * Points at the first stray voxel of the working layer with the FULL mark (#2677): the rest of the layer matches,
     * so the stray clay (already throbbing red) is what to pinch off.
     */
    private void stray(ServerPlayer player) {
        long cells = form.strayOnly(pattern);
        int y = form.workingLayer(pattern);
        int i = Long.numberOfTrailingZeros(cells);
        double v = 1.0 / ClayPattern.SIZE;
        Cue.no(player, new Vec3(worldPosition.getX() + (i % ClayPattern.SIZE + 0.5) * v,
                worldPosition.getY() + (y + 1) * v + 0.1, worldPosition.getZ() + (i / ClayPattern.SIZE + 0.5) * v), Why.FULL);
    }

    /** Pinches away the top voxel of column (x, z). */
    public void pinch(int x, int z) {
        int y = form.pinch(x, z);
        if (y < 0) return;
        if (level != null) level.playSound(null, worldPosition, SoundEvents.MUD_BREAK, SoundSource.BLOCKS, 0.4f, 1.6f);
        squish(x, y, z, false);
        changed();
    }

    /**
     * A press or a pinch, heard and seen by everyone nearby: a soft squish and a few crumbs of clay off the voxel.
     * Pressing spreads them low and wide; pinching flicks them up. The press or pinch tween itself is the renderer's.
     */
    private void squish(int x, int y, int z, boolean press) {
        if (!(level instanceof ServerLevel server)) return;
        double v = 1.0 / ClayPattern.SIZE;
        double cx = worldPosition.getX() + (x + 0.5) * v, cy = worldPosition.getY() + (y + 1) * v, cz = worldPosition.getZ() + (z + 0.5) * v;
        server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.CLAY_BALL)), cx, cy, cz,
                press ? 4 : 3, press ? 0.06 : 0.02, 0.01, press ? 0.06 : 0.02, press ? 0.03 : 0.08);
        server.playSound(null, worldPosition, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.BLOCKS, 0.25f,
                (press ? 1.3f : 1.7f) + server.random.nextFloat() * 0.2f);
    }

    /** Fill the selected pattern in one operation, accounting for all clay already laid or banked. */
    public boolean pull(ServerPlayer p, ItemStack clay, boolean leave) {
        if (finished || result == null || pattern == null || level == null || !clay.is(PotteryRegistry.CLAY))
            return false;
        if (leave && (form.voxels()==0 || form.voxels()>=pattern.voxels())) return false;
        for(int y=0;y<ClayPattern.MAX_LAYERS;y++) if(form.extra(pattern,y)!=0)return false;
        int balls=pattern.balls(ClayForm.VOXELS_PER_BALL);
        int due=Math.max(0,balls-form.ballsBack());
        if (clay.getCount()<due) return false;
        if(!p.getAbilities().instabuild)clay.shrink(due);
        if(leave){
            for(int i=0;i<due;i++)form.addBall();
            changed();
        }else{
            if(form.ballsBack()<balls)for(int i=0;i<due;i++)form.addBall();
            completePaid(p);
        }
        return true;
    }

    public boolean completePaid(ServerPlayer p) {
        if (finished || level==null || pattern==null || result==null || form.voxels()==0 && form.banked()==0)return false;
        int paid=form.ballsBack()*ClayForm.VOXELS_PER_BALL;
        if(paid<pattern.voxels())return false;
        for(int y=0;y<ClayPattern.MAX_LAYERS;y++)if(form.extra(pattern,y)!=0)return false;
        form=new ClayForm(pattern.layers(),paid-pattern.voxels());
        finish(p);
        return true;
    }

    private void finish(ServerPlayer player) {
        if (level == null) return;
        finished = true;
        ItemStack out = new ItemStack(BuiltInRegistries.ITEM.get(result), Math.max(1, count));
        if (player != null) com.cybersicilian.exile_core.skills.Workshop.crafted(player, out);
        int left = form.ballsLeftOver();
        // Construction XP, through Core's one award path; a bigger piece is more work
        if(player!=null)ExileXp.award(player, Skill.CONSTRUCTION, 2.0 + pattern.voxels() / 24.0);
        if(player!=null)com.cybersicilian.exile_core.event.NicheActs.credit(player, com.cybersicilian.exile_core.event.NicheActs.FORM_CLAY, result, 0);
        level.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        Block.popResource(level, worldPosition, out);
        if (left > 0) Block.popResource(level, worldPosition, new ItemStack(Items.CLAY_BALL, left));
        level.playSound(null, worldPosition, SoundEvents.MUD_BRICKS_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
        if (level instanceof ServerLevel server) Cue.done(server, worldPosition);
    }

    private void changed() {
        aim = null;
        laid = null;
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // --- saving ----------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag);
    }

    private void write(CompoundTag tag) {
        tag.putLongArray("voxels", form.layers());
        tag.putInt("banked", form.banked());
        if (formId != null) tag.putString("form", formId.toString());
        if (pattern != null) tag.putLongArray("pattern", pattern.layers());
        if (result != null) tag.putString("result", result.toString());
        tag.putInt("count", count);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        form = new ClayForm(tag.getLongArray("voxels"), tag.getInt("banked"));
        formId = tag.contains("form") ? ResourceLocation.tryParse(tag.getString("form")) : null;
        long[] p = tag.getLongArray("pattern");
        pattern = p.length > 0 ? new ClayPattern(p) : null;
        result = tag.contains("result") ? ResourceLocation.tryParse(tag.getString("result")) : null;
        count = tag.contains("count") ? tag.getInt("count") : 1;
        aim = null;
        laid = null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        write(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
