package com.cybersicilian.exile_core.character;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * One-pattern sleepers (docs/characters.md § One-pattern sleepers, #2193): a box on the creation sheet, per character,
 * like Terraria's hardcore characters. Such a sleeper's first death is final. The death itself runs as any other (the
 * grave keeps the belongings, the Chronicle writes the line), but the pods don't rebuild that sleeper: on the respawn
 * the register lets it go and the body waits in the pod for a new one. Other characters on the server, and the
 * account's other sleepers, are untouched.
 */
final class OnePattern {
    private OnePattern() {}

    static void init(IEventBus game) {
        // Last, and only for a death nothing took back (a Grimalkin's life, a totem, a boss's mercy all cancel first).
        game.addListener(EventPriority.LOWEST, (LivingDeathEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer) && p.getData(Characters.DATA).onePattern) {
                p.getData(Characters.DATA).patternLost = true;   // kept through death and a relog on the death screen
            }
        });
        // After every other respawn handler (the pod's own wake, kits), so the newborn body starts empty.
        game.addListener(EventPriority.LOWEST, (PlayerEvent.PlayerRespawnEvent e) -> {
            if (!e.isEndConquered() && e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)
                    && p.getData(Characters.DATA).patternLost) {
                Sleepers.patternLost(p);
            }
        });
    }
}
