package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.part.Waits;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A fired crucible's contents: the metal melted so far (one fluid, in mB) and a charge of pieces still melting.
 * Over a fire it melts one piece at a time. Picked up, it keeps its metal as item data ({@link Molten}).
 */
public class CrucibleBlockEntity extends BlockEntity implements KeepsState, Tell {
    @Override
    public java.util.Set<String> spilledKeys() { return java.util.Set.of("charge"); }

    /** Four ingots' worth. */
    public static final int CAPACITY = 360;
    /** Hand Crucible (Smithing 5): a charge put in by its holder melts twice as fast (#2421). */
    public static final String HAND_CRUCIBLE = "smithing.hand_crucible";

    @Nullable private ResourceLocation fluid;
    private int amount;
    private boolean dross;

    public boolean dross() { return dross && amount > 0; }

    public boolean skim() {
        if (!dross() || !(level instanceof ServerLevel sl) || !CrucibleBlock.heated(sl, worldPosition)) return false;
        dross = false;
        changed();
        return true;
    }
    private ItemStack charge = ItemStack.EMPTY;
    private int heat = Molten.HOT;
    private boolean frozen;
    private int progress;

    public float liquidShare() { return heat / (float) Molten.HOT; }
    public boolean frozen() { return frozen; }

    private boolean fired() {
        return level != null && CrucibleBlock.heated(level, worldPosition);
    }
    // A remote client has no server recipe table. Only the current piece's duration travels with the pot.
    private int syncedDuration;
    /** The charge was put in by a smith with Hand Crucible: it melts twice as fast. */
    private boolean quick;

    public CrucibleBlockEntity(BlockPos pos, BlockState state) {
        super(PotteryRegistry.CRUCIBLE_BE.get(), pos, state);
    }

    @Nullable public ResourceLocation fluid() { return fluid; }

    public int amount() { return amount; }

    public ItemStack charge() { return charge; }

    private int duration() {
        if (charge.isEmpty()) return 0;
        if (level != null && level.isClientSide()) return syncedDuration;
        PotteryTables.Melting m = PotteryTables.melting(charge);
        return m == null ? 0 : m.ticks();
    }

    /** How far the piece melting now has gone, 0 to 1 (its renderer shrinks it into the melt). */
    public float meltShare() {
        int ticks = duration();
        return ticks <= 0 ? 0f : Math.min(1f, progress / (float) ticks);
    }

    /** Ticks over a fire until the piece melting now is gone. */
    public int meltLeft() {
        int left = Math.max(0, duration() - progress);
        return quick ? (left + 1) / 2 : left;
    }

    @Nullable public Molten molten() { return fluid == null || amount <= 0 ? null : new Molten(fluid, amount, heat, frozen); }

    /** Puts as many of the held pieces in as the crucible has room for, once they melt. */
    public void addCharge(ServerPlayer player, ItemStack stack) {
        PotteryTables.Melting m = PotteryTables.melting(stack);
        if (m == null) return;
        if (fluid != null && !fluid.equals(m.fluid())) {
            Cue.no(player, worldPosition, Why.FULL);   // one metal at a time: the molten one in it shows through the top
            return;
        }
        if (!charge.isEmpty() && !ItemStack.isSameItemSameComponents(charge, stack)) {
            Cue.want(player, worldPosition, charge);   // only more of what is already melting
            return;
        }
        int room = (CAPACITY - amount) / m.amount() - charge.getCount();
        int n = Math.min(room, stack.getCount());
        if (n <= 0) {
            Cue.glance(player, worldPosition, Cue.Gauge.FILL, 1.0, charge);
            return;
        }
        if (charge.isEmpty()) charge = stack.copyWithCount(n);
        else charge.grow(n);
        quick = ExileSkills.has(player, HAND_CRUCIBLE);
        if (!player.getAbilities().instabuild) stack.shrink(n);
        if (level != null) level.playSound(null, worldPosition, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.5f, 1.5f);
        changed();
    }

    /**
     * The crucible's next step, for its tell and the process card's strip (#2627): no fire under it, the brass mark at
     * the spot below; molten metal with nothing left melting, lift it by a side or ear; room left, add metal
     * (more of what is melting, or a first piece). Nothing while it is full and melting.
     */
    @Override
    public @Nullable com.cybersicilian.exile_core.work.Step next() {
        if (level == null) return null;
        if (amount > 0 && frozen && fired()) return null;
        if (amount > 0 && !frozen && charge.isEmpty())
            return new com.cybersicilian.exile_core.work.Step.Stroke("lift", ItemStack::isEmpty, java.util.List.of());
        if (!CrucibleBlock.heated(level, worldPosition))
            return new com.cybersicilian.exile_core.work.Step.Blocked(java.util.List.of(worldPosition.below()));
        PotteryTables.Melting m = charge.isEmpty() ? null : PotteryTables.melting(charge);
        int room = m == null ? CAPACITY - amount : (CAPACITY - amount) / m.amount() - charge.getCount();
        if (room <= 0) return null;
        ItemStack ghost = charge.isEmpty() ? new ItemStack(net.minecraft.world.item.Items.RAW_COPPER) : charge.copyWithCount(1);
        PotteryTables.Melting first = m == null ? PotteryTables.melting(ghost) : null;   // the room in pieces, a haul (#2818)
        int pieces = m != null ? room : first == null ? 1 : room / first.amount();
        return com.cybersicilian.exile_core.work.Step.Load.batchOf("charge",
                s -> PotteryTables.melting(s) != null && (charge.isEmpty() || ItemStack.isSameItemSameComponents(charge, s)),
                pieces, ghost).oneKind();   // one metal a melt (#2827)
    }

    /** The sneak-look slip (layer 4): molten metal against room, and pieces still melting. */
    @Override
    public java.util.List<Tell.Figure> figures() {
        java.util.List<Tell.Figure> out = new java.util.ArrayList<>();
        out.add(Tell.Figure.of(Tell.Figure.COUNT, net.minecraft.world.item.Items.BUCKET, amount + "/" + CAPACITY + " mB"));
        if (!charge.isEmpty()) out.add(new Tell.Figure(Tell.Figure.COUNT, charge.copyWithCount(1), Component.literal("\u00d7" + charge.getCount())));
        Tell.Dial thermal = thermalDial();
        if (thermal != null) {
            String phase = heat == 0 && !fired() ? "solid" : fired() ? "remelting" : "cooling";
            out.add(new Tell.Figure(Tell.Figure.TIME, thermal.holds().getFirst(),
                    Component.translatable("exile_core.pottery.crucible." + phase, (int) (100 * thermal.share()))));
        } else if (!charge.isEmpty()) out.add(Tell.Figure.of(Tell.Figure.TIME, net.minecraft.world.item.Items.CLOCK,
                (int) (100 * meltShare()) + "%"));
        return out;
    }

    /** Read at rest, while a player looks (cue/Tell, docs/diegetic-tells.md layer 2). */
    @Override
    public @Nullable Tell.Dial dial() {
        return amount <= 0 && charge.isEmpty() ? null : reading();
    }

    private @Nullable Tell.Dial thermalDial() {
        if (amount <= 0) return null;
        if (!fired()) return Tell.Dial.of(Cue.Gauge.PROGRESS, (Molten.HOT - heat) / (double) Molten.HOT,
                new ItemStack(net.minecraft.world.item.Items.SNOWBALL));
        if (heat < Molten.HOT) return Tell.Dial.of(Cue.Gauge.HEAT, liquidShare(),
                new ItemStack(net.minecraft.world.item.Items.BLAZE_POWDER));
        return null;
    }

    private Tell.Dial reading() {
        Tell.Dial thermal = thermalDial();
        if (thermal != null) return thermal;
        return charge.isEmpty() ? Tell.Dial.of(Cue.Gauge.FILL, amount / (double) CAPACITY)
                : Tell.Dial.of(Cue.Gauge.PROGRESS, meltShare(), charge);
    }

    public void status(ServerPlayer player) {
        Tell.Dial dial = reading();
        boolean hot = level != null && CrucibleBlock.heated(level, worldPosition);
        Cue.glance(player, worldPosition, dial.gauge(), dial.share(), dial.holds().toArray(ItemStack[]::new));
        if (!hot) Cue.mark(player, worldPosition.below());
    }

    /** Takes the unmelted pieces back out (picking the crucible up hands them over). */
    public ItemStack takeCharge() {
        ItemStack out = charge;
        charge = ItemStack.EMPTY;
        progress = 0;
        changed();
        return out;
    }

    void setMolten(@Nullable Molten m) {
        fluid = m == null ? null : m.fluid();
        amount = m == null ? 0 : m.amount();
        heat = m == null ? Molten.HOT : m.heat();
        frozen = m != null && m.frozen();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CrucibleBlockEntity c) {
        if (level.getGameTime() % 5 != 0 || (c.amount == 0 && c.charge.isEmpty())) return;
        boolean fired = CrucibleBlock.heated(level, pos);
        if (c.amount > 0 && (fired ? c.heat < Molten.HOT : c.heat > 0)) {
            Molten metal = c.molten();
            if (metal == null) return;
            c.setMolten(metal.advance(fired, 5));
            c.changed();
            return;
        }
        if (!fired || c.charge.isEmpty()) return;
        PotteryTables.Melting m = PotteryTables.melting(c.charge);
        if (m == null) return;
        c.progress += c.quick ? 10 : 5;
        if (c.progress < m.ticks()) return;
        if ((c.fluid != null && !c.fluid.equals(m.fluid())) || c.amount + m.amount() > CAPACITY) return;
        c.progress = 0;
        c.fluid = m.fluid();
        c.amount += m.amount();
        c.dross = true;
        c.charge.shrink(1);
        if (c.charge.isEmpty()) {
            c.charge = ItemStack.EMPTY;
            c.quick = false;
        }
        level.playSound(null, pos, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.5f, 1.2f);
        c.changed();
    }

    /** Smithing XP for a pour (casting trains Smithing, Materials tab). */
    static void pourXp(ServerPlayer player, int mb) {
        ExileXp.award(player, Skill.SMITHING, 1.0 + mb / 45.0);
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // --- item data: the metal goes with the crucible when it is picked up or broken -------------------------

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        setMolten(input.get(PotteryRegistry.MOLTEN.get()));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        Molten m = molten();
        if (m != null) builder.set(PotteryRegistry.MOLTEN.get(), m);
    }

    // --- saving ----------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (fluid != null && amount > 0) {
            tag.putString("fluid", fluid.toString());
            tag.putInt("amount", amount);
            tag.putBoolean("dross", dross);
            tag.putInt("heat", heat);
            tag.putBoolean("frozen", frozen);
        }
        if (!charge.isEmpty()) tag.put("charge", charge.save(registries));
        tag.putInt("progress", progress);
        tag.putBoolean("quick", quick);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fluid = tag.contains("fluid") ? ResourceLocation.tryParse(tag.getString("fluid")) : null;
        amount = tag.getInt("amount");
        heat = tag.contains("heat") ? Math.clamp(tag.getInt("heat"), 0, Molten.HOT) : Molten.HOT;
        frozen = heat == 0 || (heat < Molten.HOT && tag.getBoolean("frozen"));
        dross = tag.getBoolean("dross");
        charge = tag.contains("charge") ? ItemStack.parseOptional(registries, tag.getCompound("charge")) : ItemStack.EMPTY;
        progress = tag.getInt("progress");
        quick = tag.getBoolean("quick");
        syncedDuration = tag.getInt("melt_ticks");
        Waits.heard(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        if (!charge.isEmpty()) tag.putInt("melt_ticks", duration());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
