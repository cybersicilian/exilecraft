package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/**
 * The verbs specialists can have, by id. Other mods add theirs with {@link #register}; a specialist names one in its
 * JSON ({@code "verb": {"id": "exile_commons:mend", ...}}) and it shows as a button in their talk box. An unknown id
 * shows no button.
 */
public final class Verbs {
    /** The talk box option id of a specialist's verb button. */
    public static final String BUTTON = "verb";
    private static final Map<String, Verb> VERBS = new HashMap<>();

    static {
        register("exile_commons:guide", new Guide());
        register("exile_commons:mend", new Mend());
        register("exile_commons:study", new Study());
        register(FishRequest.ID, new FishRequest());
        register("exile_commons:read_air", new ReadAir());
        register("exile_commons:buy_critters", new BuyCritters());
        register("exile_commons:appraise", new Appraise());
        register("exile_commons:buy_gems", new BuyGems());
        // 2026-12-18: three set up by the specialist's file, then the tellers, then the services.
        register("exile_commons:buy_items", new TradeVerbs.BuyItems());
        register("exile_commons:rework", new TradeVerbs.Rework());
        register("exile_commons:repair", new TradeVerbs.Repair());
        register("exile_commons:read_table", new ReadVerbs.ReadTable());
        register("exile_commons:read_hives", new ReadVerbs.ReadHives());
        register("exile_commons:nearest_port", new ReadVerbs.NearestPort());
        register("exile_commons:town_record", new ReadVerbs.TownRecord());
        register("exile_commons:last_fall", new ReadVerbs.LastFall());
        register("exile_commons:tend", new CareVerbs.Tend());
        register("exile_commons:drill", new CareVerbs.Drill());
        register("exile_commons:lift_implant", new CareVerbs.LiftImplant());
        register("exile_commons:restyle", new CareVerbs.Restyle());
        register("exile_commons:dye", new CareVerbs.Dye());
        register("exile_commons:launder", new CareVerbs.Launder());
    }

    private Verbs() {
    }

    /** Called once at construction: the Ledger's Fish page reads the nearest Angler's fish of the day (#1182). */
    public static void installAnglers() {
        FishRequest.install();
    }

    public static void register(String id, Verb verb) {
        VERBS.put(id, verb);
    }

    /** A specialist's verb and the talk it runs in, when they have one. */
    public record Bound(Verb verb, Verb.Context context) {
    }

    public static Optional<Bound> of(ServerPlayer player, SettlementData.Town town, Townsperson person,
                                     TownspersonEntity entity, ResidentDefinition definition) {
        return definition.verb().flatMap(spec -> Optional.ofNullable(VERBS.get(spec.id())).map(verb -> new Bound(verb,
                new Verb.Context(player, player.serverLevel(), town, person, entity, definition, spec))));
    }

    /** A price in copper after the town's price level (its ring's, Q6) and the speaker's mood, at least 1. */
    public static long price(Verb.Context c, long copper) {
        return ShopLots.warePrice(copper, c.town().settlement.market.level(), Mood.priceFactor(c.person().needs.mood()));
    }

    /** Pays the player from the town treasury; false when it can't cover it. The coins move, none are made. */
    static boolean payFromTreasury(Verb.Context c, long copper) {
        Market market = c.town().settlement.market;
        if (copper <= 0 || market.treasury() < copper) return false;
        market.addTreasury(-copper);
        Purse.add(c.player(), copper);
        SettlementData.get(c.level().getServer()).setDirty();
        return true;
    }
}
