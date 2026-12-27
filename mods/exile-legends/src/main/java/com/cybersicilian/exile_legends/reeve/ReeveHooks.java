package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.hints.GameplayDiscovery;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.chronicle.ChronicleText;
import com.cybersicilian.exile_legends.factions.CoreFactionHooks;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.Memory;
import com.cybersicilian.exile_legends.folk.Towns;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The reeve glue (Living world, idea 9): after Commons' daily step, the town picks its reeve and the reeve posts
 * and lapses asks; the Notice Board pins them up ({@link NoticeBoard}) and takes deliveries. Goods
 * count toward an ask when the town's market knows them as that commodity ({@link EconomyData#tag}), or by the item tag
 * {@code exile_legends:commodity/<commodity>}. A good no item stands for is never asked for.
 */
public final class ReeveHooks implements TownEvents.Listener {
    public static final ReeveHooks INSTANCE = new ReeveHooks();
    /** Hint trigger: the player whose goods closed an ask on the board (subject: the commodity); the progression's "A calling". */
    public static final String ASK_DONE = "exile_legends:ask_done";

    private ReeveHooks() {}

    /** Whether {@code stack} counts toward an ask for {@code commodity}. */
    public static boolean counts(ItemStack stack, String commodity) {
        return !stack.isEmpty() && (EconomyData.tag(commodity).filter(t -> stack.is(t)).isPresent() || stack.is(tag(commodity)));
    }

    /** The first item that counts as {@code commodity}, as its picture; empty when nothing does, so nobody could bring it. */
    public static Optional<ItemStack> picture(String commodity) {
        return EconomyData.tag(commodity).flatMap(ReeveHooks::first).or(() -> first(tag(commodity))).map(ItemStack::new);
    }

    private static Optional<Item> first(TagKey<Item> tag) {
        return BuiltInRegistries.ITEM.getTag(tag).flatMap(set -> set.stream().findFirst()).map(Holder::value);
    }

    private static TagKey<Item> tag(String commodity) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_legends", "commodity/" + commodity));
    }

    @Override
    public void dayStepped(Settlement s, Settlement.DayReport report) {
        Optional<MinecraftServer> maybe = Towns.server();
        if (maybe.isEmpty()) return;
        MinecraftServer server = maybe.get();
        Optional<SettlementData.Town> town = Towns.town(server, s);
        if (town.isEmpty()) return;
        ReeveData data = ReeveData.get(server);
        FolkData folk = FolkData.get(server);
        long day = Towns.day(server);

        if (!ReeveRules.hasReeve(s)) {
            if (data.reeves.remove(s.id) != null | data.asks.removeIf(a -> a.town.equals(s.id) && !a.isRelief())) data.setDirty();
            return;
        }
        Map<UUID, Integer> ties = new HashMap<>();
        for (Folk f : folk.ofTown(s.id)) ties.put(f.id, f.ties.size());
        UUID sitting = data.reeves.get(s.id);
        Optional<UUID> pick = ReeveRules.pickReeve(s, ties, sitting);
        if (pick.isPresent() && !pick.get().equals(sitting)) {
            data.reeves.put(s.id, pick.get());
            data.setDirty();
            Towns.chronicle(server, town.get(), "reeve_chosen", Map.of("who", folk.name(pick.get()), "town", s.name),
                    List.of(pick.get()), false);
        }

        // Asks written before a good had to be one somebody can bring come down quietly.
        if (data.asks.removeIf(a -> a.town.equals(s.id) && !a.isRelief() && picture(a.commodity).isEmpty())) data.setDirty();
        for (Ask a : data.ordinary(s.id)) {
            if (!a.expired(day)) continue;
            data.asks.remove(a);
            data.setDirty();
            String what = what(a);
            for (Folk f : folk.ofTown(s.id)) f.remember(new Memory("ask_expired", -3, day, 4, null, what), day);
            folk.setDirty();
            Towns.chronicle(server, town.get(), "ask_expired", Map.of("town", s.name, "what", what), List.of(), false);
        }
        List<Ask> made = ReeveRules.post(s, DailyTick.goods, data.ordinary(s.id), day, data::newId, c -> picture(c).isPresent());
        if (!made.isEmpty()) {
            data.asks.addAll(made);
            data.setDirty();
        }
    }

    /** "twelve measures of grain", in English for the Chronicle (the board uses the lang file). */
    public static String what(Ask a) {
        return ReeveRules.words(a.amount) + " " + a.commodity.replace('_', ' ');
    }

    /** {@code shift} moves world days onto the calendar (today's calendar day minus today's world day). */
    static MutableComponent line(Ask a, long day, long shift) {
        Component goods = Component.translatableWithFallback("commodity.exile_legends." + a.commodity,
                a.commodity.replace('_', ' '));
        String dueSeason = ChronicleText.season(a.due + shift);
        Component when = dueSeason.equals(ChronicleText.season(day + shift))
                ? Component.translatable("exile_legends.reeve.within", ReeveRules.words((int) Math.max(1, a.due - day)))
                : Component.translatable("exile_legends.reeve.before", Component.translatable("exile_legends.season." + dueSeason));
        MutableComponent out = Component.translatable("exile_legends.reeve.ask", ReeveRules.words(a.remaining()), goods, when);
        if (a.delivered > 0) out.append(Component.translatable("exile_legends.reeve.brought", a.delivered));
        if (a.isRelief()) out.append(Component.translatable("exile_legends.relief.for", Component.translatable("exile_legends.relief.disaster." + a.relief)));
        return out;
    }

    /** Right-click on the board holding goods: they go toward the first open ask they count for. False if none. */
    public static boolean deliver(ServerLevel level, BlockPos pos, Player player, ItemStack stack) {
        MinecraftServer server = level.getServer();
        Optional<SettlementData.Town> town = SettlementData.get(server).townAt(level, pos);
        if (town.isEmpty()) return false;
        Settlement s = town.get().settlement;
        ReeveData data = ReeveData.get(server);
        // Relief first: a town that has just been struck needs it more than its everyday asks.
        Ask ask = data.relief(s.id).stream().filter(a -> counts(stack, a.commodity)).findFirst()
                .or(() -> data.ordinary(s.id).stream().filter(a -> counts(stack, a.commodity)).findFirst()).orElse(null);
        return ask != null && hand(level, pos, player, town.get(), ask, stack);
    }

    /** Goods from {@code stack} go toward {@code ask}, posted on the board at {@code pos}; false when none went in. */
    static boolean hand(ServerLevel level, BlockPos pos, Player player, SettlementData.Town town, Ask ask, ItemStack stack) {
        if (!counts(stack, ask.commodity)) return false;
        MinecraftServer server = level.getServer();
        Settlement s = town.settlement;
        ReeveData data = ReeveData.get(server);
        int took = ReeveRules.deliver(ask, stack.getCount());
        if (took <= 0) return false;
        if (ask.isRelief()) GameplayDiscovery.RELIEF.record(player);
        ItemStack shown = stack.copyWithCount(1);
        ask.givers.merge(Characters.id(player), took, Integer::sum);   // thanked by character (ReliefHooks#closed)
        if (!player.getAbilities().instabuild) stack.shrink(took);
        s.market.addStock(ask.commodity, took);
        SettlementData.get(server).setDirty();
        data.setDirty();
        long day = Towns.day(server);
        Cue.took(level, pos);
        if (!ask.met()) {
            if (player instanceof ServerPlayer sp) Cue.glance(sp, pos, Cue.Gauge.FILL,
                    ask.delivered / (double) Math.max(1, ask.amount), shown);
            return true;
        }
        data.asks.remove(ask);
        data.met.add(ask.objective());
        if (player instanceof ServerPlayer sp) com.cybersicilian.exile_core.hints.ExileHints.fire(sp, ASK_DONE, ask.commodity);
        if (ask.isRelief()) {
            com.cybersicilian.exile_legends.relief.ReliefHooks.closed(server, town, ask, true);
            Cue.done(level, pos);
            if (player instanceof ServerPlayer sp) Cue.read(sp, List.of(Component.translatable("exile_legends.relief.met", s.name)));
            return true;
        }
        boolean champion = CoreFactionHooks.has(player, CoreFactionHooks.CHAMPION);
        for (Townsperson p : s.people) {
            p.feel(Characters.id(player), Relationship.Event.WORK_ORDER_DONE);
            if (champion) p.feel(Characters.id(player), Relationship.Event.WORK_ORDER_DONE);
        }
        String what = what(ask);
        FolkData folk = FolkData.get(server);
        for (Folk f : folk.ofTown(s.id)) f.remember(new Memory("ask_met", 4, day, 6, Characters.id(player), what), day);
        folk.setDirty();
        Towns.chronicle(server, town, "ask_met",
                Map.of("who", Characters.name(player), "town", s.name, "what", what),
                List.of(player.getUUID()), false);
        Cue.done(level, pos);
        return true;
    }
}
