package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile.rules.units.XpPrice;
import com.cybersicilian.exile_core.character.CharacterVerbs;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.compat.XpBridge;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * XP costs paid in Resonance (#142; design: What the pack removes). The pack has no XP (Core's VanillaXpRemoval), so a
 * screen that charges levels (the enchanting table, the anvil, Apotheosis' reforging and augmenting) could never be
 * paid. While a player has a screen in {@code #exile_tinkers:resonance_paid} open, Core's {@link XpBridge} stands
 * aside and this lends them the levels their Resonance buys ({@link XpPrice}), so the screen's own checks and labels
 * work unchanged. Every charge the screen makes is taken from {@link ResonancePool} and the levels lent again from what
 * is left: level and point charges arrive as XP events (cancelled here, so XP is never really given or taken), and
 * vanilla's table, which lowers the level directly, is caught on the next tick. Closing the screen, logging out or the
 * screen going away any other way zeroes the bar and closes the bridge. Server side only; creative players are not
 * charged by these screens, so they are not lent anything. A Runehand's whole bar stands behind what they buy and none
 * of it is spent (docs/characters.md).
 *
 * <p>Liquid XP needs nothing here: Create: Enchantment Industry's experience fluid is Liquid Resonance (decision R10,
 * Core's {@code LiquidResonance}).
 */
public final class ResonanceCosts {
    public static final TagKey<MenuType<?>> PAID = TagKey.create(Registries.MENU, ExileTinkers.id("resonance_paid"));

    private record Lend(AbstractContainerMenu menu, int levels) {}

    private static final Map<UUID, Lend> LENT = new ConcurrentHashMap<>();

    private ResonanceCosts() {
    }

    public static void register(IEventBus game) {
        game.addListener((PlayerContainerEvent.Open e) -> {
            if (e.getEntity() instanceof ServerPlayer player) open(player, e.getContainer());
        });
        game.addListener((PlayerContainerEvent.Close e) -> {
            if (e.getEntity() instanceof ServerPlayer player) settle(player);
        });
        game.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player) settle(player);
        });
        game.addListener((PlayerTickEvent.Post e) -> {
            if (!LENT.isEmpty() && e.getEntity() instanceof ServerPlayer player) tick(player);
        });
        game.addListener((PlayerXpEvent.XpChange e) -> charged(e, e.getEntity(), XpPrice.forPoints(-e.getAmount())));
        game.addListener((PlayerXpEvent.LevelChange e) -> charged(e, e.getEntity(), XpPrice.forLevels(-e.getLevels())));
    }

    /** Whether the menu's screen is paid in Resonance. */
    static boolean paid(AbstractContainerMenu menu) {
        try {
            return BuiltInRegistries.MENU.wrapAsHolder(menu.getType()).is(PAID);
        } catch (UnsupportedOperationException noType) {
            return false;
        }
    }

    static void open(ServerPlayer player, AbstractContainerMenu menu) {
        settle(player);
        if (player.getAbilities().instabuild || player.isSpectator() || !paid(menu)) return;
        XpBridge.begin(player);
        lend(player, menu);
    }

    /** Called each tick while lent: catches direct level changes and follows the Resonance held. */
    static void tick(ServerPlayer player) {
        Lend lend = LENT.get(player.getUUID());
        if (lend == null) return;
        if (player.containerMenu != lend.menu()) {
            settle(player);
            return;
        }
        if (player.experienceLevel == lend.levels() && lend.levels() == XpPrice.lendLevels(held(player))) {
            return;
        }
        pay(player, XpPrice.forLevels(lend.levels() - player.experienceLevel));
        lend(player, lend.menu());
    }

    /** Charges what the screen took since the last lend, then zeroes the bar and closes the bridge. */
    static void settle(ServerPlayer player) {
        Lend lend = LENT.remove(player.getUUID());
        if (lend == null) return;
        pay(player, XpPrice.forLevels(lend.levels() - player.experienceLevel));
        setLevels(player, 0);
        XpBridge.end(player);
    }

    private static void charged(ICancellableEvent event, Player entity, int r) {
        if (!(entity instanceof ServerPlayer player)) return;
        Lend lend = LENT.get(player.getUUID());
        if (lend == null) return;
        event.setCanceled(true);
        pay(player, r);
        lend(player, lend.menu());
    }

    private static void lend(ServerPlayer player, AbstractContainerMenu menu) {
        int levels = XpPrice.lendLevels(held(player));
        setLevels(player, levels);
        LENT.put(player.getUUID(), new Lend(menu, levels));
    }

    private static void setLevels(ServerPlayer player, int levels) {
        player.experienceProgress = 0f;
        player.totalExperience = (int) Math.min(Integer.MAX_VALUE, XpPrice.pointsForLevel(levels));
        player.setExperienceLevels(levels); // marks the bar for resending
    }

    /** What the screens see the player hold: their Resonance, or a Runehand's whole bar, which they never spend. */
    private static int held(ServerPlayer player) {
        return Characters.has(player, CharacterVerbs.RUNE_HAND) ? ResonancePool.capacity(player) : ResonancePool.amount(player);
    }

    private static void pay(ServerPlayer player, int r) {
        if (r > 0 && !Characters.has(player, CharacterVerbs.RUNE_HAND)) {
            double off = Math.min(0.9, com.cybersicilian.exile_core.skills.ExileSkills.bonus(player, "enchanting.cost"));
            int due = off > 0 ? Math.max(1, (int) Math.round(r * (1.0 - off))) : r;
            ResonancePool.spend(player, Math.min(due, ResonancePool.amount(player)));
        }
    }
}
