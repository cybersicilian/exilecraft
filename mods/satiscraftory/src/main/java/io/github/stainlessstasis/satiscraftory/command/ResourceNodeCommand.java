package io.github.stainlessstasis.satiscraftory.command;

import com.jamming_dino.jd_resource_nodes.api.NodeFinder;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.Locale;

/**
 * {@code /findnode <kind>}: the five nearest known Resource Nodes nodes of a kind ({@code iron}, {@code tin}, ...), at
 * any distance, from Resource Nodes' node index (#1271). Operators only.
 */
@EventBusSubscriber(modid = Satiscraftory.MODID)
public class ResourceNodeCommand {

    private static final SuggestionProvider<CommandSourceStack> TYPE_SUGGESTIONS = (ctx, builder) ->
            SharedSuggestionProvider.suggest(NodeFinder.kinds().stream().map(NodeFinder.Kind::name), builder);

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("findnode")
                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("type", StringArgumentType.word())
                        .suggests(TYPE_SUGGESTIONS)
                        .executes(ResourceNodeCommand::execute)));
    }

    private static int execute(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String typeName = StringArgumentType.getString(context, "type");
        NodeFinder.Kind kind = NodeFinder.byName(typeName).orElse(null);
        if (kind == null) {
            context.getSource().sendFailure(Component.literal("Unknown resource node type: " + typeName));
            return 0;
        }

        ServerPlayer player = context.getSource().getPlayerOrException();
        BlockPos playerPos = player.blockPosition();
        List<NodeFinder.Found> matches = NodeFinder.nearest(player.serverLevel(), playerPos, 0, kind.item(), 5);

        if (matches.isEmpty()) {
            context.getSource().sendSuccess(() -> Component.literal("No known " + typeName + " nodes in this dimension"), false);
            return 0;
        }

        context.getSource().sendSuccess(() -> {
            StringBuilder string = new StringBuilder("Nearest " + typeName + " nodes:");
            for (NodeFinder.Found node : matches) {
                BlockPos pos = node.pos();
                string.append(String.format("\n %s, %s (%.0f blocks)", pos.toShortString(),
                        node.purity().name().toLowerCase(Locale.ROOT), Math.sqrt(pos.distSqr(playerPos))));
            }
            return Component.literal(string.toString());
        }, false);

        return matches.size();
    }
}
