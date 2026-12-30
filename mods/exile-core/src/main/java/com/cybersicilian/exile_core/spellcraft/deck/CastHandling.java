package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.spellcraft.Deck;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.skills.SentinelPerks;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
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
    private static final String PALM = "channeling.palm", KEY = "exile_palmed_slot";
    private static ServerPlayer beaming;

    public static boolean focus(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof VesselHolder || Tomes.of(stack) != null);
    }

    public static int delay(ServerPlayer player, int ticks) {
        return SentinelPerks.plated(player) && !ExileSkills.has(player,"channeling.plated_casting")
                ? ticks + (ticks + 3)/4 : ticks;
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
        boolean palm = player instanceof ServerPlayer p ? ExileSkills.has(p,PALM) : FightSync.clientHas(PALM);
        if (!palm || player.isShiftKeyDown() || stats.staff()) return DeckRuntime.use(player,hand,stats);
        if (player.getCooldowns().isOnCooldown(wand.getItem())) return InteractionResultHolder.fail(wand);
        var st = wand.getOrDefault(DeckItems.STATE.get(), DeckItems.State.TOP);
        if (deferred(wand,st)>=0 || st.cursor()+1>=DeckRuntime.cards(wand).size())
            return DeckRuntime.use(player,hand,stats);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(wand);
    }

    /** Release before the cast starts. The slot remains in the physical deck and cannot be duplicated. */
    public static void tap(ItemStack wand, LivingEntity entity, int remaining) {
        if (!(entity instanceof ServerPlayer p) || remaining<=0 || !ExileSkills.has(p,PALM)) return;
        var st = wand.getOrDefault(DeckItems.STATE.get(), DeckItems.State.TOP);
        var cards = DeckRuntime.cards(wand);
        if (deferred(wand,st)>=0 || st.cursor()<0 || st.cursor()+1>=cards.size()) return;
        var slot = new net.minecraft.nbt.CompoundTag();
        slot.putInt("slot",st.cursor());
        slot.putInt("cycle",st.cycle());
        slot.putLong("seed",st.seed());
        CustomData.update(DataComponents.CUSTOM_DATA,wand,tag -> tag.put(KEY,slot));
        var held = preview(wand,VesselHolder.of(wand),cards).getLast();
        p.displayClientMessage(Component.literal("↷ ").append(held.getHoverName()),true);
    }

    static boolean beam(ServerPlayer player) { return beaming == player; }

    public static void release(ServerPlayer p, Vessel.Stats stats, int ticks) {
        int cap = Vessel.chargeCap(ExileSkills.level(p,Skill.CHANNELING));
        int interval = delay(p,20);
        int levels = Vessel.chargeLevels(stats,ticks*20/interval,cap);
        boolean full = cap>0 && levels>=cap;
        var outer = beaming;
        beaming = full && ticks>cap*interval && ExileSkills.has(p,"channeling.beam") ? p : null;
        try {
            if (full && ExileSkills.has(p,DeckRuntime.GRAND_DECK))
                DeckRuntime.playAll(p,p.getUsedItemHand(),stats,levels);
            else DeckRuntime.use(p,p.getUsedItemHand(),stats,levels);
        } finally {
            beaming = outer;
        }
    }
}
