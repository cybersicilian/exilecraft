package com.cybersicilian.exile_core.client.keys;

import com.cybersicilian.exile.rules.keys.KeyArbiter;
import com.cybersicilian.exile.rules.keys.KeyRules;
import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Contextual key bindings for the whole pack (#205, #234). Modpacks put dozens of mods' keys on the same few letters;
 * NeoForge fires every binding on a pressed key whose context is live, so one press opens a spell wheel, a chisel
 * menu and a parkour move at once. Here every binding gets a {@link ContextualConflict}: the pack's rules
 * ({@link KeyRuleLoader}) say when a binding applies (holding its tool, riding its vehicle, falling) and how
 * strongly it claims its key, and each tick {@link KeyArbiter} hands every key to the strongest live claim. A key
 * means one thing at a time, and means the sensible thing for what the player is doing.
 *
 * <p>Works on the player's current keys, so rebinding in Controls keeps working. Limits: a mod that reads the
 * keyboard directly instead of through its KeyMapping is not covered; such mods are listed in
 * {@code pack/tools/keybinds/README.md}.
 */
public final class KeyContexts {
    private static KeyRules rules = KeyRules.EMPTY;
    private static final Map<String, KeyMapping> BY_NAME = new HashMap<>();
    private static final Map<String, ContextualConflict> CONTEXTS = new HashMap<>();
    private static Set<String> winners = Set.of();
    private static boolean fresh;
    private static Screen lastScreen;
    private static boolean refreshing;

    private KeyContexts() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener(new KeyRuleLoader()));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre e) -> refresh());
    }

    static void apply(KeyRules r) {
        rules = r;
        install();
        refresh();
        KeyReport.write(Minecraft.getInstance().options.keyMappings, CONTEXTS);
    }

    /** Wraps any binding whose context is not ours yet (new, or replaced by its mod), and re-reads every rule. */
    private static void install() {
        for (KeyMapping m : Minecraft.getInstance().options.keyMappings) {
            String name = m.getName();
            IKeyConflictContext current = m.getKeyConflictContext();
            ContextualConflict ours = CONTEXTS.get(name);
            if (ours == null || current != ours) {
                IKeyConflictContext original = current instanceof ContextualConflict c ? c.original : current;
                ours = new ContextualConflict(name, original, null);
                CONTEXTS.put(name, ours);
                m.setKeyConflictContext(ours);
            }
            ours.rule = rules.forBinding(name);
            BY_NAME.put(name, m);
        }
    }

    /** Whether a binding holds its key right now. Re-decided each tick, and at once when a screen opens or closes. */
    static boolean wins(String binding) {
        Minecraft mc = Minecraft.getInstance();
        if (!refreshing && (!fresh || mc.screen != lastScreen)) refresh();
        return winners.contains(binding);
    }

    private static void refresh() {
        Minecraft mc = Minecraft.getInstance();
        if (refreshing || mc.options == null) return;
        refreshing = true;
        try {
            if (BY_NAME.size() != mc.options.keyMappings.length) install();
            PlayerKeyWorld world = new PlayerKeyWorld(mc, BY_NAME);
            List<KeyArbiter.Claim> claims = new ArrayList<>(CONTEXTS.size());
            for (KeyMapping m : mc.options.keyMappings) {
                if (!(m.getKeyConflictContext() instanceof ContextualConflict c)) continue;
                boolean live = c.original.isActive() && c.when().test(world);
                claims.add(new KeyArbiter.Claim(c.binding, m.getKey().getName(), m.getKeyModifier().name(), c.priority(), live));
            }
            Set<String> before = winners;
            winners = KeyArbiter.winners(claims);
            for (String lost : before) {
                KeyMapping m = BY_NAME.get(lost);
                if (m != null && !winners.contains(lost)) m.setDown(false);
            }
            lastScreen = mc.screen;
            fresh = true;
        } catch (RuntimeException ex) {
            ExileCore.LOGGER.error("Contextual keys failed; every binding is live this tick", ex);
            winners = Set.copyOf(CONTEXTS.keySet());
        } finally {
            refreshing = false;
        }
    }
}
