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
        ServerPlayer p = c.getSource().getPlayerOrException();
        ServerLevel level = p.serverLevel();
        String id = StringArgumentType.getString(c, "id");
        Call call = BossCalls.get(id);
        if (call == null) return fail(c, "No boss is called " + id + ". /exile boss lists them.");
        if (call.dimension() != null && level.dimension() != call.dimension()) {
            return fail(c, call.name() + " is called in " + call.dimension().location().getPath().replace('_', ' ')
                    + "; you are in " + level.dimension().location().getPath().replace('_', ' ') + ".");
        }
        BlockPos at = p.blockPosition();
        if (call.needs(Need.OPEN_SKY) && !level.canSeeSky(at.above())) {
            return fail(c, call.name() + " needs open sky over you.");
        }
        if (call.needs(Need.NIGHT) && !LocalSky.nightAt(level, at) && !LocalSky.bringNight(level, at)) {
            return fail(c, "No night comes here within a day (a polar summer): call " + call.name() + " further from the pole.");
        }
        if (trial) {
            TrialActions.immortal(p, true);
            TrialActions.record(p, true);
        }
        // the storm first, so a boss that checks its sky on its first tick (the Orrery) arrives into it
        if (call.needs(Need.THUNDER) && !Sky.thunderingAt(level, at)) Sky.summonThunder(level, at);
        Called called = call.caller().call(level, p);
        LivingEntity boss = called.boss();
        if (boss == null) return fail(c, called.why().isEmpty() ? call.name() + " could not be called here." : called.why());
        if (call.needs(Need.THUNDER) && !Sky.thunderingAt(level, boss.blockPosition())) {
            Sky.summonThunder(level, boss.blockPosition());
        }
        if (call.needs(Need.NIGHT) || call.needs(Need.THUNDER)) HELD.put(boss.getUUID(), new Hold(level.dimension(), call));
        String held = held(call);
        c.getSource().sendSuccess(() -> Component.literal("Called " + call.name() + "." + (held.isEmpty() ? "" : " Holding " + held
                + " while it lives.") + (trial ? " Trial: immortal and recording." : "")), true);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> c) {
        MinecraftServer server = c.getSource().getServer();
        int gone = 0;
        for (Map.Entry<UUID, Hold> e : new ArrayList<>(HELD.entrySet())) {
            ServerLevel level = server.getLevel(e.getValue().level());
            Entity boss = level == null ? null : level.getEntity(e.getKey());
            if (boss != null && boss.isAlive()) {
                let(level, boss.blockPosition(), e.getValue().call());
                boss.discard();
                gone++;
            }
        }
        HELD.clear();
        int n = gone;
        c.getSource().sendSuccess(() -> Component.literal(n == 0 ? "No called boss was held." : "Sent away " + n
                + " called boss" + (n == 1 ? "" : "es") + "; the sky is let go."), true);
        return n;
    }

    /** Every second: the night and the storm hold over each called boss; a fallen or vanished one lets them go. */
    static void tick(MinecraftServer server) {
        if (HELD.isEmpty() || server.getTickCount() % 20 != 0) return;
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
        if (call.dimension() != null) words.add("in " + call.dimension().location().getPath().replace('_', ' '));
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
