package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.part.Waits;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.work.Step;
import java.util.List;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.skills.ExileSkills;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A clay mould on the ground: empty, filling, full of cooling metal, or holding a cold casting. The casting (a Tinkers
 * part, or an ingot) is fixed when the metal goes in, so a reload can't change it. Freeing the casting breaks the mould unless the pour used a wax lining.
 *
 * <p>A pour is not instant (Ian, 2026-12-07: "Molds should also show their fill progress like tinkers casts"): the
 * metal runs in over {@link #fillTicks}, about a tick per 6 mB, rising in the cavity from its deepest part, and the
 * mould starts cooling only once it is full. The fill is reckoned from the game time of the pour, so the client draws
 * it smoothly without a packet a tick.
 */
@KeepsState.Exempt("A one-use mould; breaking it returns the empty mould or the cooled cast.")
public class MouldBlockEntity extends BlockEntity implements Tell {
    /** Twin Cast (Smithing 40, #2421): one pour of twice the metal casts two parts at once. */
    public static final String TWIN_CAST = "smithing.twin_cast";

    @Nullable private ResourceLocation fluid;
    private ItemStack cast = ItemStack.EMPTY;
    /** Record the actual metal paid at pour time. Never infer credit from the latest recipe on reload. */
    private int pouredAmount;
    private boolean waxed;
    private int coolLeft;
    private int coolTotal;
    /** Game time of the pour, and how long the metal takes to run in. */
    private long pouredAt;
    private int fillTicks;
    /** Set when the casting has been freed, so removing the block drops nothing more. */
    boolean broken;

    public MouldBlockEntity(BlockPos pos, BlockState state) {
        super(PotteryRegistry.MOULD_BE.get(), pos, state);
    }

    @Nullable public ResourceLocation fluid() { return fluid; }

    public ItemStack cast() { return cast; }

    public boolean empty() { return cast.isEmpty(); }

    public boolean hot() { return !cast.isEmpty() && coolLeft > 0; }

    /** How full the cavity is while the metal runs in, 0 to 1; 1 once poured (or when nothing was). */
    public float fill(float partialTick) {
        if (level == null || fillTicks <= 0 || cast.isEmpty()) return 1f;
        return Math.max(0f, Math.min(1f, (level.getGameTime() - pouredAt + partialTick) / fillTicks));
    }

    /** The metal is still running in. */
    public boolean filling() { return fill(0f) < 1f; }

    public int coolLeft() { return coolLeft; }

    private int remaining() {
        return coolLeft + (level == null ? 0 : (int) Math.max(0, pouredAt + fillTicks - level.getGameTime()));
    }

    /** 1 just poured, 0 cold. */
    public float heat() { return coolTotal <= 0 ? 0f : (float) coolLeft / coolTotal; }

    /** Read at rest while a player looks (cue/Tell, #2541): the cooling dial with the casting in its face. */
    @Override
    public @Nullable Tell.Dial dial() {
        if (filling()) return Tell.Dial.of(Cue.Gauge.FILL, fill(0f), cast);
        return hot() ? Tell.Dial.of(Cue.Gauge.HEAT, heat(), cast) : null;
    }

    /** Empty: pour metal in from a crucible. Hot: wait for it to cool. Cold: break it open and take the casting. */
    @Override
    public @Nullable Step next() {
        if (hot()) return new Step.Wait(remaining());
        if (!empty()) return new Step.Take(cast.copy());
        if (PotteryTables.anyCasting(getBlockState().getBlock().asItem()) == null) return null;
        return Step.Load.of("metal", this::accepts, new ItemStack(PotteryRegistry.CRUCIBLE.get()));
    }

    boolean accepts(ItemStack stack) {
        Molten m = stack.get(PotteryRegistry.MOLTEN.get());
        if (!empty() || m == null || m.frozen() || !(stack.getItem() instanceof CrucibleItem)) return false;
        PotteryTables.Casting c = PotteryTables.casting(getBlockState().getBlock().asItem(), m.fluid());
        return c != null && m.amount() >= c.amount() && !c.result().make().isEmpty();
    }

    @Override
    public List<Tell.Figure> figures() {
        return hot() ? List.of(Tell.Figure.of(Tell.Figure.TIME, Items.CLOCK, Tell.Figure.time(remaining()))) : List.of();
    }

    /** Pours from a crucible stack held in hand; returns true when metal went in. */
    public boolean pour(ServerPlayer player, ItemStack crucible) {
        Molten m = crucible.get(PotteryRegistry.MOLTEN.get());
        if (m == null || m.amount() <= 0) return false;
        if (m.frozen()) {
            Cue.no(player, worldPosition, Why.HEAT);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "exile_core.pottery.crucible.remelt"), true);
            return true;
        }
        if (!empty()) {
            if (hot()) showWait(player);
            else Cue.no(player, worldPosition, Why.FULL);
            return true;
        }
        PotteryTables.Casting c = PotteryTables.casting(getBlockState().getBlock().asItem(), m.fluid());
        if (c == null) {
            Cue.no(player, worldPosition, Why.WRONG_TOOL);
            return true;
        }
        if (m.amount() < c.amount()) {
            Cue.no(player, worldPosition, Why.EMPTY);   // the dial shows how short the crucible is
            Cue.glance(player, worldPosition, Cue.Gauge.FILL, m.amount() / (double) c.amount(), crucible);
            return true;
        }
        ItemStack result = c.result().make();
        if (result.isEmpty()) {
            Cue.no(player, worldPosition, Why.WRONG_TOOL);
            return true;
        }
        int pours = twin(player, result, m.amount(), c.amount()) ? 2 : 1;
        result.setCount(result.getCount() * pours);
        int spent = c.amount() * pours;
        int left = m.amount() - spent;
        if (left > 0) crucible.set(PotteryRegistry.MOLTEN.get(), m.portion(left));
        else crucible.remove(PotteryRegistry.MOLTEN.get());
        fluid = m.fluid();
        pouredAmount = spent;
        var wax = player.getOffhandItem();
        waxed = wax.is(Items.HONEYCOMB) && ExileSkills.has(player,
                com.cybersicilian.exile_core.skills.SmithingMakePerks.LOST_WAX);
        if (waxed) {
            Beats.beat(player, WorkBeat.CLAMP, "smithy");
            wax.consume(1, player);
        } else {
            Beats.beat(player, WorkBeat.POUR, "smithy");
        }
        cast = result;
        coolTotal = Math.max(1, c.coolTicks());
        coolLeft = coolTotal;
        fillTicks = Math.max(10, Math.min(60, spent / 6));
        pouredAt = level == null ? 0 : level.getGameTime();
        CrucibleBlockEntity.pourXp(player, spent);
        if (level != null) level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.BLOCKS, 0.8f, 1.2f);
        changed();
        return true;
    }

    /**
     * Twin Cast: the pourer holds the perk, the crucible carries at least twice the mould's metal, and two of the
     * casting fit one stack. The mould is then filled twice over and gives two castings from one pour and one cooling.
     */
    static boolean twin(ServerPlayer player, ItemStack result, int carried, int needed) {
        return carried >= 2 * needed && result.getCount() * 2 <= result.getMaxStackSize()
                && ExileSkills.has(player, TWIN_CAST);
    }

    private void showWait(ServerPlayer player) {
        if (filling()) Cue.glance(player, worldPosition, Cue.Gauge.FILL, fill(0f), cast);
        else Cue.glance(player, worldPosition, Cue.Gauge.HEAT, heat(), cast);
    }

    /** Exchange a cold, unopened casting for its original melt. A partial refund would destroy the remainder. */
    public boolean reclaim(ItemStack receiver) {
        if (empty() || hot() || filling() || broken || fluid == null || pouredAmount <= 0 || level == null
                || level.isClientSide() || !(receiver.getItem() instanceof CrucibleItem) || receiver.getCount() != 1)
            return false;
        var old = receiver.get(PotteryRegistry.MOLTEN.get());
        if (old != null && (old.frozen() || !old.fluid().equals(fluid))) return false;
        int held = old == null ? 0 : old.amount();
        if (held < 0 || pouredAmount > CrucibleBlockEntity.CAPACITY - held) return false;
        receiver.set(PotteryRegistry.MOLTEN.get(), old == null ? new Molten(fluid, pouredAmount) : old.portion(held + pouredAmount));
        release();
        return true;
    }

    private void release() {
        cast = ItemStack.EMPTY;
        fluid = null;
        pouredAmount = fillTicks = coolLeft = coolTotal = 0;
        if (waxed) {
            waxed = false;
            changed();
        } else {
            broken = true;
            if (level != null) {
                level.playSound(null, worldPosition, SoundEvents.DECORATED_POT_SHATTER, SoundSource.BLOCKS, 0.8f, 1.1f);
                level.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    /** An empty hand frees the cold casting and spends its lining or the mould itself. */
    public void open(ServerPlayer player) {
        if (empty()) {
            // nothing poured yet: a ghost of a crucible asks for metal (or a plain knock if nothing casts here)
            PotteryTables.Casting any = PotteryTables.anyCasting(getBlockState().getBlock().asItem());
            if (any == null) Cue.no(player, worldPosition, Why.WRONG_TOOL);
            else Cue.want(player, worldPosition, new ItemStack(PotteryRegistry.CRUCIBLE.get()));
            return;
        }
        if (hot()) {
            // still glowing: the heat dial runs down as it cools, and it hisses at your hand
            if (level != null) level.playSound(null, worldPosition, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.3f, 1.8f);
            showWait(player);
            return;
        }
        ItemStack out = cast;
        release();
        com.cybersicilian.exile_core.hints.ExileHints.acquiredHint(player, out);
        if (!player.getInventory().add(out)) player.drop(out, false);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MouldBlockEntity m) {
        if (m.coolLeft <= 0 || m.filling()) return;   // cooling starts once the metal has all run in
        m.coolLeft--;
        if (m.coolLeft == 0) {
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4f, 1.6f);
            m.changed();
        } else if (m.coolLeft % 20 == 0) {
            m.changed();
        }
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (fluid != null) tag.putString("fluid", fluid.toString());
        if (!cast.isEmpty()) tag.put("cast", cast.save(registries));
        tag.putInt("poured_amount", pouredAmount);
        tag.putBoolean("waxed", waxed);
        tag.putInt("cool_left", coolLeft);
        tag.putInt("cool_total", coolTotal);
        tag.putLong("poured_at", pouredAt);
        tag.putInt("fill_ticks", fillTicks);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fluid = tag.contains("fluid") ? ResourceLocation.tryParse(tag.getString("fluid")) : null;
        cast = tag.contains("cast") ? ItemStack.parseOptional(registries, tag.getCompound("cast")) : ItemStack.EMPTY;
        pouredAmount = tag.getInt("poured_amount");
        waxed = tag.getBoolean("waxed");
        coolLeft = tag.getInt("cool_left");
        coolTotal = tag.getInt("cool_total");
        pouredAt = tag.getLong("poured_at");
        fillTicks = tag.getInt("fill_ticks");
        Waits.heard(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
