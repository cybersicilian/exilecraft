package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Deck;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.skills.ExileSkills;

import com.cybersicilian.exile_core.skills.SentinelPerks;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import com.cybersicilian.exile_core.cue.Cue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Hand gestures and timing. Card costs, gates and cursor changes stay in DeckRuntime. */
public final class CastHandling {
    private CastHandling() {}
    public static final int TAP = 5;
    private static final int BASE_BEAT = 20;
    private static final String PALM = "channeling.palm", KEY = "exile_palmed_slot";
    private static ServerPlayer beaming;

    public static boolean focus(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof VesselHolder || Tomes.of(stack) != null);
    }

    public static int delay(ServerPlayer player, int ticks) {
        int base = SentinelPerks.plated(player) && !ExileSkills.has(player,"channeling.plated_casting")
                ? ticks + (ticks + 3)/4 : ticks;
        return Vessel.handling(base, ExileSkills.bonus(player, "channeling.cast_speed"));
    }

    public static int deferred(ItemStack wand, DeckItems.State state) {
        CustomData data = wand.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(KEY)) return -1;
        var tag = data.copyTag().getCompound(KEY);
        return tag.getInt("cycle") == state.cycle() && tag.getLong("seed") == state.seed()
                ? tag.getInt("slot") : -1;
    }

    public static void clear(ItemStack wand) {
        if (wand.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).contains(KEY))
            CustomData.update(DataComponents.CUSTOM_DATA,wand,tag -> tag.remove(KEY));
    }

    public static List<ItemStack> preview(ItemStack wand, Vessel.Stats stats, List<ItemStack> cards) {
        var st = wand.getOrDefault(DeckItems.STATE.get(), DeckItems.State.TOP);
        return Deck.ordered(cards,stats.shuffle(),st.seed(),st.cycle(),deferred(wand,st));
    }

    public static InteractionResultHolder<ItemStack> wand(Player player, InteractionHand hand, Vessel.Stats stats) {
        ItemStack wand = player.getItemInHand(hand);
        if (player.isShiftKeyDown() || stats.staff()) return DeckRuntime.use(player,hand,stats);
        if (player.getCooldowns().isOnCooldown(wand.getItem())) return InteractionResultHolder.fail(wand);
        var st = wand.getOrDefault(DeckItems.STATE.get(), DeckItems.State.TOP);
        if (deferred(wand,st)>=0 || st.cursor()+1>=DeckRuntime.cards(wand).size())
            return DeckRuntime.use(player,hand,stats);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(wand);
    }

    /** Release before the cast starts. The slot remains in the physical deck and cannot be duplicated. */
    public static void tap(ItemStack wand, LivingEntity entity, int remaining) {
        if (!(entity instanceof ServerPlayer p) || remaining <= 0) return;
        // A late tap becomes an ordinary cast. Palm keeps the entire tap interval open.
        if (TAP - remaining > 2 && !ExileSkills.has(p, PALM)) {
            DeckRuntime.use(p, p.getUsedItemHand(), VesselHolder.of(wand));
            return;
        }
        var st = wand.getOrDefault(DeckItems.STATE.get(), DeckItems.State.TOP);
        var cards = DeckRuntime.cards(wand);
        if (deferred(wand,st)>=0 || st.cursor()<0 || st.cursor()+1>=cards.size()) return;
        var slot = new net.minecraft.nbt.CompoundTag();
        slot.putInt("slot",st.cursor());
        slot.putInt("cycle",st.cycle());
        slot.putLong("seed",st.seed());
        CustomData.update(DataComponents.CUSTOM_DATA,wand,tag -> tag.put(KEY,slot));
        var held = preview(wand,VesselHolder.of(wand),cards).getLast();
        Cue.show(p,Cue.hands(p),held);
    }

    static boolean beam(ServerPlayer player) { return beaming == player; }

    private static int interval(ServerPlayer p) {
        return Math.max(BASE_BEAT / 2, delay(p, BASE_BEAT));
    }

    /** One private chime and a matching dial per pulse. The release uses the same clock. */
    public static void pulse(ServerPlayer p, int ticks) {
        if (ticks <= 0 || ticks > (Vessel.PULSES + 1) * (BASE_BEAT + BASE_BEAT / 4)) return;
        int interval = interval(p);
        int beam = Vessel.beamAt(interval, ExileSkills.has(p, "channeling.beam"));
        if (ticks == beam) {
            p.playNotifySound(net.minecraft.sounds.SoundEvents.BEACON_POWER_SELECT,
                    net.minecraft.sounds.SoundSource.PLAYERS, .45f, .75f);
            Cue.glance(p, Cue.hands(p), Cue.Gauge.FILL, 1);
        } else if (ticks <= interval * Vessel.PULSES && ticks % interval == 0) {
            int steps = ticks / interval;
            p.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
                    net.minecraft.sounds.SoundSource.PLAYERS, .55f, .7f + steps * .25f);
            Cue.glance(p, Cue.hands(p), Cue.Gauge.PROGRESS, steps / (double) Vessel.PULSES);
        }
    }

    public static void release(ServerPlayer p, Vessel.Stats stats, int ticks) {
        int interval = interval(p);
        int levels = Vessel.chargeLevels(stats, ticks, interval);
        boolean full = levels == Vessel.PULSES;
        var outer = beaming;
        beaming = full && ticks >= Vessel.beamAt(interval, ExileSkills.has(p, "channeling.beam")) ? p : null;
        try {
            // Crouch after starting the draw to commit the whole deck. A normal release always plays one draw.
            if (full && p.isShiftKeyDown() && (ticks >= (Vessel.PULSES + 1) * interval
                    || ExileSkills.has(p, DeckRuntime.GRAND_DECK)))
                DeckRuntime.playAll(p,p.getUsedItemHand(),stats,levels);
            else DeckRuntime.use(p,p.getUsedItemHand(),stats,levels);
        } finally {
            beaming = outer;
        }
    }
}
