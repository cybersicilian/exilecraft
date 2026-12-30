package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.PanelSignals;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Quantity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.google.gson.JsonObject;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A single operation per frame. The hand and the feed share one interlock, recovery clock
 * and record. Feeding a machine never manufactures a player, a dose or advancement credit.
 */
record HandProcess(Item input, int cost, Result result, int recovery) implements StockMachine {
    static final String MARKER = "hand_process";
    static final String WORKED = "exile_core:worked_frame";
    private static final String READY = "stroke_ready", PERIOD = "stroke_period";
    private static final String KEY = "exile_core.hand_process.";

    sealed interface Result permits Product, Treatment {
        boolean deliver(Player player);
        Component label();
        ItemStack display();
    }

    record Product(Item item, int count) implements Result {
        @Override public ItemStack display() { return new ItemStack(item, count); }
        @Override public Component label() { return Component.translatable(KEY + "amount", count, display().getHoverName()); }
        @Override public boolean deliver(Player player) {
            ItemStack made = display();
            player.getInventory().add(made);
            if (!made.isEmpty()) player.drop(made, false);
            return true;
        }
    }

    record Treatment(Holder<MobEffect> effect, int seconds) implements Result {
        @Override public ItemStack display() { return ItemStack.EMPTY; }
        @Override public Component label() {
            return Component.translatable(KEY + "effect", effect.value().getDisplayName(), seconds);
        }
        @Override public boolean deliver(Player player) {
            MobEffectInstance current = player.getEffect(effect);
            // Never spend a reagent on a weaker or redundant dose.
            if (current != null && (current.getAmplifier() > 0 || current.isInfiniteDuration()
                    || current.getDuration() >= seconds * 20)) return false;
            return player.addEffect(new MobEffectInstance(effect, seconds * 20));
        }
    }

    private static Item item(JsonObject o, String key) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(GsonHelper.getAsString(o, key)))
                .filter(i -> i != Items.AIR).orElseThrow(() -> new IllegalArgumentException("Unknown " + key));
    }

    private static int count(JsonObject o, String key, int max) {
        int value = GsonHelper.getAsInt(o, key);
        if (value < 1 || value > max) throw new IllegalArgumentException("Invalid " + key);
        return value;
    }

    static HandProcess parse(JsonObject o) {
        if (o.has("output") == o.has("effect")) throw new IllegalArgumentException("Choose one result");
        Item input = item(o, "input");
        Result result;
        if (o.has("output")) {
            Item product = item(o, "output");
            if (input == product) throw new IllegalArgumentException("Self conversion");
            result = new Product(product, count(o, "count", new ItemStack(product).getMaxStackSize()));
        } else {
            var effect = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(GsonHelper.getAsString(o, "effect")))
                    .orElseThrow(() -> new IllegalArgumentException("Unknown treatment"));
            result = new Treatment(effect, count(o, "seconds", 3600));
        }
        return new HandProcess(input, count(o, "cost", new ItemStack(input).getMaxStackSize()),
                result, count(o, "recovery", 72000));
    }

    private ItemStack payment() { return new ItemStack(input, cost); }
    @Override public float progress(FormedMachine m) {
        long left = m.data().getLong(READY) - m.level().getGameTime();
        return 1f - Math.clamp(left / (float) Math.max(1, m.data().getInt(PERIOD)), 0f, 1f);
    }

    @Override public ItemInteractionResult use(FormedMachine m, String part, Player player,
                                              InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        stroke(m, player, stack, hit.getBlockPos());
        return ItemInteractionResult.SUCCESS;
    }

    @Override public MachinePanel.Flow flow(FormedMachine m) {
        var flow = StockMachine.super.flow(m);
        var bed = flow.in().getFirst();
        return new MachinePanel.Flow(List.of(bed.with(bed.actions() | MachinePanel.Buffer.STROKE)), flow.progress(), flow.out());
    }

    @Override public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        if (!MachinePanels.CRANK.equals(action)) return StockMachine.super.act(m, player, action, arg, value);
        var at = m.controllerPos();
        if (!MachinePanels.IN.equals(arg) || value != 0 || player.isSpectator() || !player.isAlive()
                || player.level() != m.level() || !MachinePanels.inReach(player, at) || !m.level().mayInteract(player, at))
            return false;
        return stroke(m, player, player.getMainHandItem(), at);
    }

    /** Panel crank and world stroke share payment, protection, obstruction and recovery. */
    private boolean stroke(FormedMachine m, Player player, ItemStack stack, BlockPos at) {
        Why refusal;
        if (!MachineSettings.running(m)) refusal = Why.CHOOSE;
        else if (progress(m) < 1) refusal = Why.BUSY;
        else if (!stack.is(input) || stack.getCount() < cost) refusal = Why.EMPTY;
        else {
            BlockPos blocked = obstruction(m);
            if (blocked != null) {
                if (player instanceof ServerPlayer sp) Cue.no(sp, blocked, Why.PLACE);
                return false;
            }
            refusal = Dispatch.deliver(m, result, player);
        }
        if (refusal == null) {
            stack.consume(cost, player);
            finish(m);
            if (player instanceof ServerPlayer sp) {
                if (result instanceof Product && Dispatch.chute(m).isEmpty())
                    Cue.made(sp.serverLevel(), at, result.display(), sp);
                if (result instanceof Treatment)
                    Cue.stirred(sp.serverLevel(), Fittings.fitted(m, "patient").map(Fittings.Site::at).orElse(at));
                // Keep the cue on its owning cell, including hits on the upper, south and east boundaries.
                Cue.glance(sp, at, Cue.Gauge.PROGRESS, 1, result instanceof Product ? result.display() : payment());
                ExileHints.fire(sp, WORKED, m.definition().toString());
                if (!m.spec().group().isEmpty() && !m.spec().group().equals(m.definition().getPath()))
                    ExileHints.fire(sp, WORKED, m.definition().getNamespace() + ":" + m.spec().group());
            }
            return true;
        }
        if (player instanceof ServerPlayer sp) Cue.no(sp, at, refusal, payment());
        return false;
    }

    @Override public void formed(FormedMachine m) { m.data().putBoolean(MARKER, true); }

    private static final String STOCK = "stroke_stock";
    private static final String BLOCKED = "stroke_obstruction";
    private static final String BACKED_UP = "stroke_chute_full";

    @Override public boolean ticks() { return true; }

    private FormedStock stock(FormedMachine m) {
        return FormedStock.read(m.data(), STOCK, 1, m.level().registryAccess());
    }

    private static void save(FormedMachine m, FormedStock stock) {
        writeStock(m, stock);
        m.changed();
    }

    private static void writeStock(FormedMachine m, FormedStock stock) {
        if (stock.count() == 0 && stock.table().isEmpty()) m.data().remove(STOCK);
        else stock.write(m.data(), STOCK, m.level().registryAccess());
    }

    @Override public StockPort ports(FormedMachine m) {
        return new StockPort("plate", result instanceof Product ? "bed" : "", 1,
                () -> stock(m), s -> save(m, s), s -> s.is(input), () -> new ItemStack(input).getMaxStackSize());
    }

    /** Verify the same clearance for a stroke and a visible interlock. Never load a missing chunk. */
    @Nullable private BlockPos obstruction(FormedMachine m) {
        var cursor = new BlockPos.MutableBlockPos();
        for (var cell : m.layout().requiredAir()) {
            cursor.setWithOffset(m.controllerPos(), cell.dx(), cell.dy(), cell.dz());
            if (!m.level().isLoaded(cursor) || !m.level().getBlockState(cursor).isAir()) return cursor.immutable();
        }
        return null;
    }

    private void finish(FormedMachine m) {
        int ticks = MachinePanels.upgrades(m).stats().ticks(recovery);
        m.data().putInt(PERIOD, ticks);
        m.data().putLong(READY, m.level().getGameTime() + ticks);
        m.data().remove(BLOCKED);
        m.data().remove(BACKED_UP);
        MachineRecord.add(m, result instanceof Product p ? p.count() : 1);
        if (m instanceof FormedMasterBlockEntity master) master.body().set(MachinePanel.Kind.WORKING,null);
        m.changed();
    }

    @Override public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level) || !m.data().contains(STOCK)) return;
        long now = level.getGameTime();
        if (Math.floorMod(now + m.controllerPos().asLong(), 5) == 0) work(m, level);
    }

    /** One scheduled attempt. A stalled stroke leaves payment in the inlet. */
    void work(FormedMachine m, ServerLevel level) {
        if (level.getGameTime() < m.data().getLong(READY)) return;
        FormedStock stock = stock(m);
        if (stock.count() < cost || !stock.kind().is(input) || !MachineSettings.running(m)) return;
        var socket = MachineSettings.ejects(m) ? Fittings.port(m, "deliver").orElse(null) : null;
        if (socket != null && !level.isLoaded(socket.at())) return;
        var outlet = Dispatch.chute(m).orElse(null);
        var pad = Fittings.fitted(m, "patient").orElse(null);
        Player patient = null;
        if (result instanceof Treatment dose) {
            patient = pad == null ? null : Dispatch.patient(level, pad);
            if (patient == null || patient.hasEffect(dose.effect())) return;
        } else if (outlet == null) {
            if (!stock.fits(List.of(result.display()))) return;
        } else if (!Dispatch.accepts(m, outlet, result.display())) {
            m.data().putBoolean(BACKED_UP, true);
            return;
        }
        m.data().remove(BACKED_UP);
        BlockPos blocked = obstruction(m);
        if (blocked != null) {
            m.data().putLong(BLOCKED, blocked.asLong());
            return;
        }
        m.data().remove(BLOCKED);
        if (result instanceof Treatment) {
            if (!result.deliver(patient)) return;
            Cue.stirred(level, pad.at());
        } else if (outlet == null) stock.lay(result.display());
        stock.use(cost);
        writeStock(m, stock);
        finish(m);
        if (result instanceof Product && outlet != null) Dispatch.deliver(level, m, outlet, result.display());
    }

    @Override public void unforming(FormedMachine m) {
        var stock = stock(m);
        m.data().remove(STOCK);
        var pos = m.controllerPos();
        for (var stacks : List.of(stock.clearBed(), stock.lift(-1)))
            for (var stack : stacks)
                Containers.dropItemStack(m.level(), pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, stack);
    }

    @Override public Tell tell(FormedMachine m, String part) {
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, progress(m), payment()));
    }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        float share = progress(m);
        return List.of(new MachinePanel.Gauge(Cue.Gauge.PROGRESS, input, share, Math.round(share * 100) + "%", "", KEY + "ready"));
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        var stock = stock(m);
        var stroke = Component.translatable(KEY + "stroke", cost, payment().getHoverName(), result.label());
        if (progress(m) < 1) return MachinePanel.State.of(MachinePanel.Kind.WORKING, stroke);
        if (stock.count() == 0) return MachinePanel.State.of(MachinePanel.Kind.IDLE, stroke);
        if (!stock.kind().is(input)) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "reclaim"));
        if (stock.count() < cost) return MachinePanel.State.of(MachinePanel.Kind.STARVED,
                Component.translatable(KEY + "short", cost - stock.count(), payment().getHoverName()))
                .pointing(m.controllerPos(), payment().copyWithCount(cost - stock.count()));
        if (m.data().contains(BLOCKED)) {
            var at = BlockPos.of(m.data().getLong(BLOCKED));
            if (!m.level().isLoaded(at) || !m.level().getBlockState(at).isAir())
                return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "clear"))
                        .pointing(at, ItemStack.EMPTY);
        }
        if (result instanceof Treatment dose) {
            var pad = Fittings.fitted(m, "patient").orElse(null);
            if (pad == null) return Fittings.required(m, "patient", KEY + "plate");
            var patient = m.level() instanceof ServerLevel level ? Dispatch.patient(level, pad) : null;
            if (patient != null && patient.hasEffect(dose.effect()))
                return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "active"));
            if (patient != null) return MachinePanel.State.of(MachinePanel.Kind.WORKING, stroke);
            return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "patient", result.label()))
                    .pointing(pad.at(), ItemStack.EMPTY);
        }
        var socket = MachineSettings.ejects(m) ? Fittings.port(m, "deliver").orElse(null) : null;
        if (socket != null && !m.level().isLoaded(socket.at()))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "unloaded"));
        var outlet = Dispatch.chute(m).orElse(null);
        if (outlet != null && m.data().getBoolean(BACKED_UP))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "chute")).pointing(outlet.at(), ItemStack.EMPTY);
        if (outlet == null && !stock.fits(List.of(result.display())))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "full"));
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, stroke);
    }

    @Override public MachinePanel.Recipe recipe(FormedMachine m) {
        int ticks = progress(m) < 1 && m.data().getInt(PERIOD) > 0 ? m.data().getInt(PERIOD)
                : PanelReadings.stats(m).ticks(recovery);
        if (result instanceof Product) return PanelReadings.batch(payment(), result.display(), ticks, 1, 0, 0, "");
        var dose = (Treatment) result;
        var effect = new Quantity(new ItemStack(Items.POTION), dose.label(), dose.effect().value().getDisplayName());
        return new MachinePanel.Recipe(List.of(), false, false,
                new MachinePanel.Batch(List.of(Quantity.items(payment())), List.of(effect), ticks, 1));
    }

    @Override public List<PanelSignals.Point> instruments(FormedMachine m) {
        if (m.layout().requiredAir().isEmpty()) return List.of();
        var free = obstruction(m)==null;
        return List.of(new PanelSignals.Point("gate.clearance",free?1:0,1,1,"","exile_core.machine.dial.clearance"));
    }
}
