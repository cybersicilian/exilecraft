package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile.rules.chemistry.Makeup;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /exile makeup [item]} (operators, #974): what an item is made of, as {@link MakeupData} has it: each compound
 * with its parts, properties and flags, then the elements. With no item it reads the one in hand.
 */
public final class MakeupCommand {
    private MakeupCommand() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("exile")
                .then(Commands.literal("makeup").requires(s -> s.hasPermission(2))
                        .executes(ctx -> held(ctx.getSource()))
                        .then(Commands.argument("item", ItemArgument.item(e.getBuildContext()))
                                .executes(ctx -> print(ctx.getSource(), ItemArgument.getItem(ctx, "item").getItem()))))));
    }

    static int held(CommandSourceStack src) throws CommandSyntaxException {
        ItemStack stack = src.getPlayerOrException().getMainHandItem();
        if (stack.isEmpty()) {
            src.sendFailure(Component.literal("Hold an item, or name one: /exile makeup <item>"));
            return 0;
        }
        return print(src, stack.getItem(), MakeupData.of(stack));
    }

    static int print(CommandSourceStack src, Item item) {
        return print(src, item, MakeupData.of(item));
    }

    private static int print(CommandSourceStack src, Item item, Makeup m) {
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        if (m.isEmpty()) {
            src.sendFailure(Component.literal(id + " has no makeup"));
            return 0;
        }
        src.sendSuccess(() -> Component.literal(id + " is made of:"), false);
        for (Makeup.Part p : m.parts()) {
            Makeup.Compound c = p.compound();
            String tags = words(c.properties().stream().map(Enum::name)) + words(c.flags().stream().map(Enum::name));
            src.sendSuccess(() -> Component.literal("  " + p.parts() + " " + c.name() + " (" + String.join(" ", c.elements()) + ")"
                    + (tags.isEmpty() ? "" : ":" + tags)), false);
        }
        src.sendSuccess(() -> Component.literal("  elements: " + String.join(" ", m.elements())), false);
        return Math.max(1, m.parts().size());
    }

    private static String words(java.util.stream.Stream<String> names) {
        return names.map(n -> " " + n.toLowerCase(Locale.ROOT)).sorted().collect(Collectors.joining());
    }
}
