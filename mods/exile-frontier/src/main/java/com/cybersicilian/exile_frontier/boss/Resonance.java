package com.cybersicilian.exile_frontier.boss;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The world's Resonance mode, the pack's difficulty setting. Each step changes how boss fights play rather than
 * only their numbers:
 * <ul>
 *   <li>{@link Mode#STANDARD}: the fights as written.</li>
 *   <li>{@link Mode#DISSONANT}: every boss gains a third phase, at a quarter health, with new attacks.</li>
 *   <li>{@link Mode#HOLLOW}: Dissonant, and each boss learns one counter to how you fight it.</li>
 * </ul>
 * The mode can be raised at any time and lowered only while no boss has fallen since the last change, so a
 * group can't drop it for one hard fight and raise it again. The group sets it at the Wake Hall's Resonance panel
 * ({@link ResonancePanelBlock}); operators can also use {@code /resonance <mode>}. Boss bars name the mode.
 * Dissonant and Hollow also turn on Exile Core's Adrenaline meter (its {@code exileAdrenaline} game rule).
 */
public final class Resonance extends SavedData {
    private static final String NAME = "exile_frontier_resonance";

    public enum Mode {
        STANDARD, DISSONANT, HOLLOW;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public Component label() {
            return Component.translatable("exile_frontier.resonance." + id());
        }
    }

    private Mode mode = Mode.STANDARD;
    /** A boss has fallen since the mode last changed, so it can't be lowered. */
    private boolean locked;

    public static Resonance get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Resonance::new, Resonance::load, null), NAME);
    }

    /** The current mode, or Standard when there's no server (client-side calls). */
    public static Mode mode(MinecraftServer server) {
        return server == null ? Mode.STANDARD : get(server).mode;
    }

    /** At least Dissonant: bosses have a third phase. */
    public static boolean dissonant(MinecraftServer server) {
        return mode(server).compareTo(Mode.DISSONANT) >= 0;
    }

    /** Hollow: bosses learn a counter. */
    public static boolean hollow(MinecraftServer server) {
        return mode(server) == Mode.HOLLOW;
    }

    /** Suffix of a boss's kill flag for its first kill in Dissonant or Hollow, read by its Dissonant-only drop. */
    public static final String DISSONANT_KILL = "/dissonant";

    /**
     * {@link #bossFell(MinecraftServer)} for a boss with a kill flag: in Dissonant or Hollow it also sets
     * {@code flag + "/dissonant"}, so the boss's loot table can tell its first Dissonant kill from a repeat (#1019).
     * Call it after {@code super.die}, as the plain flag is, so the kill being looted still reads as the first.
     */
    public static void bossFell(MinecraftServer server, String flag) {
        if (dissonant(server)) com.cybersicilian.exile_frontier.foundry.FoundryData.get(server).setFlag(flag + DISSONANT_KILL);
        bossFell(server);
    }

    /** Called when any Frontier boss dies: the mode can no longer be lowered until it next changes. */
    public static void bossFell(MinecraftServer server) {
        Resonance r = get(server);
        if (!r.locked) {
            r.locked = true;
            r.setDirty();
        }
    }

    public Mode current() {
        return mode;
    }

    /** The next mode up, wrapping from Hollow back to Standard (the panel's one press). */
    public static Mode next(Mode from) {
        Mode[] all = Mode.values();
        return all[(from.ordinal() + 1) % all.length];
    }

    /**
     * Changes the world's mode and tells everyone, as the panel and the command both do. False (and nothing
     * changes) when the change would lower the mode after a boss has fallen.
     */
    public static boolean set(MinecraftServer server, Mode to) {
        if (!get(server).change(to)) {
            return false;
        }
        applyAdrenaline(server, to);
        server.getPlayerList().broadcastSystemMessage(Component.translatable(
                "exile_frontier.resonance.set." + to.id()), false);
        return true;
    }

    /** A boss bar's title: the boss's name, with the mode after it in Dissonant and Hollow. */
    public static Component barName(net.minecraft.world.entity.Entity boss) {
        Mode m = mode(boss.level().getServer());
        return m == Mode.STANDARD ? boss.getDisplayName()
                : Component.translatable("exile_frontier.resonance.bar", boss.getDisplayName(), m.label());
    }

    /** True if the change is allowed (and made). */
    boolean change(Mode to) {
        if (to.compareTo(mode) < 0 && locked) {
            return false;
        }
        if (to != mode) {
            mode = to;
            locked = false;
            setDirty();
        }
        return true;
    }

    /** Exile Core's Adrenaline meter is on in Dissonant and Hollow worlds. */
    static void applyAdrenaline(MinecraftServer server, Mode mode) {
        server.getGameRules().getRule(com.cybersicilian.exile_core.adrenaline.Adrenaline.RULE)
                .set(mode.compareTo(Mode.DISSONANT) >= 0, server);
    }

    private static Resonance load(CompoundTag tag, HolderLookup.Provider registries) {
        Resonance r = new Resonance();
        try {
            r.mode = Mode.valueOf(tag.getString("Mode").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            r.mode = Mode.STANDARD;
        }
        r.locked = tag.getBoolean("Locked");
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("Mode", mode.id());
        tag.putBoolean("Locked", locked);
        return tag;
    }

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("resonance")
                .executes(ctx -> {
                    Resonance r = get(ctx.getSource().getServer());
                    ctx.getSource().sendSuccess(() -> Component.translatable("exile_frontier.resonance.current",
                            r.mode.label()), false);
                    return r.mode.ordinal();
                })
                .then(Commands.argument("mode", StringArgumentType.word())
                        .requires(src -> src.hasPermission(2))
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                Arrays.stream(Mode.values()).map(Mode::id), builder))
                        .executes(ctx -> {
                            String raw = StringArgumentType.getString(ctx, "mode");
                            Mode to = Arrays.stream(Mode.values()).filter(m -> m.id().equals(raw)).findFirst()
                                    .orElse(null);
                            if (to == null) {
                                ctx.getSource().sendFailure(Component.translatable(
                                        "exile_frontier.resonance.unknown", raw));
                                return 0;
                            }
                            if (!set(ctx.getSource().getServer(), to)) {
                                ctx.getSource().sendFailure(Component.translatable(
                                        "exile_frontier.resonance.locked"));
                                return 0;
                            }
                            return 1;
                        })));
    }
}
