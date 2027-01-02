package com.cybersicilian.exile_tinkers.act0.carving;

import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
import com.cybersicilian.exile_tinkers.act0.WorkTarget;
import com.cybersicilian.exile.rules.knapping.CarveGrid;
import com.cybersicilian.exile.rules.knapping.KnapGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.api.WorkPreview;
import com.cybersicilian.exile_core.hints.ScenePose;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_tinkers.act0.Act0;
import com.cybersicilian.exile_tinkers.act0.knapping.KnapTable;
import com.cybersicilian.exile_tinkers.act0.knapping.Medium;
import com.cybersicilian.exile_tinkers.forge.Carved;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.PixelFace;
import com.cybersicilian.exile_tinkers.gunsmith.GunForms;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A piece being whittled or carved ({@link CarveGrid.Work}): the part's pattern (its sprite), the stock left, the
 * pixels splintered by tears. The client gets all three to draw it.
 *
 * <p>Hold to cut: holding use repeats it every few ticks, and each hit is joined to the same carver's last one by a
 * {@link CarveGrid#stroke} when it came within {@link #STROKE_GAP} ticks, so a sweep of the knife cuts the line it
 * crossed. A fresh hit after a pause starts a new stroke.
 */
@KeepsState.Exempt("A worksite: a stick or bone laid down to carve; breaking it untouched returns the stock.")
public class CarvingBlockEntity extends BlockEntity implements ScenePose, WorkPreview {
    /** Ticks between two hits of one held stroke (vanilla repeats a held use every 4). */
    static final int STROKE_GAP = 6;
    /** Construction XP for a finished part (five times for the first of each kind, Core's "first" rule). */
    static final double XP_PER_CARVING = 5.0;

    private record Stroke(int x, int y, long tick) {
    }

    private ItemStack source = ItemStack.EMPTY;
    private String material = "";
    private Block display = Blocks.STRIPPED_OAK_LOG;
    private Medium medium = Medium.WOOD;
    @Nullable
    private ResourceLocation pattern;
    private final WorkTarget target = new WorkTarget();
    private CarveGrid.Work work = new CarveGrid.Work(PixelMask.EMPTY, PixelMask.EMPTY, PixelMask.EMPTY, false,
            CarveGrid.Grain.NONE);
    private final Map<UUID, Stroke> strokes = new HashMap<>();

    public CarvingBlockEntity(BlockPos pos, BlockState state) {
        super(Act0.CARVING_ENTITY.get(), pos, state);
    }

    public CarveGrid.Work work() {
        return work;
    }

    /** Client side: the part being cut, in the stock's material, for the renderer to show. */
    @Override
    public ItemStack target() {
        return target.stack();
    }

    public Block display() {
        return display;
    }

    ItemStack source() {
        return source.copy();
    }

    boolean untouched() {
        return work.stock().equals(work.piece().grow(CarveGrid.MARGIN));
    }

    /** Sets up freshly laid stock as the first part its row can be cut into; false when there is none. */
    public boolean lay(ItemStack stock, KnapTable.Stone row) {
        return lay(stock, row, KnapTable.materialOf(row, stock));
    }

    /** As {@link #lay(ItemStack, KnapTable.Stone)}, of a material already read ({@link KnapTable#materialOf}). */
    public boolean lay(ItemStack stock, KnapTable.Stone row, String material) {
        List<KnapTable.Pattern> patterns = carvable(material, row.medium());
        if (patterns.isEmpty()) {
            return false;
        }
        source = stock.copyWithCount(1);
        this.material = material;
        display = row.display();
        medium = row.medium();
        choose(patterns.getFirst());
        return true;
    }

    /**
     * Ponder (#2544): stock laid as a sneak-use lays it, then a knife's beat shows the blank trimmed to its rough
     * outline, as the strokes along the grain leave it.
     */
    @Override
    public boolean pose(ItemStack used) {
        if (source.isEmpty()) {
            return KnapTable.stoneFor(used).filter(s -> s.medium().carved()).map(s -> lay(used, s)).orElse(false);
        }
        if (!used.is(Act0.CARVING_KNIVES)) {
            return false;
        }
        work = new CarveGrid.Work(work.piece(), work.piece().grow(CarveGrid.MARGIN), work.rough(), false, work.grain());
        return true;
    }

    /** Sneak-use: an untouched piece turns to the next part (its blank changes with it). */
    public void cycle(ServerPlayer player) {
        List<KnapTable.Pattern> patterns = carvable(material, medium);
        if (!untouched() || patterns.size() < 2) {
            Cue.no(player, worldPosition, Why.DONE);
            return;
        }
        int at = 0;
        for (int i = 0; i < patterns.size(); i++) {
            if (patterns.get(i).id().equals(pattern)) {
                at = i;
            }
        }
        choose(patterns.get((at + 1) % patterns.size()));
        play(display.defaultBlockState().getSoundType().getStepSound(), 0.4F, 1.4F);
    }

    /** A knife hit at sprite pixel (x, y); true when it cut anything (and so wears the knife). */
    boolean cut(ServerPlayer player, int x, int y) {
        return cut(player, x, y, level.getGameTime());
    }

    /** {@link #cut(ServerPlayer, int, int)} at an explicit game time (tests pick it to make or break a stroke). */
    boolean cut(ServerPlayer player, int x, int y, long now) {
        KnapTable.Pattern chosen = pattern == null ? null : KnapTable.pattern(pattern);
        if (chosen == null) {
            return false;
        }
        Stroke last = strokes.get(player.getUUID());
        CarveGrid.Cut c = last != null && now - last.tick() <= STROKE_GAP
                ? CarveGrid.stroke(work, last.x(), last.y(), x, y)
                : CarveGrid.cut(work, x, y);
        if (chosen.result() == Gunsmith.STOCK.get() && c.outcome() == KnapGrid.Outcome.RUINED) {
            // Stop a long stroke before it splits the stock. A short paring cut can still remove waste
            // against the grain when the next tear would be the third nick.
            strokes.remove(player.getUUID());
            if (work.piece().has(x, y)) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        "exile_tinkers.gun.outline"), true);
                return false;
            }
            c = CarveGrid.pareWaste(work, x, y);
            if (c.outcome() == KnapGrid.Outcome.EMPTY) return false;
        } else {
            strokes.put(player.getUUID(), new Stroke(x, y, now));
        }
        if (c.outcome() == KnapGrid.Outcome.EMPTY) {
            return false;
        }
        work = c.work();
        ServerLevel server = (ServerLevel) level;
        BlockState look = display.defaultBlockState();
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, look);
        int[] cell = PixelFace.toBlock(getBlockState().getValue(CarvingBlock.FACING), x, y);
        double cx = worldPosition.getX() + (cell[0] + 0.5) / PixelMask.SIZE;
        double cz = worldPosition.getZ() + (cell[1] + 0.5) / PixelMask.SIZE;
        double cy = worldPosition.getY() + CarvingBlock.HEIGHT;
        if (c.tore()) {
            play(look.getSoundType().getBreakSound(), 0.6F, 1.9F);   // the grain lets go
        }
        switch (c.outcome()) {
            case RUINED -> {
                play(look.getSoundType().getBreakSound(), 1.0F, 0.6F);
                server.sendParticles(dust, worldPosition.getX() + 0.5, cy, worldPosition.getZ() + 0.5, 30,
                        0.3, 0.05, 0.3, 0.1);
                server.removeBlock(worldPosition, false);
            }
            case DONE -> finish(player, server, chosen, dust, cy);
            default -> {
                play(look.getSoundType().getHitSound(), 0.5F, 1.3F + server.random.nextFloat() * 0.4F);
                server.sendParticles(dust, cx, cy, cz, 3, 0.02, 0.01, 0.02, 0.03);
                sync();
            }
        }
        return true;
    }

    private void finish(ServerPlayer player, ServerLevel server, KnapTable.Pattern chosen, BlockParticleOption dust,
                        double cy) {
        ItemStack part = chosen.make(material);
        play(display.defaultBlockState().getSoundType().getBreakSound(), 0.8F, 1.5F);
        server.sendParticles(dust, worldPosition.getX() + 0.5, cy, worldPosition.getZ() + 0.5, 12, 0.25, 0.03, 0.25,
                0.05);
        server.removeBlock(worldPosition, false);
        if (part.isEmpty()) {
            return;
        }
        if (chosen.plainCount() == 0) {
            GunForms.stamp(part, "carving", chosen.id());
            stamp(player, part);
        }
        if (!player.getInventory().add(part)) {
            player.drop(part, false);
        }
        var trade = chosen.result() == Gunsmith.STOCK.get()
                ? com.cybersicilian.exile.rules.Skill.GUNSMITHING : medium.skill();
        ExileXp.awardFirst(player, trade, XP_PER_CARVING,
                medium.id() + ":" + BuiltInRegistries.ITEM.getKey(chosen.result()));
    }

    /** The part's grade (nicks, whether the grain tore) and its pixels' record, which it shows. */
    private void stamp(ServerPlayer player, ItemStack part) {
        medium.stamp(player, part, material, work.nicks(), !work.tore());
        Carved marks = new Carved(work.piece(), work.missing(), work.rough());
        if (marks.marked()) {
            part.set(Forge.CARVED.get(), marks);
        }
    }

    private static List<KnapTable.Pattern> carvable(String material, Medium medium) {
        return KnapTable.patternsFor(material, medium).stream().filter(KnapTable.Pattern::carved).toList();
    }

    private void choose(KnapTable.Pattern p) {
        pattern = p.id();
        target.set(p.result(), material, p.plainCount());
        work = CarveGrid.Work.lay(p.pixels(), medium.grain());
        sync();
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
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
        writeShared(tag);
        tag.putString("Material", material);
        tag.putString("Medium", medium.id());
        tag.putBoolean("Tore", work.tore());
        if (pattern != null) {
            tag.putString("Pattern", pattern.toString());
        }
        if (!source.isEmpty()) {
            tag.put("Source", source.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        display = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(
                tag.contains("Display") ? tag.getString("Display") : "minecraft:stripped_oak_log"));
        medium = Medium.byId(tag.getString("Medium")).orElse(Medium.WOOD);
        target.read(tag);
        PixelMask piece = mask(tag, "Piece");
        work = new CarveGrid.Work(piece, mask(tag, "Stock"), mask(tag, "Rough"), tag.getBoolean("Tore"),
                medium.grain() ? CarveGrid.grainOf(piece) : CarveGrid.Grain.NONE);
        if (tag.contains("Material")) {
            material = tag.getString("Material");
        }
        if (tag.contains("Pattern")) {
            pattern = ResourceLocation.tryParse(tag.getString("Pattern"));
        }
        if (tag.contains("Source")) {
            source = ItemStack.parse(registries, tag.getCompound("Source")).orElse(ItemStack.EMPTY);
        }
    }

    private static PixelMask mask(CompoundTag tag, String key) {
        long[] w = tag.getLongArray(key);
        return w.length == 4 ? PixelMask.of(List.of(w[0], w[1], w[2], w[3])) : PixelMask.EMPTY;
    }

    private static void put(CompoundTag tag, String key, PixelMask m) {
        tag.putLongArray(key, m.words());
    }

    /** What the client needs to draw the piece. */
    private void writeShared(CompoundTag tag) {
        put(tag, "Piece", work.piece());
        put(tag, "Stock", work.stock());
        put(tag, "Rough", work.rough());
        tag.putString("Display", BuiltInRegistries.BLOCK.getKey(display).toString());
        tag.putString("Medium", medium.id());
        target.write(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeShared(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
