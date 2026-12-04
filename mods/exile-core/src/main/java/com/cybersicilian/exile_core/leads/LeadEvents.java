package com.cybersicilian.exile_core.leads;

import com.cybersicilian.exile.rules.leads.Lead;
import com.cybersicilian.exile.rules.leads.LeadProgress;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Kills, world readings, logins and the {@code /exile leads} commands for {@link ExileLeads}. */
public final class LeadEvents {
    /** How often the world is read for state steps (items held, skill, biome, dimension, advancements). */
    private static final int POLL = 40;

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide() || dead instanceof ServerPlayer) return;
        // the killer, and everyone close by: bosses and hunts are done together
        if (event.getSource().getEntity() instanceof ServerPlayer killer) ExileLeads.killed(killer, dead);
        for (ServerPlayer p : dead.level().getEntitiesOfClass(ServerPlayer.class, dead.getBoundingBox().inflate(ExileLeads.SHARE_KILLS))) {
            if (event.getSource().getEntity() != p) ExileLeads.killed(p, dead);
        }
    }

    @SubscribeEvent
    public void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) ExileLeads.read(p);
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) ExileLeads.read(p);
    }

    @SubscribeEvent
    public void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) ExileLeads.read(p);
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && p.tickCount % POLL == 7) ExileLeads.read(p);
    }

    @SubscribeEvent
    public void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("exile").then(Commands.literal("leads")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("list").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    LeadProgress p = ExileLeads.of(player);
                    for (var ch : ExileLeads.book().chapters()) {
                        for (Lead l : ExileLeads.book().leads(ch.id())) {
                            String state = p.isClosed(l.id()) ? "closed" : p.isOpen(l.id()) ? "open" : "unwritten";
                            ctx.getSource().sendSuccess(() -> Component.literal(l.id() + "  " + state + "  "
                                    + com.cybersicilian.exile.rules.leads.LeadBook.stepsDone(p, l) + "/" + l.steps().size()), false);
                        }
                    }
                    return 1;
                }))
                .then(Commands.literal("reset").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    ExileLeads.of(player).clear();
                    ExileLeads.read(player);
                    ctx.getSource().sendSuccess(() -> Component.literal("Leads reset"), false);
                    return 1;
                }))
                .then(Commands.literal("close").then(Commands.argument("lead", StringArgumentType.greedyString()).executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    String id = StringArgumentType.getString(ctx, "lead");
                    Lead l = ExileLeads.book().lead(id);
                    if (l == null) {
                        ctx.getSource().sendFailure(Component.literal("No lead " + id));
                        return 0;
                    }
                    LeadProgress p = ExileLeads.of(player);
                    p.restoreOpen(id);
                    for (int i = 0; i < l.steps().size(); i++) p.setCount(id, i, l.steps().get(i).count());
                    ExileLeads.read(player);
                    return 1;
                })))
                .then(Commands.literal("forget").then(Commands.argument("lead", StringArgumentType.greedyString()).executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    ExileLeads.of(player).forget(StringArgumentType.getString(ctx, "lead"));
                    return 1;
                })))));
    }
}
