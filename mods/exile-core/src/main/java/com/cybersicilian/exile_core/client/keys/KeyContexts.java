package com.cybersicilian.exile_core.client.keys;

import com.cybersicilian.exile.rules.keys.KeyArbiter;
import com.cybersicilian.exile.rules.keys.KeyRules;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.blaze3d.platform.InputConstants;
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
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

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
    private static boolean checkedDefaults;
    private static Screen lastScreen;
    private static boolean refreshing;
    private static PlayerKeyWorld world;
    /**
     * Last tick's inputs to the arbiter, per binding (index in {@code options.keyMappings}): whether it was live, its
     * key, modifier and context. The arbiter only runs again when one of them changes or the rules do ({@link #dirty}):
     * the inputs barely change from tick to tick, and rebuilding every claim, key slot and map each tick was 3% of
     * the render thread's allocation in the 1 Dec perf tour.
     */
    private static boolean[] lastLive = new boolean[0];
    private static InputConstants.Key[] lastKey = new InputConstants.Key[0];
    private static KeyModifier[] lastModifier = new KeyModifier[0];
    private static ContextualConflict[] lastContext = new ContextualConflict[0];
    private static boolean dirty = true;

    private KeyContexts() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener(new KeyRuleLoader()));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre e) -> {
            Minecraft mc = Minecraft.getInstance();
            // Wait for options and the initial resource reload. Never redo the migration on F3+T.
            if (!checkedDefaults && mc.getOverlay() == null && !CONTEXTS.isEmpty()) {
                checkedDefaults = true;
                if (KeyMoves.upgrade(mc.options)) {
                    dirty = true;
                    KeyReport.write(mc.options.keyMappings, CONTEXTS);
                }
            }
            refresh();
        });
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent e) -> PlayerKeyWorld.forgetItems());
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
        PlayerKeyWorld.forgetItems();
        dirty = true;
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
            KeyMapping[] mappings = mc.options.keyMappings;
            if (BY_NAME.size() != mappings.length) install();
            if (world == null) world = new PlayerKeyWorld(mc, BY_NAME);
            if (lastLive.length != mappings.length) resize(mappings.length);
            boolean changed = dirty;
            for (int i = 0; i < mappings.length; i++) {
                KeyMapping m = mappings[i];
                ContextualConflict c = m.getKeyConflictContext() instanceof ContextualConflict cc ? cc : null;
                boolean live = c != null && c.original.isActive() && c.when().test(world);
                InputConstants.Key key = m.getKey();
                KeyModifier modifier = m.getKeyModifier();
                if (live != lastLive[i] || key != lastKey[i] || modifier != lastModifier[i] || c != lastContext[i]) {
                    lastLive[i] = live;
                    lastKey[i] = key;
                    lastModifier[i] = modifier;
                    lastContext[i] = c;
                    changed = true;
                }
            }
            if (changed) arbitrate();
            dirty = false;
            lastScreen = mc.screen;
            fresh = true;
        } catch (RuntimeException ex) {
            ExileCore.LOGGER.error("Contextual keys failed; every binding is live this tick", ex);
            winners = Set.copyOf(CONTEXTS.keySet());
            dirty = true;
        } finally {
            refreshing = false;
        }
    }

    /** Hands each key to its strongest live claim, from last tick's recorded inputs, and releases the bindings that lost. */
    private static void arbitrate() {
        List<KeyArbiter.Claim> claims = new ArrayList<>(lastContext.length);
        for (int i = 0; i < lastContext.length; i++) {
            ContextualConflict c = lastContext[i];
            if (c == null) continue;
            claims.add(new KeyArbiter.Claim(c.binding, lastKey[i].getName(), lastModifier[i].name(), c.priority(), lastLive[i]));
        }
        Set<String> before = winners;
        winners = KeyArbiter.winners(claims);
        for (String lost : before) {
            KeyMapping m = BY_NAME.get(lost);
            if (m != null && !winners.contains(lost)) m.setDown(false);
        }
    }

    private static void resize(int n) {
        lastLive = new boolean[n];
        lastKey = new InputConstants.Key[n];
        lastModifier = new KeyModifier[n];
        lastContext = new ContextualConflict[n];
        dirty = true;
    }
}
