package com.cybersicilian.exile_commons.law.watch;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownTopics;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The watch in a guard's talk box. A stop ({@link Challenge}) holds the box: it opens on the stop's line with only its
 * buttons. A prisoner talking to a guard of the town that holds them can ask how long is left and, with Doing Time's
 * Commissary, buy a loaf. Option ids start {@code watch.}.
 */
final class WatchTalk implements TownTopics.Provider {
    static final String TIME = "watch.time", COMMISSARY = "watch.commissary";

    @Override
    public Optional<Component> holds(ServerPlayer player, TownspersonEntity e) {
        return e.isGuard() ? Challenge.line(player, e) : Optional.empty();
    }

    @Override
    public List<Talk.Option> options(ServerPlayer player, TownspersonEntity e) {
        if (!e.isGuard()) return List.of();
        Optional<SettlementData.Town> town = TownTopics.speaker(player.serverLevel(), e).map(TownTopics.Speaker::town);
        if (town.isEmpty()) return List.of();
        if (Challenge.line(player, e).isPresent()) return Challenge.options(player, e, town.get());
        if (prisoner(player, town.get()).isEmpty()) return List.of();
        List<Talk.Option> out = new ArrayList<>();
        out.add(new Talk.Option(TIME, Challenge.line("option.time"), List.of(new ItemStack(Items.CLOCK))));
        if (ExileSkills.has(player, "doing_time.commissary")) {
            List<ItemStack> icons = new ArrayList<>(List.of(new ItemStack(Items.BREAD)));
            icons.addAll(Purse.asCoins(Jail.COMMISSARY_COPPER).stream().limit(3).toList());
            out.add(new Talk.Option(COMMISSARY, Challenge.line("option.commissary"), icons));
        }
        return out;
    }

    @Override
    public boolean handles(String option) {
        return option.startsWith("watch.");
    }

    @Override
    public Optional<Component> answer(ServerPlayer player, TownspersonEntity e, String option) {
        if (!e.isGuard() || !e.isAlive() || e.level()!=player.level()) return Optional.empty();
        Optional<SettlementData.Town> town = TownTopics.speaker(player.serverLevel(), e).map(TownTopics.Speaker::town);
        if (town.isEmpty()) return Optional.empty();
        if (Challenge.line(player, e).isPresent()) return Challenge.press(player, e, town.get(), option);
        Optional<WatchData.Sentence> s = prisoner(player, town.get());
        if (s.isEmpty()) return Optional.empty();
        return switch (option) {
            case TIME -> Optional.of(Component.translatable("exile_commons.watch.time_left", s.get().secondsLeft()));
            case COMMISSARY -> ExileSkills.has(player, "doing_time.commissary") ? Optional.of(commissary(player, e)) : Optional.empty();
            default -> Optional.empty();
        };
    }

    /** A loaf through the bars, for a few beads. */
    private static Component commissary(ServerPlayer player, TownspersonEntity guard) {
        if (!Purse.pay(player, Jail.COMMISSARY_COPPER)) {
            Cue.no(player, guard, Why.EMPTY);
            return Challenge.line("short");
        }
        ItemStack bread = new ItemStack(Items.BREAD);
        if (!player.getInventory().add(bread)) player.drop(bread, false);
        return Challenge.line("commissary");
    }

    /** The sentence {@code player} serves in {@code town}'s cell, if any. */
    private static Optional<WatchData.Sentence> prisoner(ServerPlayer player, SettlementData.Town town) {
        return WatchData.get(player.getServer()).sentence(Characters.id(player)).filter(s -> s.keeper.equals(town.settlement.id) && s.holds(player));
    }
}
