package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.LimbState;
import com.cybersicilian.exile.rules.implant.Appendages;
import com.cybersicilian.exile.rules.implant.ImplantConfig;
import com.cybersicilian.exile_core.body.ExileBody;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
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
 * {@code /exile implant list} and {@code /exile implant remove <part> [slot]}: the typed way to read and take off
 * implants (the mirror block, {@link ImplantMirrorBlock}, is the one in the world; both share {@link #entries} and
 * {@link #takeOut}). Slots count from 1; omitting it takes the last one.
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
        boolean any = false;
        for (BodyPart part : BodyPart.values()) {
            for (Component line : entries(p, part, body, cfg)) {
                any = true;
                c.getSource().sendSuccess(() -> line, false);
            }
        }
        if (!any) c.getSource().sendSuccess(() -> Component.translatable("exile_core.implant.list.none"), false);
        return 1;
    }

    /**
     * One line per implant in {@code part}: Core/adapter slots first, then CelesTech implants whose zone sits in
     * {@code part} (#3389), each with its slot number, name and strength at the part's health. Empty when it has none.
     */
    static List<Component> entries(ServerPlayer p, BodyPart part, BodyHealth body, ImplantConfig cfg) {
        List<String> items = Implants.data(p).loadout.at(part);
        int pct = (int) Math.round(cfg.strength(Implants.healthFraction(body, part)) * 100);
        List<CelestechImplants.Entry> celestech = CelestechImplants.installedIn(p, part);
        List<Component> out = new ArrayList<>(items.size() + celestech.size());
        var bodyState = Implants.limbs(p);
        var limb = bodyState.at(part);
        if (limb != LimbState.Kind.FLESH || bodyState.trait(part)!=LimbState.Trait.PLAIN) {
            String state = bodyState.trait(part).describe(limb.label(part));
            out.add(ExileBody.name(part).copy().append(" · " + state));
            if (limb == LimbState.Kind.MISSING) pct = 0;
        }
        for (var site : Appendages.Site.values()) {
            if (part != (site==Appendages.Site.BROW ? BodyPart.HEAD : BodyPart.TORSO)) continue;
            var organ=Implants.appendages(p).at(site);
            if (organ!=null) out.add(Component.literal(site.label+" · "+organ.label+". "+organ.effect));
        }
        int slot = 1;
        for (String item : items) {
            Component name = BuiltInRegistries.ITEM.get(ResourceLocation.parse(item)).getDescription();
            out.add(Component.translatable("exile_core.implant.list.entry", ExileBody.name(part), slot++, name, pct));
        }
        for (CelestechImplants.Entry e : celestech) {
            int cePct = (int) Math.round(CelestechImplants.strength(body, e.zone()) * 100);
            out.add(Component.translatable("exile_core.implant.list.entry", ExileBody.name(part), slot++, e.name(), cePct));
        }
        return out;
    }

    /**
     * Takes the implant in {@code slot} (counted from 1; 0 = the last) out of {@code part} and puts it in the player's
     * inventory (or at their feet). Returns it, or empty when the part holds nothing there.
     */
    static ItemStack takeOut(ServerPlayer p, BodyPart part, int slot) {
        int count = Implants.data(p).loadout.count(part);
        ItemStack back = count == 0 ? ItemStack.EMPTY : Implants.remove(p, part, slot == 0 ? count - 1 : slot - 1);
        if (!back.isEmpty()) p.getInventory().placeItemBackInInventory(back.copy());
        return back;
    }

    private static int remove(CommandContext<CommandSourceStack> c, int slot) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        BodyPart part = BodyPart.byId(StringArgumentType.getString(c, "part").toLowerCase(Locale.ROOT)).orElse(null);
        if (part == null) {
            c.getSource().sendFailure(Component.translatable("exile_core.implant.unknown_part"));
            return 0;
        }
        ItemStack back = takeOut(p, part, slot);
        if (back.isEmpty()) {
            c.getSource().sendFailure(Component.translatable("exile_core.implant.nothing_there", ExileBody.name(part)));
            return 0;
        }
        Component name = back.getHoverName();
        c.getSource().sendSuccess(() -> Component.translatable("exile_core.implant.removed", name, ExileBody.name(part)), false);
        return 1;
    }
}
