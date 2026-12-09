package com.cybersicilian.exile_core.cue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * {@code /exile cues [step]} (operators): plays every cue once (or the one named), one every two and a half seconds, at the block the player
 * looks at, for checking and tuning the kit in a client (#246). Bubbles go over the nearest creature, or the player.
 */
public final class CueCommand {
    private CueCommand() {}

    static final int GAP_TICKS = 50;

    record Step(String name, Consumer<ServerPlayer> run) {}

    record Run(List<Step> steps, BlockPos at, int[] next, long[] due) {}

    private static final Map<UUID, Run> RUNS = new ConcurrentHashMap<>();

    public static void init() {
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("exile")
                .then(Commands.literal("cues").requires(s -> s.hasPermission(2))
                        .executes(ctx -> play(ctx.getSource().getPlayerOrException(), null))
                        .then(Commands.argument("step", StringArgumentType.word())
                                .executes(ctx -> play(ctx.getSource().getPlayerOrException(),
                                        StringArgumentType.getString(ctx, "step")))))));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (RUNS.isEmpty()) return;
            long now = e.getServer().getTickCount();
            RUNS.entrySet().removeIf(en -> {
                ServerPlayer p = e.getServer().getPlayerList().getPlayer(en.getKey());
                Run r = en.getValue();
                if (p == null || r.next[0] >= r.steps.size()) return true;
                if (now < r.due[0]) return false;
                r.steps.get(r.next[0]++).run.accept(p);
                r.due[0] = now + GAP_TICKS;
                return false;
            });
        });
    }

    /** All steps in turn, or only the one named (no, want, show, glance_heat, glance_fill, mark, done, took, spent, say, no_entity, read). */
    static int play(ServerPlayer p, String only) {
        HitResult hit = p.pick(8, 0, false);
        BlockPos at = hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK
                ? b.getBlockPos() : p.blockPosition().relative(p.getDirection(), 2);
        List<Step> steps = steps(at);
        if (only != null) steps.removeIf(st -> !st.name.equals(only));
        if (steps.isEmpty()) return 0;
        RUNS.put(p.getUUID(), new Run(steps, at, new int[] {0}, new long[] {0}));
        return 1;
    }

    static List<Step> steps(BlockPos at) {
        List<Step> s = new ArrayList<>();
        s.add(new Step("no", p -> Cue.no(p, at, Why.HEAT)));
        s.add(new Step("want", p -> Cue.want(p, at, new ItemStack(Items.IRON_INGOT), new ItemStack(Items.COPPER_INGOT))));
        s.add(new Step("show", p -> Cue.show(p, at, new ItemStack(Items.BREAD))));
        s.add(new Step("glance_heat", p -> Cue.glance(p, at, Cue.Gauge.HEAT, 0.7, new ItemStack(Items.CHARCOAL))));
        s.add(new Step("glance_fill", p -> Cue.glance(p, at, Cue.Gauge.FILL, 0.3, new ItemStack(Items.WHEAT))));
        s.add(new Step("mark", p -> Cue.mark(p, at)));
        s.add(new Step("done", p -> Cue.done(p.serverLevel(), at)));
        s.add(new Step("took", p -> Cue.took(p.serverLevel(), at)));
        s.add(new Step("spent", Cue::spent));
        s.add(new Step("say", p -> Cue.say(speaker(p), Component.literal("Good harvest this year, if the rain holds."))));
        s.add(new Step("no_entity", p -> Cue.no(p, speaker(p), Why.TURNED)));
        s.add(new Step("read", p -> {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.literal("Census of Testwick: 12 souls, a hamlet."));
            for (int i = 1; i <= 20; i++) lines.add(Component.literal("- Townsperson " + i + ", thinking about bread."));
            Cue.read(p, lines);
        }));
        return s;
    }

    /** The nearest creature within eight blocks, else the player. */
    static LivingEntity speaker(ServerPlayer p) {
        List<LivingEntity> near = p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8),
                e -> e != p && e.isAlive());
        LivingEntity best = p;
        double d = Double.MAX_VALUE;
        for (LivingEntity e : near) {
            double dd = e.distanceToSqr(p);
            if (dd < d) {
                d = dd;
                best = e;
            }
        }
        return best;
    }
}
