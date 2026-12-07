package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.chronicle.ChronicleText;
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
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The reeve glue (Living world, idea 9): after Commons' daily step, the town picks its reeve and the reeve posts
 * and lapses asks; the Notice Board reads them and takes deliveries. Goods count toward an ask by the item tag
 * {@code exile_legends:commodity/<commodity>}.
 */
public final class ReeveHooks implements TownEvents.Listener {
    public static final ReeveHooks INSTANCE = new ReeveHooks();

    private ReeveHooks() {}

    public static TagKey<Item> tag(String commodity) {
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

        for (Ask a : data.ordinary(s.id)) {
            if (!a.expired(day)) continue;
            data.asks.remove(a);
            data.setDirty();
            String what = what(a);
            for (Folk f : folk.ofTown(s.id)) f.remember(new Memory("ask_expired", -3, day, 4, null, what), day);
            folk.setDirty();
            Towns.chronicle(server, town.get(), "ask_expired", Map.of("town", s.name, "what", what), List.of(), false);
        }
        List<Ask> made = ReeveRules.post(s, DailyTick.goods, data.ordinary(s.id), day, data::newId);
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

    /** Right-click on the board with nothing it wants: read the asks. */
    public static void read(ServerLevel level, BlockPos pos, Player player) {
        MinecraftServer server = level.getServer();
        Optional<SettlementData.Town> town = SettlementData.get(server).townAt(level, pos);
        if (!(player instanceof ServerPlayer sp)) return;
        if (town.isEmpty()) {
            Cue.no(sp, pos, Why.PLACE);
            return;
        }
        Settlement s = town.get().settlement;
        ReeveData data = ReeveData.get(server);
        long today = Towns.day(server);
        long shift = com.cybersicilian.exile_core.calendar.WorldCalendar.today(server) - today;
        List<Component> page = new java.util.ArrayList<>();
        // Relief first: a struck town posts it even without a reeve.
        List<Ask> relief = data.relief(s.id);
        if (!relief.isEmpty()) {
            page.add(Component.translatable("exile_legends.relief.head", s.name));
            for (Ask a : relief) page.add(Component.literal("- ").append(line(a, today, shift)));
        }
        // The watch's wanted notices, the town's own and its courts' warrants (docs/crime/realm.md): posted with or without a reeve.
        page.addAll(com.cybersicilian.exile_commons.law.watch.WantedNotices.lines(level, s.id));
        if (!ReeveRules.hasReeve(s)) {
            if (page.isEmpty()) Cue.no(sp, pos, Why.EMPTY);
            else Cue.read(sp, page);
            return;
        }
        UUID reeve = data.reeve(s.id);
        String reeveName = reeve == null ? "?" : FolkData.get(server).name(reeve);
        List<Ask> open = data.ordinary(s.id);
        if (open.isEmpty()) {
            page.add(Component.translatable("exile_legends.reeve.bare", s.name, reeveName));
        } else {
            page.add(Component.translatable("exile_legends.reeve.head", s.name, reeveName));
            for (Ask a : open) page.add(Component.literal("- ").append(line(a, today, shift)));
        }
        Cue.read(sp, page);
    }

    /** Right-click on the board holding goods: they go toward the first open ask they count for. False if none. */
    public static boolean deliver(ServerLevel level, BlockPos pos, Player player, ItemStack stack) {
        MinecraftServer server = level.getServer();
        Optional<SettlementData.Town> town = SettlementData.get(server).townAt(level, pos);
        if (town.isEmpty()) return false;
        Settlement s = town.get().settlement;
        ReeveData data = ReeveData.get(server);
        // Relief first: a town that has just been struck needs it more than its everyday asks.
        Ask ask = data.relief(s.id).stream().filter(a -> stack.is(tag(a.commodity))).findFirst()
                .or(() -> data.ordinary(s.id).stream().filter(a -> stack.is(tag(a.commodity))).findFirst()).orElse(null);
        if (ask == null) return false;
        int took = ReeveRules.deliver(ask, stack.getCount());
        if (took <= 0) return false;
        ask.givers.merge(Characters.id(player), took, Integer::sum);   // thanked by character (ReliefHooks#closed)
        if (!player.getAbilities().instabuild) stack.shrink(took);
        s.market.addStock(ask.commodity, took);
        SettlementData.get(server).setDirty();
        data.setDirty();
        long day = Towns.day(server);
        Cue.took(level, pos);
        if (!ask.met()) {
            if (player instanceof ServerPlayer sp) Cue.glance(sp, pos, Cue.Gauge.FILL,
                    ask.delivered / (double) Math.max(1, ask.amount), stack.copyWithCount(1));
            return true;
        }
        data.asks.remove(ask);
        data.met.add(ask.objective());
        if (ask.isRelief()) {
            com.cybersicilian.exile_legends.relief.ReliefHooks.closed(server, town.get(), ask, true);
            Cue.done(level, pos);
            if (player instanceof ServerPlayer sp) Cue.read(sp, List.of(Component.translatable("exile_legends.relief.met", s.name)));
            return true;
        }
        for (Townsperson p : s.people) p.feel(Characters.id(player), Relationship.Event.WORK_ORDER_DONE);
        String what = what(ask);
        FolkData folk = FolkData.get(server);
        for (Folk f : folk.ofTown(s.id)) f.remember(new Memory("ask_met", 4, day, 6, Characters.id(player), what), day);
        folk.setDirty();
        Towns.chronicle(server, town.get(), "ask_met",
                Map.of("who", Characters.name(player), "town", s.name, "what", what),
                List.of(player.getUUID()), false);
        Cue.done(level, pos);
        return true;
    }
}
