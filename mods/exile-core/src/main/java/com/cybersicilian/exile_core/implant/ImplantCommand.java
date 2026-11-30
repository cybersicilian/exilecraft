package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.ImplantConfig;
import com.cybersicilian.exile_core.body.ExileBody;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * {@code /exile implant list} and {@code /exile implant remove <part> [slot]}: the way to take an implant off until the
 * mirror block shows the slots (typing is an allowed interface). Slots count from 1; omitting it takes the last one.
 */
final class ImplantCommand {
    private ImplantCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("exile").then(Commands.literal("implant")
                .then(Commands.literal("list").executes(ImplantCommand::list))
                .then(Commands.literal("remove")
                        .then(Commands.argument("part", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(BodyPart.values()).map(BodyPart::id), b))
                                .executes(c -> remove(c, 0))
                                .then(Commands.argument("slot", IntegerArgumentType.integer(1))
                                        .executes(c -> remove(c, IntegerArgumentType.getInteger(c, "slot"))))))));
    }

    private static int list(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ImplantData d = Implants.data(p);
        ImplantConfig cfg = ImplantSettings.rules();
        BodyHealth body = ExileBody.health(p);
        c.getSource().sendSuccess(() -> Component.translatable("exile_core.implant.list.header",
                cfg.slots(d.loadout.frame()), Component.translatable(d.loadout.frame() ? "exile_core.implant.list.frame" : "exile_core.implant.list.no_frame")), false);
        for (BodyPart part : BodyPart.values()) {
            List<String> items = d.loadout.at(part);
            if (items.isEmpty()) continue;
            int pct = (int) Math.round(cfg.strength(Implants.healthFraction(body, part)) * 100);
            for (int i = 0; i < items.size(); i++) {
                Component name = BuiltInRegistries.ITEM.get(ResourceLocation.parse(items.get(i))).getDescription();
                int slot = i + 1;
                c.getSource().sendSuccess(() -> Component.translatable("exile_core.implant.list.entry",
                        ExileBody.name(part), slot, name, pct), false);
            }
        }
        if (d.loadout.isEmpty()) c.getSource().sendSuccess(() -> Component.translatable("exile_core.implant.list.none"), false);
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> c, int slot) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        BodyPart part = BodyPart.byId(StringArgumentType.getString(c, "part").toLowerCase(Locale.ROOT)).orElse(null);
        if (part == null) {
            c.getSource().sendFailure(Component.translatable("exile_core.implant.unknown_part"));
            return 0;
        }
        int count = Implants.data(p).loadout.count(part);
        ItemStack back = count == 0 ? ItemStack.EMPTY : Implants.remove(p, part, slot == 0 ? count - 1 : slot - 1);
        if (back.isEmpty()) {
            c.getSource().sendFailure(Component.translatable("exile_core.implant.nothing_there", ExileBody.name(part)));
            return 0;
        }
        Component name = back.getHoverName();
        p.getInventory().placeItemBackInInventory(back);
        c.getSource().sendSuccess(() -> Component.translatable("exile_core.implant.removed", name, ExileBody.name(part)), false);
        return 1;
    }
}
