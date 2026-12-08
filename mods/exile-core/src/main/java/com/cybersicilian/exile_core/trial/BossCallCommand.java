package com.cybersicilian.exile_core.trial;

import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.trial.BossCalls.Call;
import com.cybersicilian.exile_core.trial.BossCalls.Called;
import com.cybersicilian.exile_core.trial.BossCalls.Need;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/**
 * {@code /exile boss ...} (operators): calls a boss on the spot with the sky its summon asks for (#2695).
 * <pre>
 * /exile boss                  every boss that can be called, each a click
 * /exile boss &lt;id&gt;             call it here: night and a thunderstorm brought if it needs them, and held while it lives
 * /exile boss &lt;id&gt; trial       the same, with the trial's immortal and record switches on first
 * /exile boss clear            send away every boss called so, and let the sky go
 * </pre>
 * Place rules the sky can't fix (the Nether, open sky, a gel pool, Kaplan's keep) are checked and named, not faked.
 */
public final class BossCallCommand {
    private BossCallCommand() {}

    /** A called boss and the sky held for it, until it falls or leaves. */
    private record Hold(ResourceKey<Level> level, Call call) {}

    private static final Map<UUID, Hold> HELD = new LinkedHashMap<>();
    /** Every boss called so, sky or none, so Clear sends them all away (#2706). */
    private static final Map<UUID, ResourceKey<Level>> CALLED = new LinkedHashMap<>();

    private static final SuggestionProvider<CommandSourceStack> IDS = (c, b) ->
            SharedSuggestionProvider.suggest(BossCalls.all().stream().map(Call::id), b);

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("exile").then(Commands.literal("boss").requires(s -> s.hasPermission(2))
                .executes(BossCallCommand::list)
                .then(Commands.literal("clear").executes(BossCallCommand::clear))
                .then(Commands.argument("id", StringArgumentType.word()).suggests(IDS)
                        .executes(c -> call(c, false))
                        .then(Commands.literal("trial").executes(c -> call(c, true))))));
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        if (BossCalls.all().isEmpty()) return fail(c, "No boss can be called: none is registered.");
        MutableComponent line = Component.literal("Call a boss: ");
        boolean first = true;
        for (Call call : BossCalls.all()) {
            if (!first) line.append(Component.literal("  "));
            first = false;
            String cmd = "/exile boss " + call.id();
            line.append(Component.literal("[" + call.name() + "]").withStyle(s -> s.withColor(0xE0B050)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, cmd))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(cmd + needs(call))))));
        }
        c.getSource().sendSuccess(() -> line, false);
        return BossCalls.all().size();
    }

    private static int call(CommandContext<CommandSourceStack> c, boolean trial) throws CommandSyntaxException {
        TrialActions.Said said = summon(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "id"), trial);
        if (!said.ok()) return fail(c, said.text());
        c.getSource().sendSuccess(() -> Component.literal(said.text()), true);
        return 1;
    }

    /**
     * Calls boss {@code id} where {@code p} stands, the sky brought and held (and, with {@code trial}, immortal and
     * recording switched on first): the one path for the command and the trial screen's Bosses tab (#2706).
     */
    static TrialActions.Said summon(ServerPlayer p, String id, boolean trial) {
        ServerLevel level = p.serverLevel();
        Call call = BossCalls.get(id);
        if (call == null) return TrialActions.Said.no("No boss is called " + id + ". /exile boss lists them.");
        if (call.dimension() != null && level.dimension() != call.dimension()) {
            return TrialActions.Said.no(call.name() + " is called in " + place(call.dimension()) + "; you are in " + place(level.dimension()) + ".");
        }
        BlockPos at = p.blockPosition();
        if (call.needs(Need.OPEN_SKY) && !level.canSeeSky(at.above())) return TrialActions.Said.no(call.name() + " needs open sky over you.");
        if (call.needs(Need.NIGHT) && !LocalSky.nightAt(level, at) && !LocalSky.bringNight(level, at)) {
            return TrialActions.Said.no("No night comes here within a day (a polar summer): call " + call.name() + " further from the pole.");
        }
        if (trial) {
            TrialActions.immortal(p, true);
            TrialActions.record(p, true);
        }
        // the storm first, so a boss that checks its sky on its first tick (the Orrery) arrives into it
        if (call.needs(Need.THUNDER) && !Sky.thunderingAt(level, at)) Sky.summonThunder(level, at);
        Called called = call.caller().call(level, p);
        LivingEntity boss = called.boss();
        if (boss == null) return TrialActions.Said.no(called.why().isEmpty() ? call.name() + " could not be called here." : called.why());
        if (call.needs(Need.THUNDER) && !Sky.thunderingAt(level, boss.blockPosition())) {
            Sky.summonThunder(level, boss.blockPosition());
        }
        if (call.needs(Need.NIGHT) || call.needs(Need.THUNDER)) HELD.put(boss.getUUID(), new Hold(level.dimension(), call));
        if (boss.tickCount == 0) CALLED.put(boss.getUUID(), level.dimension());   // made by this call: Kaplan, woken in his keep, stays
        String held = held(call);
        return TrialActions.Said.ok("Called " + call.name() + "." + (held.isEmpty() ? "" : " Holding " + held + " while it lives.")
                + (trial ? " Trial: immortal and recording." : ""));
    }

    private static int clear(CommandContext<CommandSourceStack> c) {
        TrialActions.Said said = clearAll(c.getSource().getServer());
        c.getSource().sendSuccess(() -> Component.literal(said.text()), true);
        return said.ok() ? 1 : 0;
    }

    /** Sends away every boss called so and lets their sky go: the command's {@code clear} and the Bosses tab's Clear. */
    static TrialActions.Said clearAll(MinecraftServer server) {
        int gone = 0;
        for (Map.Entry<UUID, ResourceKey<Level>> e : new ArrayList<>(CALLED.entrySet())) {
            ServerLevel level = server.getLevel(e.getValue());
            Entity boss = level == null ? null : level.getEntity(e.getKey());
            if (boss != null && boss.isAlive()) {
                Hold hold = HELD.get(e.getKey());
                if (hold != null) let(level, boss.blockPosition(), hold.call());
                boss.discard();
                gone++;
            }
        }
        HELD.clear();
        CALLED.clear();
        int n = gone;
        return n == 0 ? TrialActions.Said.no("No called boss is here to send away.")
                : TrialActions.Said.ok("Sent away " + n + " called boss" + (n == 1 ? "" : "es") + "; the sky is let go.");
    }

    /** Called bosses still standing, for the Bosses tab's Clear. */
    static int standing(MinecraftServer server) {
        int n = 0;
        for (Map.Entry<UUID, ResourceKey<Level>> e : CALLED.entrySet()) {
            ServerLevel level = server.getLevel(e.getValue());
            Entity boss = level == null ? null : level.getEntity(e.getKey());
            if (boss != null && boss.isAlive()) n++;
        }
        return n;
    }

    private static String place(ResourceKey<Level> dimension) {
        return dimension.location().getPath().replace('_', ' ');
    }

    /** Every second: the night and the storm hold over each called boss; a fallen or vanished one lets them go. */
    static void tick(MinecraftServer server) {
        if ((HELD.isEmpty() && CALLED.isEmpty()) || server.getTickCount() % 20 != 0) return;
        CALLED.entrySet().removeIf(e -> {
            ServerLevel l = server.getLevel(e.getValue());
            Entity b = l == null ? null : l.getEntity(e.getKey());
            return b == null || !b.isAlive();
        });
        for (Iterator<Map.Entry<UUID, Hold>> it = HELD.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Hold> e = it.next();
            Hold hold = e.getValue();
            ServerLevel level = server.getLevel(hold.level());
            Entity boss = level == null ? null : level.getEntity(e.getKey());
            if (!(boss instanceof LivingEntity living) || !living.isAlive()) {
                it.remove(); // the storm it brought blows itself out; the clock runs on as it is
                continue;
            }
            BlockPos at = boss.blockPosition();
            if (hold.call().needs(Need.NIGHT) && !LocalSky.nightAt(level, at)) LocalSky.bringNight(level, at);
            if (hold.call().needs(Need.THUNDER) && !Sky.thunderingAt(level, at)) Sky.summonThunder(level, at);
        }
    }

    /** The server stops: nothing is held into the next. */
    static void reset() {
        HELD.clear();
        CALLED.clear();
    }

    /** Lets the sky go over a boss sent away: the storm brought for it is cleared. */
    private static void let(ServerLevel level, BlockPos at, Call call) {
        if (call.needs(Need.THUNDER)) Sky.clearStorms(level, at);
    }

    private static String held(Call call) {
        List<String> words = new ArrayList<>();
        if (call.needs(Need.NIGHT)) words.add("the night");
        if (call.needs(Need.THUNDER)) words.add("a thunderstorm");
        return String.join(" and ", words);
    }

    private static String needs(Call call) {
        List<String> words = new ArrayList<>();
        if (call.dimension() != null) words.add("in " + place(call.dimension()));
        if (call.needs(Need.NIGHT)) words.add("night (brought)");
        if (call.needs(Need.THUNDER)) words.add("thunderstorm (brought)");
        if (call.needs(Need.OPEN_SKY)) words.add("open sky");
        return words.isEmpty() ? "" : "\nNeeds: " + String.join(", ", words);
    }

    private static int fail(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendFailure(Component.literal(text));
        return 0;
    }
}
