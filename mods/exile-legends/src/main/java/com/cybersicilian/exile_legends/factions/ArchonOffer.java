package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_frontier.boss.cannon.CannonShot;
import com.cybersicilian.exile_frontier.boss.cannon.StellarCannonFiredEvent;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The Archon's offer (#3346, docs/factions.md band V of the Vigil, "The shot"): a character who took the Vigil's
 * {@code charge} ending ({@link OrderLineAdapter#ending}) gets, once the Stellar Cannon has fired
 * ({@link StellarCannonFiredEvent}; or, for one who charged it later or was away, the world flag {@link CannonShot#FLAG}
 * checked every half minute) and the world has not ended, one letter from the Archon offering what the Vigil wanted
 * and naming the Wake Hall as where to hear it. The scene there, and the Archon himself, are the bosses thread's
 * (docs/lore/history.md: the twelfth pod); this is only the offer.
 */
public final class ArchonOffer {
    /** The Vigil's band-V beat and the ending that earns the offer (legends/orders/vigil.json). */
    public static final String BEAT = "shot", CHARGE = "charge";
    private static final String SENT = "exile_legends.archon_offer";
    private static final String KEY = "exile_legends.vigil.archon.";

    private ArchonOffer() {}

    static void register(IEventBus game) {
        game.addListener(ArchonOffer::onFired);
        game.addListener(ArchonOffer::onTick);
    }

    static void onFired(StellarCannonFiredEvent event) {
        for (ServerPlayer player : event.level().getServer().getPlayerList().getPlayers()) offer(player);
    }

    static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 600 != 0) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) offer(player);
    }

    /** Sends the offer if the Cannon has fired, this character charged it, and it was not sent before. */
    public static boolean offer(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null || !FoundryData.get(server).hasFlag(CannonShot.FLAG)) return false;
        if (!CHARGE.equals(OrderLineAdapter.ending(player, VigilHooks.VIGIL, BEAT).orElse(""))) return false;
        String me = Characters.id(player).toString();
        CompoundTag sent = player.getPersistentData().getCompound(SENT);
        if (sent.getBoolean(me)) return false;
        Words.letter(player, Component.translatable(KEY + "title").getString(),
                Component.translatable(KEY + "from").getString(), Component.translatable(KEY + "body"));
        sent.putBoolean(me, true);
        player.getPersistentData().put(SENT, sent);
        return true;
    }
}
