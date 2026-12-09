package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ActXpTable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Hand verbs that train the skill their skill file names (#2145, docs/diegetics-map.md § 3.3): wrenching a wire's side
 * and throwing a tripped breaker back (Engineering: "wiring, driving machines and wrenching broken ones back"), turning
 * a factory port and walking into a finished factory (Engineering: "building machines"), harvesting a field kept
 * watered in a dry place (Hydrology), and a deal at a market stall or trade post (Trade). Amounts are rows in
 * {@code exile/act_xp/exile_core.json}; repeatable verbs are rationed ({@link NicheActs#rationed}) so a wrench spun
 * in place or a buy-and-sell-back loop can't farm them.
 */
public final class HandActs {
    public static final ResourceLocation WIRE_MODE = act("wire_mode"), BREAKER_RESET = act("breaker_reset"),
            FACTORY_PORT = act("factory_port"), FACTORY_ENTER = act("factory_enter"),
            FIELD_WATERED = act("field_watered"), TRADE = act("trade");

    /** Ticks between two paid uses of one repeatable verb by one player. */
    static final long WIRE_GAP = 100, BREAKER_GAP = 200, PORT_GAP = 100, HARVEST_GAP = 40, TRADE_GAP = 40;

    private HandActs() {}

    private static ResourceLocation act(String name) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name); }

    @Nullable
    private static ServerPlayer real(Player player) { return NicheActs.real(player) ? (ServerPlayer) player : null; }

    private static void pay(Player player, ResourceLocation act, String ration, long gap, int level) {
        ServerPlayer p = real(player);
        if (p != null && NicheActs.rationed(p, ration, gap)) ActXpTable.award(p, act, null, level);
    }

    /** A wire's side turned to another mode with a wrench. */
    public static void wireTurned(Player player) { pay(player, WIRE_MODE, "wire_mode", WIRE_GAP, 0); }

    /** A tripped breaker's handle thrown back by hand. Opening a closed one by hand pays nothing. */
    public static void breakerReset(Player player) { pay(player, BREAKER_RESET, "breaker_reset", BREAKER_GAP, 0); }

    /** A factory port's role turned with a wrench. */
    public static void portTurned(Player player) { pay(player, FACTORY_PORT, "factory_port", PORT_GAP, 0); }

    /** The first walk into a finished factory at {@code controller}, once per factory. */
    public static void factoryEntered(Player player, BlockPos controller) {
        ServerPlayer p = real(player);
        if (p != null && NicheMakes.firstTime(p, "factories", controller.toShortString()))
            ActXpTable.award(p, FACTORY_ENTER, null, 0);
    }

    /** A ripe crop harvested from a field kept watered in a dry place ({@code Irrigation.Field.WATERED}). */
    public static void fieldHarvested(Player player) { pay(player, FIELD_WATERED, "field_watered", HARVEST_GAP, 0); }

    /**
     * A deal at a market stall or trade post worth {@code garnets}: the level is the deal's order of magnitude
     * (1 for under 10 garnets, 2 under 100, and so on), so XP grows with the worth only by its log.
     */
    public static void traded(Player player, long garnets) {
        if (garnets <= 0) return;
        pay(player, TRADE, "trade", TRADE_GAP, level(garnets));
    }

    /** The order of magnitude of a positive worth: 1 below 10, 2 below 100, ... */
    static int level(long garnets) { return garnets <= 0 ? 0 : (int) Math.floor(Math.log10(garnets)) + 1; }
}
