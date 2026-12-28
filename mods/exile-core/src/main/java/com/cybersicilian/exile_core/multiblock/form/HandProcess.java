package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.google.gson.JsonObject;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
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
 * A single hand-fed operation per frame. Deliver at the stroke, then let the machine
 * recover. Nothing in escrow on break, no player reference to save, no per-machine work loop.
 */
record HandProcess(Item input, int cost, Result result, int recovery) implements FormedBehaviour, MachinePanelSource {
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
    private float ready(FormedMachine m) {
        long left = m.data().getLong(READY) - m.level().getGameTime();
        return 1f - Math.clamp(left / (float) Math.max(1, m.data().getInt(PERIOD)), 0f, 1f);
    }

    @Override public ItemInteractionResult use(FormedMachine m, String part, Player player,
                                              InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        Why refusal;
        if (!MachineSettings.running(m)) refusal = Why.CHOOSE;
        else if (ready(m) < 1) refusal = Why.BUSY;
        else if (!stack.is(input) || stack.getCount() < cost) refusal = Why.EMPTY;
        else {
            // An aisle or stroke channel may have been filled since formation.
            // Check only on an otherwise valid request, before sending or charging.
            var pattern = MultiblockTable.INSTANCE.get(m.definition()).orElseThrow().pattern();
            var cursor = new net.minecraft.core.BlockPos.MutableBlockPos();
            for (var cell : m.layout().interior()) {
                var options = pattern.keys().get(cell.key());
                if (options == null || !options.contains(BlockMatcher.AIR) || options.contains(BlockMatcher.ANY)) continue;
                cursor.setWithOffset(m.controllerPos(), cell.dx(), cell.dy(), cell.dz());
                if (!m.level().isLoaded(cursor) || !m.level().getBlockState(cursor).isAir()) {
                    if (player instanceof ServerPlayer sp) Cue.no(sp, cursor, Why.PLACE);
                    return ItemInteractionResult.SUCCESS;
                }
            }
            refusal = Dispatch.deliver(m, result, player);
        }
        if (refusal == null) {
            stack.consume(cost, player);
            int ticks = MachinePanels.upgrades(m).stats().ticks(recovery);
            m.data().putInt(PERIOD, ticks);
            m.data().putLong(READY, m.level().getGameTime() + ticks);
            MachineRecord.add(m, result instanceof Product p ? p.count() : 1);
            m.changed();
            if (player instanceof ServerPlayer sp) {
                if (result instanceof Product && Fittings.fitted(m, "deliver").isEmpty())
                    Cue.made(sp.serverLevel(), hit.getBlockPos(), result.display(), sp);
                if (result instanceof Treatment)
                    Cue.stirred(sp.serverLevel(), Fittings.fitted(m, "patient").map(Fittings.Site::at).orElse(hit.getBlockPos()));
                Cue.glance(sp, hit.getLocation(), Cue.Gauge.PROGRESS, 1, result instanceof Product ? result.display() : payment());
                ExileHints.fire(sp, WORKED, m.definition().toString());
                if (!m.spec().group().isEmpty() && !m.spec().group().equals(m.definition().getPath()))
                    ExileHints.fire(sp, WORKED, m.definition().getNamespace() + ":" + m.spec().group());
            }
            return ItemInteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp) Cue.no(sp, hit.getBlockPos(), refusal, payment());
        return ItemInteractionResult.SUCCESS;
    }

    @Override public void formed(FormedMachine m) { m.data().putBoolean(MARKER, true); }

    // Let the shared ticker refresh the recovery gauge and body animation.
    @Override public boolean ticks() { return true; }

    @Override public Tell tell(FormedMachine m, String part) {
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, ready(m), payment()));
    }

    @Override public List<MachineSettings.Def> settings() { return List.of(MachineSettings.RUN, MachineSettings.REDSTONE); }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        float share = ready(m);
        return List.of(new MachinePanel.Gauge(Cue.Gauge.PROGRESS, input, share, Math.round(share * 100) + "%", "", KEY + "ready"));
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        return MachinePanel.State.of(ready(m) < 1 ? MachinePanel.Kind.WORKING : MachinePanel.Kind.IDLE,
                Component.translatable(KEY + "stroke", cost, payment().getHoverName(), result.label()));
    }

    @Override public MachinePanel.Flow flow(FormedMachine m) {
        var in = new MachinePanel.Buffer(payment(), 1, Cue.Gauge.FILL.tint, true, payment().getHoverName());
        var out = new MachinePanel.Buffer(result.display(), 1, Cue.Gauge.PROGRESS.tint, true, result.label());
        return new MachinePanel.Flow(List.of(in), ready(m), result instanceof Product ? List.of(out) : List.of());
    }
}
