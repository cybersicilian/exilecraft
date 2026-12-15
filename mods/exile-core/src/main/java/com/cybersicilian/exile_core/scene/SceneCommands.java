package com.cybersicilian.exile_core.scene;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /exile scene} (operators): {@code play <id> [targets]} plays a scene where each target stands, whole, as if
 * unseen, so it can be tuned and filmed (with no targets, to the audience the scene's file names, around whoever
 * ran it; a group scene plays once for all the targets together); {@code forget [targets]} clears what they've seen; {@code list} names them.
 */
final class SceneCommands {
    private SceneCommands() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("exile")
                .then(Commands.literal("scene").requires(src -> src.hasPermission(2))
                        .then(Commands.literal("play").then(Commands.argument("id", ResourceLocationArgument.id())
                                .suggests((c, b) -> SharedSuggestionProvider.suggestResource(Scenes.ids(), b))
                                .executes(c -> {
                                    ServerPlayer self = c.getSource().getPlayerOrException();
                                    return play(c, Scenes.audience(ResourceLocationArgument.getId(c, "id"),
                                            self.serverLevel(), Scenes.Anchor.of(self), self, null));
                                })
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(c -> play(c, EntityArgument.getPlayers(c, "targets"))))))
                        .then(Commands.literal("forget")
                                .executes(c -> forget(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(c -> forget(c.getSource(), EntityArgument.getPlayers(c, "targets")))))
                        .then(Commands.literal("list").executes(c -> list(c.getSource()))))));
    }

    private static int play(CommandContext<CommandSourceStack> c, Collection<ServerPlayer> targets)
            throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(c, "id");
        if (!Scenes.exists(id)) {
            c.getSource().sendFailure(Component.translatable("exile_core.scene.unknown", id.toString()));
            return 0;
        }
        int n = 0;
        targets.forEach(p -> Scenes.forgetOne(p, id));
        if (Scenes.groupScene(id)) {
            // A group scene plays once, where whoever ran the command stands (else the first target), to all of them.
            ServerPlayer at = c.getSource().getPlayer() != null ? c.getSource().getPlayer() : targets.iterator().next();
            if (Scenes.play(id, Scenes.Anchor.of(at), targets, null) > 0) n = targets.size();
        } else {
            for (ServerPlayer p : targets) {
                if (Scenes.play(id, Scenes.Anchor.of(p), List.of(p), null) > 0) n++;
            }
        }
        int played = n;
        c.getSource().sendSuccess(() -> Component.translatable("exile_core.scene.played", id.toString(), played), true);
        return n;
    }

    private static int forget(CommandSourceStack src, Collection<ServerPlayer> targets) {
        targets.forEach(Scenes::forget);
        src.sendSuccess(() -> Component.translatable("exile_core.scene.forgot", targets.size()), true);
        return targets.size();
    }

    private static int list(CommandSourceStack src) {
        String all = Scenes.ids().stream().map(ResourceLocation::toString).sorted().collect(Collectors.joining(", "));
        src.sendSuccess(() -> Component.translatable("exile_core.scene.list", all.isEmpty() ? "-" : all), false);
        return Scenes.ids().size();
    }
}
