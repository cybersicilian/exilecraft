package io.github.stainlessstasis.manifold.research;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * {@code /manifold research}: what the world researches, and an operator's queue (#1145). Players queue from the
 * Ledger once its research page lands; until then this is the queue's one door.
 */
public final class ResearchCommands {
    private ResearchCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("manifold")
                .then(Commands.literal("research")
                        .executes(ResearchCommands::status)
                        .then(Commands.literal("queue").requires(s -> s.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.argument("technology", ResourceLocationArgument.id())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggestResource(ManifoldTechnologies.all().keySet(), b))
                                        .executes(ResearchCommands::queue)))
                        .then(Commands.literal("grant").requires(s -> s.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.argument("technology", ResourceLocationArgument.id())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggestResource(ManifoldTechnologies.all().keySet(), b))
                                        .executes(ResearchCommands::grant)))));
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        ResearchQueue state = ManifoldResearch.get(ctx.getSource().getServer()).state();
        ResourceLocation head = state.head(ManifoldTechnologies::get);
        StringBuilder text = new StringBuilder("Research: ").append(state.done().size()).append(" of ")
                .append(ManifoldTechnologies.all().size()).append(" done");
        if (head != null) {
            Technology tech = ManifoldTechnologies.get(head);
            text.append("; now ").append(head).append(" ").append(state.units(head)).append("/")
                    .append(tech == null ? 0 : tech.count());
        }
        List<ResourceLocation> queue = state.queue();
        if (!queue.isEmpty()) text.append("; queued ").append(queue);
        if (!state.bank().isEmpty()) text.append("; kits banked ").append(state.bank());
        ctx.getSource().sendSuccess(() -> Component.literal(text.toString()), false);
        return state.done().size();
    }

    private static int queue(CommandContext<CommandSourceStack> ctx) {
        ResourceLocation id = ResourceLocationArgument.getId(ctx, "technology");
        List<ResourceLocation> added = ManifoldResearch.get(ctx.getSource().getServer()).enqueue(ctx.getSource().getServer(), id);
        if (added.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal(id + " is unknown, done or already queued"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Queued " + added), true);
        return added.size();
    }

    private static int grant(CommandContext<CommandSourceStack> ctx) {
        ResourceLocation id = ResourceLocationArgument.getId(ctx, "technology");
        if (!ManifoldResearch.get(ctx.getSource().getServer()).grant(ctx.getSource().getServer(), id)) {
            ctx.getSource().sendFailure(Component.literal(id + " is unknown or already done"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Researched " + id), true);
        return 1;
    }
}
