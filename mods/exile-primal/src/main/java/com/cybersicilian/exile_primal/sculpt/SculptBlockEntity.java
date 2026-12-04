package com.cybersicilian.exile_primal.sculpt;

import com.cybersicilian.exile_primal.PrimalRegistry;
import com.cybersicilian.exile_primal.Worksite;
import com.cybersicilian.exile_primal.api.PrimalHooks;
import com.cybersicilian.exile_primal.data.PrimalTables;
import com.cybersicilian.primal.rules.Grid;
import com.cybersicilian.primal.rules.Sculpt;
import com.cybersicilian.primal.rules.Voxels;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A piece being sculpted ({@link Sculpt}, clay formed by hand): the voxels laid so far, the material banked, the stock
 * it is made of, and the pattern chosen (its shape is kept here too, so the client can draw the ghost and a reload
 * can't change a piece half made).
 */
public class SculptBlockEntity extends BlockEntity {
    private Sculpt form = new Sculpt();
    private ResourceLocation surface = PrimalTables.FORGING;
    @Nullable
    private ResourceLocation stockId;
    private ItemStack stockItem = ItemStack.EMPTY;
    private int perItem = Sculpt.VOXELS_PER_ITEM;
    private String material = "";
    private Block display = Blocks.CLAY;
    @Nullable
    private ResourceLocation patternId;
    @Nullable
    private Voxels pattern;
    /** Set when the piece is finished, so removing the block hands nothing back. */
    boolean finished;

    public SculptBlockEntity(BlockPos pos, BlockState state) {
        super(PrimalRegistry.SCULPTING_BE.get(), pos, state);
    }

    public Sculpt form() {
        return form;
    }

    @Nullable
    public Voxels pattern() {
        return pattern;
    }

    public Block display() {
        return display;
    }

    /** Layers of the work's outline (the shape aimed at): the working layer is its top. */
    public int outlineLayers() {
        return form.outlineLayers(pattern);
    }

    /** Whole stock items to hand back when unfinished work is broken up. */
    ItemStack giveBack() {
        int n = form.itemsBack(perItem);
        return n <= 0 || stockItem.isEmpty() ? ItemStack.EMPTY : stockItem.copyWithCount(n);
    }

    /** Lays the first item of stock and picks the first pattern. */
    public void start(ServerPlayer player, PrimalTables.Surface s, PrimalTables.Stock row) {
        surface = s.id();
        stockId = row.id();
        stockItem = row.match().stacks().isEmpty() ? ItemStack.EMPTY : row.match().stacks().get(0).copyWithCount(1);
        perItem = row.voxels();
        material = row.material();
        display = row.display();
        form.bank(perItem);
        List<PrimalTables.Pattern> patterns = PrimalTables.patterns(surface, material);
        if (!patterns.isEmpty()) {
            choose(patterns.get(0));
            PrimalHooks.feedback().show(player, worldPosition, preview(patterns.get(0)));
        }
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.MUD_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
        }
        changed();
    }

    private ItemStack preview(PrimalTables.Pattern p) {
        return level == null ? ItemStack.EMPTY : p.result().preview(level.registryAccess(), material);
    }

    private void choose(PrimalTables.Pattern p) {
        patternId = p.id();
        pattern = p.shape();
    }

    /** Steps to the next pattern and shows what it makes. */
    public void cycle(ServerPlayer player) {
        List<PrimalTables.Pattern> patterns = PrimalTables.patterns(surface, material);
        if (patterns.isEmpty()) {
            PrimalHooks.feedback().no(player, worldPosition);
            return;
        }
        int i = -1;
        for (int k = 0; k < patterns.size(); k++) {
            if (patterns.get(k).id().equals(patternId)) {
                i = k;
            }
        }
        PrimalTables.Pattern next = patterns.get(Math.floorMod(i + 1, patterns.size()));
        choose(next);
        changed();
        PrimalHooks.feedback().show(player, worldPosition, preview(next));
    }

    /** Whether the held item is this piece's stock. */
    boolean isStock(ItemStack held) {
        if (stockId == null) {
            return false;
        }
        for (PrimalTables.Stock row : PrimalTables.stock()) {
            if (row.id().equals(stockId)) {
                return row.match().test(held);
            }
        }
        return !stockItem.isEmpty() && ItemStack.isSameItem(stockItem, held);
    }

    /** Lays a voxel at column (x, z), banking an item from {@code held} when the bank is empty. */
    public void add(ServerPlayer player, ItemStack held, int x, int z) {
        if (pattern == null) {
            PrimalHooks.feedback().no(player, worldPosition);
            return;
        }
        int y = form.workingLayer(pattern);
        Sculpt.Add r = form.add(pattern, x, z);
        if (r == Sculpt.Add.NEEDS_STOCK) {
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            form.bank(perItem);
            r = form.add(pattern, x, z);
        }
        if (r != Sculpt.Add.ADDED) {
            return;
        }
        squish(x, y, z, true);
        if (form.matches(pattern)) {
            finish(player);
        } else {
            changed();
        }
    }

    /** Takes back the top voxel of column (x, z). */
    public void take(int x, int z) {
        int y = form.take(x, z);
        if (y < 0) {
            return;
        }
        squish(x, y, z, false);
        changed();
    }

    /** A press or a take, heard and seen by everyone near: a soft squish and a few crumbs off the voxel. */
    private void squish(int x, int y, int z, boolean press) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        double v = 1.0 / Grid.SIZE;
        double cx = worldPosition.getX() + (x + 0.5) * v;
        double cy = worldPosition.getY() + (y + 1) * v;
        double cz = worldPosition.getZ() + (z + 0.5) * v;
        ItemStack crumb = stockItem.isEmpty() ? new ItemStack(display) : stockItem;
        server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, crumb), cx, cy, cz,
                press ? 4 : 3, press ? 0.06 : 0.02, 0.01, press ? 0.06 : 0.02, press ? 0.03 : 0.08);
        server.playSound(null, worldPosition, press ? SoundEvents.MUD_PLACE : SoundEvents.MUD_BREAK, SoundSource.BLOCKS,
                0.45F, press ? 1.4F : 1.6F);
        server.playSound(null, worldPosition, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.BLOCKS, 0.25F,
                (press ? 1.3F : 1.7F) + server.random.nextFloat() * 0.2F);
    }

    private void finish(ServerPlayer player) {
        if (!(level instanceof ServerLevel server) || patternId == null) {
            return;
        }
        PrimalTables.Pattern p = PrimalTables.pattern(patternId);
        PrimalTables.Surface s = PrimalTables.surface(surface);
        finished = true;
        ItemStack out = p == null ? ItemStack.EMPTY : p.result().make(server.registryAccess(), material);
        int left = form.itemsLeftOver(perItem);
        level.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        Block.popResource(level, worldPosition, out);
        if (left > 0 && !stockItem.isEmpty()) {
            Block.popResource(level, worldPosition, stockItem.copyWithCount(left));
        }
        level.playSound(null, worldPosition, SoundEvents.MUD_BRICKS_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
        PrimalHooks.feedback().done(server, worldPosition);
        if (!out.isEmpty() && s != null) {
            // a bigger piece is more work
            Worksite.finished(player, surface, patternId, out, s.effort() * (1.0 + pattern.voxels() / 48.0), s.skill());
        }
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // ---- saving --------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag);
        tag.putString("material", material);
        if (stockId != null) {
            tag.putString("stock", stockId.toString());
        }
        if (!stockItem.isEmpty()) {
            tag.put("stock_item", stockItem.save(registries));
        }
        tag.putInt("per_item", perItem);
        if (patternId != null) {
            tag.putString("pattern_id", patternId.toString());
        }
    }

    private void write(CompoundTag tag) {
        tag.putString("surface", surface.toString());
        tag.putLongArray("voxels", form.layers());
        tag.putInt("banked", form.banked());
        if (pattern != null) {
            tag.putLongArray("pattern", pattern.layers());
        }
        tag.putString("display", BuiltInRegistries.BLOCK.getKey(display).toString());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("surface")) {
            surface = ResourceLocation.parse(tag.getString("surface"));
        }
        form = new Sculpt(tag.getLongArray("voxels"), tag.getInt("banked"));
        long[] p = tag.getLongArray("pattern");
        pattern = p.length > 0 ? new Voxels(p) : null;
        if (tag.contains("display")) {
            display = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(tag.getString("display")));
        }
        if (tag.contains("material")) {
            material = tag.getString("material");
        }
        stockId = tag.contains("stock") ? ResourceLocation.tryParse(tag.getString("stock")) : stockId;
        if (tag.contains("stock_item")) {
            stockItem = ItemStack.parse(registries, tag.getCompound("stock_item")).orElse(ItemStack.EMPTY);
        }
        if (tag.contains("per_item")) {
            perItem = Math.max(1, tag.getInt("per_item"));
        }
        patternId = tag.contains("pattern_id") ? ResourceLocation.tryParse(tag.getString("pattern_id")) : patternId;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        write(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
