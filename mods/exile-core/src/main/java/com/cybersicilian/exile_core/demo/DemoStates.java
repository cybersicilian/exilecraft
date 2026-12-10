package com.cybersicilian.exile_core.demo;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.continence.ContinenceEvents;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.fishing.NightLines;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /exile demo_state <name>} (operators): sets up the state a process test kit's datapack can't (#2564). A kit
 * ({@code /function diegetics:process/<key>}, tools/diegetics/processes.json) places blocks and gives items; what
 * needs code (a sapper at work, a perk, a filled need, townsfolk, a death record, a loot table) is a named state here,
 * run from the kit's {@code commands} as the player where they stand.
 *
 * <p>Each mod adds its own states with {@link #register} (Core: perks and needs; Commons: townsfolk and a stocked
 * stall; Legends: raiders, tolls, burials and memorial events; Frontier: the corpse). A state works on the player and
 * the blocks the kit set before them; it finds those with {@link #near}, so the kit's heading doesn't matter.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class DemoStates {
    /** How far from the player a state looks for the kit's blocks. */
    public static final int REACH = 12;

    /** One piece of state, set for the player who runs it. */
    @FunctionalInterface
    public interface State {
        Result set(ServerPlayer player);
    }

    /** What a state did, or why it couldn't. */
    public record Result(boolean ok, String text) {
        public static Result ok(String text) { return new Result(true, text); }

        public static Result no(String text) { return new Result(false, text); }
    }

    private static final Map<String, State> STATES = new ConcurrentSkipListMap<>();

    static {
        register("night_lines", p -> {
            ExileXp.of(p).progress().restorePerk(NightLines.NODE);
            Ledger.syncHud(p, true);
            return Result.ok("You have the Night Lines perk.");
        });
        register("need_to_go", p -> {
            var cfg = ContinenceEvents.CFG;
            ContinenceEvents.state(p).set(Math.min(0.99, Math.max(cfg.needAt(), cfg.minimumToGo())));
            ContinenceEvents.update(p);
            return Result.ok("You need to go.");
        });
    }

    private DemoStates() {}

    /** Adds a state; a second one under the same name replaces the first. */
    public static void register(String name, State state) {
        STATES.put(name, state);
    }

    public static Set<String> names() {
        return STATES.keySet();
    }

    /** The nearest block within {@link #REACH} of the player that matches, or empty. */
    public static Optional<BlockPos> near(ServerPlayer p, Predicate<BlockState> wanted) {
        BlockPos at = p.blockPosition();
        return BlockPos.betweenClosedStream(at.offset(-REACH, -4, -REACH), at.offset(REACH, 4, REACH))
                .filter(pos -> wanted.test(p.serverLevel().getBlockState(pos)))
                .map(BlockPos::immutable)
                .min(Comparator.comparingDouble(pos -> pos.distSqr(at)));
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("exile").then(Commands.literal("demo_state").requires(s -> s.hasPermission(2))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(names(), b))
                        .executes(DemoStates::run))));
    }

    private static int run(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String name = StringArgumentType.getString(c, "name");
        State state = STATES.get(name);
        Result said = state == null ? Result.no("No demo state " + name + ". Known: " + String.join(", ", names()) + ".")
                : state.set(p);
        if (!said.ok()) {
            c.getSource().sendFailure(Component.literal(said.text()));
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.literal(said.text()), false);
        return 1;
    }
}
