package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_legends.delve.DelveQuestData.Quest;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** A return can revisit public discoveries or the caller's own record, without changing the quest. */
final class DelveReturn {
    private DelveReturn() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("delve_return")
                .then(Commands.argument("site", IntegerArgumentType.integer())
                        .then(Commands.literal("shared").executes(c -> show(c.getSource(),
                                IntegerArgumentType.getInteger(c, "site"), true)))
                        .then(Commands.literal("personal").executes(c -> show(c.getSource(),
                                IntegerArgumentType.getInteger(c, "site"), false)))));
    }

    static void offer(ServerPlayer player, Quest q) {
        player.sendSystemMessage(Component.translatable("exile_legends.delve.return.prompt", q.siteName));
        player.sendSystemMessage(choice("shared", q.site).append(Component.literal("  "))
                .append(choice("personal", q.site)));
    }

    static MutableComponent choice(String kind, int site) {
        return Component.translatable("exile_legends.delve.return." + kind)
                .withStyle(style -> style.withColor(ChatFormatting.AQUA).withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                                "/delve_return " + site + " " + kind)));
    }

    private static int show(CommandSourceStack source, int site, boolean shared) {
        ServerPlayer player = source.getPlayer();
        if (player == null || !(player.level() instanceof ServerLevel level) || !player.isAlive()
                || player.isSpectator() || !DelvePlots.inside(level)
                || DelvePlots.at(level, player.blockPosition()).filter(in -> in.site() == site).isEmpty()) return 0;
        Quest q = DelveQuestData.get(level.getServer()).of(site).orElse(null);
        List<Component> reply = account(q, site, Characters.id(player), shared);
        for (Component line : reply) player.sendSystemMessage(line);
        return reply.isEmpty() ? 0 : 1;
    }

    /** Construct the caller's message without changing a visit or a deed. */
    static List<Component> account(Quest q, int site, UUID actor, boolean shared) {
        if (q == null || q.site != site || !q.readings.returned(actor)) return List.of();
        List<Component> reply = new ArrayList<>();
        reply.add(Component.translatable(shared ? "exile_legends.delve.return.shared_title"
                : "exile_legends.delve.return.personal_title", q.siteName));
        int available = shared ? q.readings.sharedLines() : q.readings.lines(actor);
        boolean scar = (available & DelveReadings.SCAR) != 0;
        boolean story = (available & DelveReadings.STORY) != 0;
        if (scar) reply.add(Component.translatable("exile_legends.delve.scar.scene", q.siteName, q.scarLine));
        if (story) reply.add(Component.translatable("exile_legends.delve.story.told", q.keeper, q.storyLine));
        if (!shared) {
            for (int flag : new int[] {DelveReadings.BURIAL, DelveReadings.KIN, DelveReadings.AFTER,
                    DelveReadings.PENDING, DelveReadings.HOARD}) {
                if ((available & flag) != 0) reply.add(personalLine(flag, q));
            }
        }
        if (available == 0) reply.add(Component.translatable(shared
                ? "exile_legends.delve.return.shared_empty" : "exile_legends.delve.return.witness"));
        return List.copyOf(reply);
    }

    private static Component personalLine(int flag, Quest q) {
        if (flag == DelveReadings.HOARD) return Component.translatable("exile_legends.delve.return.hoard");
        String key = switch (flag) {
            case DelveReadings.BURIAL -> "burial";
            case DelveReadings.KIN -> "kin";
            case DelveReadings.AFTER -> "after";
            case DelveReadings.PENDING -> "pending";
            default -> throw new IllegalArgumentException("Unknown personal reading");
        };
        return Component.translatable("exile_legends.delve.return." + key, q.deadName);
    }
}
