package com.cybersicilian.exile_tinkers.lapidary;

import com.cybersicilian.exile.rules.SkillGains;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.gemcutting.LapGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_tinkers.forge.PixelFace;
import com.cybersicilian.exile_tinkers.forge.Smith;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * What lies on the lapidary wheel (#683): a stone being cut ({@link LapGrid.Work}), a parcel still short of a stone,
 * or a cut gem being raised a purity with the materials laid beside it. The rule is {@link LapGrid}; the costs and
 * cut styles are {@link LapTable}'s data. The client gets the stone, the work and what lies beside it to draw.
 *
 * <ul>
 *   <li><b>Cut:</b> a rough stone is laid with the pattern its purity and mineral give; each grind takes the aimed
 *       cell; the last waste cell pops the gem off cut, with a {@link GemCut}.</li>
 *   <li><b>Parcel:</b> a mineral's bulk item, specimen or block gathers on the lap; at its count it becomes a rough
 *       stone at the mineral's lowest purity, laid to cut.</li>
 *   <li><b>Raise:</b> a cut gem, then a second cut gem of its kind and purity, gem dust and the rarity material
 *       ({@link LapTable.Upgrade}); with all of it down the next purity's pattern is laid over the gem.</li>
 * </ul>
 */
@KeepsState.Exempt("A worksite: the stone and materials on the lap spill when the wheel is broken.")
public class LapidaryWheelBlockEntity extends BlockEntity {
    /** Gemcutting XP for a cut gem, times its purity's rank (1..6) and raised by its grade; first of each kind x5. */
    static final double XP_PER_CUT = 6.0;

    private ItemStack stone = ItemStack.EMPTY;
    @Nullable
    private LapGrid.Work work;
    /** True when {@link #stone} is a cut gem being raised, not a rough stone being cut. */
    private boolean raising;
    private ItemStack second = ItemStack.EMPTY;
    private int dust;
    private int material;
    /** A parcel short of its count: the item, with how many lie on the lap. */
    private ItemStack parcel = ItemStack.EMPTY;

    public LapidaryWheelBlockEntity(BlockPos pos, BlockState state) {
        super(Lapidary.WHEEL_ENTITY.get(), pos, state);
    }

    /** The stone or gem on the lap; empty when there is none. */
    public ItemStack stone() {
        return stone;
    }

    /** The cut under way; null with nothing laid to cut. */
    @Nullable
    public LapGrid.Work work() {
        return work;
    }

    public boolean raising() {
        return raising;
    }

    /** What lies beside the stone: a parcel short of its count, or a raise's materials so far. */
    public List<ItemStack> beside() {
        List<ItemStack> out = new ArrayList<>();
        if (!parcel.isEmpty()) {
            out.add(parcel.copy());
        }
        if (!second.isEmpty()) {
            out.add(second.copy());
        }
        if (dust > 0) {
            out.add(Lapidary.dust(dust));
        }
        if (material > 0) {
            cost().ifPresent(c -> out.add(new ItemStack(c.material(), material)));
        }
        out.removeIf(ItemStack::isEmpty);
        return out;
    }

    /** Everything on the lap, as it comes back off: a part-cut rough stone keeps its work on it. */
    List<ItemStack> contents() {
        List<ItemStack> out = beside();
        if (!stone.isEmpty()) {
            ItemStack s = stone.copy();
            if (!raising && work != null && LapWork.touched(work)) {
                s.set(Lapidary.WORK.get(), work);
            }
            out.addFirst(s);
        }
        return out;
    }

    /**
     * Use with {@code held}: sets it on the lap when the lap takes it. False when it is nothing the lap wants now, so
     * the use grinds instead.
     */
    boolean set(ServerPlayer player, ItemStack held) {
        if (stone.isEmpty()) {
            return Lapidary.isGem(held) ? setGem(player, held) : setParcel(player, held);
        }
        return raising && work == null && addToRaise(player, held);
    }

    private boolean setGem(ServerPlayer player, ItemStack held) {
        Optional<LapGrid.Purity> purity = Lapidary.purity(held);
        Optional<String> gem = Lapidary.gemId(held);
        if (purity.isEmpty() || gem.isEmpty()) {
            return false;
        }
        if (!parcel.isEmpty()) {
            Cue.no(player, worldPosition, Why.BUSY);
            return true;
        }
        LapGrid.Style style = LapTable.style(gem.get());
        if (GemCut.is(held)) {
            if (LapTable.upgrade(purity.get()).isEmpty()) {
                Cue.no(player, worldPosition, Why.DONE);   // perfect: nothing above it
                return true;
            }
            if (unskilled(player, LapGrid.Cut.of(purity.get().higher(), style))) {
                return true;
            }
            stone = held.split(1);
            raising = true;
            work = null;
            placed();
            wantRest(player);
            return true;
        }
        LapGrid.Work laid = held.get(Lapidary.WORK.get());
        if (laid == null) {
            laid = LapGrid.Work.lay(purity.get(), style);
        }
        if (unskilled(player, laid.cut())) {
            return true;
        }
        stone = held.split(1);
        stone.remove(Lapidary.WORK.get());
        raising = false;
        work = laid;
        placed();
        return true;
    }

    private boolean setParcel(ServerPlayer player, ItemStack held) {
        Optional<LapTable.Parcel> row = LapTable.parcel(held);
        if (row.isEmpty()) {
            return false;
        }
        LapTable.Parcel p = row.get();
        if (!parcel.isEmpty() && !ItemStack.isSameItem(parcel, held)) {
            Cue.no(player, worldPosition, Why.BUSY);
            return true;
        }
        LapGrid.Style style = LapTable.style(p.gem());
        if (unskilled(player, LapGrid.Cut.of(p.purity(), style))) {
            return true;
        }
        ItemStack rough = Lapidary.rough(p.gem(), p.purity());
        if (rough.isEmpty()) {
            Cue.no(player, worldPosition, Why.WRONG_TOOL);   // no such gem in this game
            return true;
        }
        int have = parcel.getCount();
        int take = Math.min(p.count() - have, held.getCount());
        parcel = held.copyWithCount(have + take);
        held.shrink(take);
        if (parcel.getCount() >= p.count()) {
            parcel = ItemStack.EMPTY;
            stone = rough;
            raising = false;
            work = LapGrid.Work.lay(p.purity(), style);
        }
        placed();
        return true;
    }

    private boolean addToRaise(ServerPlayer player, ItemStack held) {
        LapTable.Upgrade c = cost().orElse(null);
        if (c == null) {
            return false;
        }
        if (Lapidary.isGem(held)) {
            boolean twin = GemCut.is(held) && second.isEmpty()
                    && Lapidary.gemId(held).equals(Lapidary.gemId(stone))
                    && Lapidary.purity(held).equals(Lapidary.purity(stone));
            if (!twin) {
                Cue.no(player, worldPosition, Why.WRONG_TOOL);   // a cut gem of the same kind and purity
                return true;
            }
            second = held.split(1);
        } else if (held.is(Lapidary.dustItem()) && dust < c.dust()) {
            int take = Math.min(c.dust() - dust, held.getCount());
            dust += take;
            held.shrink(take);
        } else if (held.is(c.material()) && material < c.count()) {
            int take = Math.min(c.count() - material, held.getCount());
            material += take;
            held.shrink(take);
        } else {
            return false;
        }
        if (!second.isEmpty() && dust >= c.dust() && material >= c.count()) {
            LapGrid.Purity from = Lapidary.purity(stone).orElse(LapGrid.Purity.CRACKED);
            work = LapGrid.Work.lay(from.higher(), LapTable.style(Lapidary.gemId(stone).orElse("")));
        }
        placed();
        return true;
    }

    /** What raising the gem on the lap costs; empty with no gem being raised. */
    private Optional<LapTable.Upgrade> cost() {
        return raising ? Lapidary.purity(stone).flatMap(LapTable::upgrade) : Optional.empty();
    }

    /** Shows what a raise still lacks. */
    private void wantRest(ServerPlayer player) {
        cost().ifPresent(c -> {
            List<ItemStack> lacks = new ArrayList<>();
            if (second.isEmpty()) {
                lacks.add(stone.copy());
            }
            if (dust < c.dust()) {
                lacks.add(Lapidary.dust(c.dust() - dust));
            }
            if (material < c.count()) {
                lacks.add(new ItemStack(c.material(), c.count() - material));
            }
            lacks.removeIf(ItemStack::isEmpty);
            if (!lacks.isEmpty()) {
                Cue.want(player, lacks, worldPosition);
            }
        });
    }

    /** The step, rose and brilliant patterns need Gemcutting {@link LapGrid#SKILLED_LEVEL}; says so and refuses. */
    private boolean unskilled(ServerPlayer player, LapGrid.Cut cut) {
        if (ExileSkills.level(player, Skill.GEMCUTTING) >= cut.level()) {
            return false;
        }
        Cue.no(player, worldPosition, Why.UNSKILLED);
        return true;
    }

    /** One grind at sprite pixel (x, y); true when a cell came off. */
    boolean grind(ServerPlayer player, int x, int y) {
        if (work == null) {
            if (raising) {
                wantRest(player);
            } else {
                Cue.no(player, worldPosition, Why.EMPTY);
            }
            return false;
        }
        if (work.cut() == LapGrid.Cut.DRILLED) {   // drilled, not cut: any use bores the one hole
            int[] hole = first(work.left());
            x = hole[0];
            y = hole[1];
        }
        LapGrid.Grind g = LapGrid.grind(work, x, y);
        ServerLevel server = (ServerLevel) level;
        switch (g.outcome()) {
            case EMPTY -> {
                return false;
            }
            case RUINED -> shatter(server, 1 + work.purity().ordinal());
            case DONE -> {
                work = g.work();
                finish(player, server);
            }
            default -> {
                work = g.work();
                int[] cell = PixelFace.toBlock(getBlockState().getValue(LapidaryWheelBlock.FACING), x, y);
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState()),
                        worldPosition.getX() + (cell[0] + 0.5) / PixelMask.SIZE,
                        worldPosition.getY() + LapidaryWheelBlock.HEIGHT + 0.05,
                        worldPosition.getZ() + (cell[1] + 0.5) / PixelMask.SIZE, 3, 0.02, 0.01, 0.02, 0.03);
                if (g.lost()) {
                    play(SoundEvents.AMETHYST_BLOCK_BREAK, 0.7F, 1.8F);   // past the line: the gem loses the cell
                } else {
                    play(SoundEvents.GRINDSTONE_USE, 0.25F, 1.5F + server.random.nextFloat() * 0.3F);
                }
                sync();
            }
        }
        return true;
    }

    private static int[] first(PixelMask m) {
        for (int y = 0; y < PixelMask.SIZE; y++) {
            for (int x = 0; x < PixelMask.SIZE; x++) {
                if (m.has(x, y)) {
                    return new int[]{x, y};
                }
            }
        }
        return new int[]{0, 0};
    }

    /** The stone (and anything laid to raise it) is gem dust. */
    private void shatter(ServerLevel server, int dustOut) {
        play(SoundEvents.GLASS_BREAK, 1.0F, 0.7F);
        ItemStack out = Lapidary.dust(dustOut);
        clear();
        if (!out.isEmpty()) {
            Block.popResource(server, worldPosition.above(), out);
        }
    }

    private void finish(ServerPlayer player, ServerLevel server) {
        LapGrid.Work done = work;
        boolean masterwork = done.lost().isEmpty()
                && ExileSkills.level(player, Skill.GEMCUTTING) >= Smith.MASTERWORK_LEVEL
                && player.getRandom().nextDouble() < Smith.MASTERWORK_CHANCE;
        Optional<LapGrid.Finish> f = LapGrid.finish(done, masterwork);
        if (f.isEmpty()) {   // a cracked stone cut smaller is nothing
            shatter(server, 1);
            return;
        }
        String id = Lapidary.gemId(stone).orElse("");
        LapGrid.Cut cut = f.get().dropped() ? LapGrid.Cut.of(f.get().purity(), LapTable.style(id)) : done.cut();
        ItemStack gem = Lapidary.atPurity(stone, f.get().purity());
        gem.remove(Lapidary.WORK.get());
        ForgeQuality grade = f.get().grade();
        if (!masterwork) grade = ForgeQuality.values()[SkillGains.raised(grade.ordinal(),
                Math.floor(ExileSkills.bonus(player, "gemcutting.quality")), ForgeQuality.SUPERIOR.ordinal())];
        gem.set(Lapidary.CUT.get(), new GemCut(cut, grade, done.lost(), Characters.name(player)));
        // Refund only dust actually laid for a successful raise, never on lift or shatter.
        if (dust > 0) {
            double saved = ExileSkills.bonus(player, "gemcutting.dust");
            int back = saved <= 0 ? 0 : Math.min(dust, SkillGains.whole(dust * saved, player.getRandom().nextDouble()));
            if (back > 0) {
                ItemStack refund = Lapidary.dust(back);
                if (!player.getInventory().add(refund)) player.drop(refund, false);
            }
        }
        clear();
        play(SoundEvents.AMETHYST_CLUSTER_BREAK, 0.9F, 1.3F);
        Cue.made(server, worldPosition, List.of(gem.copy()));
        if (!player.getInventory().add(gem)) {
            player.drop(gem, false);
        }
        double xp = XP_PER_CUT * (1 + f.get().purity().ordinal()) * (1.0 + 0.25 * grade.ordinal());
        ExileXp.awardFirst(player, Skill.GEMCUTTING, xp, "lapidary:" + id + ":" + f.get().purity().id());
    }

    /** Sneak-use with an empty hand: everything on the lap comes back off; a part-cut stone keeps its work. */
    void lift(ServerPlayer player) {
        List<ItemStack> all = contents();
        if (all.isEmpty()) {
            Cue.no(player, worldPosition, Why.EMPTY);
            return;
        }
        clear();
        for (ItemStack s : all) {
            if (!player.getInventory().add(s)) {
                player.drop(s, false);
            }
        }
        play(SoundEvents.ITEM_FRAME_REMOVE_ITEM, 0.6F, 1.2F);
    }

    private void clear() {
        stone = ItemStack.EMPTY;
        second = ItemStack.EMPTY;
        parcel = ItemStack.EMPTY;
        work = null;
        raising = false;
        dust = 0;
        material = 0;
        sync();
    }

    private void placed() {
        play(SoundEvents.AMETHYST_BLOCK_PLACE, 0.6F, 1.1F);
        sync();
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        if (level != null) {
            level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
        }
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
        if (!stone.isEmpty()) {
            tag.put("Stone", stone.save(registries));
        }
        if (!second.isEmpty()) {
            tag.put("Second", second.save(registries));
        }
        if (!parcel.isEmpty()) {
            tag.put("Parcel", parcel.save(registries));
        }
        tag.putBoolean("Raising", raising);
        tag.putInt("Dust", dust);
        tag.putInt("Material", material);
        if (work != null) {
            LapWork.CODEC.encodeStart(NbtOps.INSTANCE, work).result().ifPresent(t -> tag.put("Work", t));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stone = stack(tag, "Stone", registries);
        second = stack(tag, "Second", registries);
        parcel = stack(tag, "Parcel", registries);
        raising = tag.getBoolean("Raising");
        dust = tag.getInt("Dust");
        material = tag.getInt("Material");
        work = tag.contains("Work") ? LapWork.CODEC.parse(NbtOps.INSTANCE, tag.get("Work")).result().orElse(null) : null;
    }

    private static ItemStack stack(CompoundTag tag, String key, HolderLookup.Provider registries) {
        return tag.contains(key) ? ItemStack.parse(registries, tag.getCompound(key)).orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY;
    }

    /** The whole of it: the client draws the stone, its work and what lies beside it. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
