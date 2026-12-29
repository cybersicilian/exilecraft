package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.hints.HintsSeen;
import com.cybersicilian.exile_core.ledger.Ledger;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.ServerAdvancementManager;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The progression criteria ({@code docs/progression/advancements.md}) and what feeds them: hint triggers
 * ({@link ExileHints#fire} calls {@link #hint}), kills shared within {@value #SHARE_KILLS} blocks, and readings of the
 * world every two seconds, on login and on a dimension change (items carried, skill levels, biome, dimension,
 * advancements earned). Earning a node writes its notes into the Ledger; earning an act tab's root shows the act card.
 */
public final class ProgressTriggers {
    static final DeferredRegister<CriterionTrigger<?>> TRIGGERS = DeferredRegister.create(Registries.TRIGGER_TYPE, ExileCore.MODID);
    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    public static final Supplier<MatchTrigger> HINT = TRIGGERS.register("hint", () -> new MatchTrigger("hint", MatchTrigger.Instance.CODEC));
    public static final Supplier<MatchTrigger> HOLDING = TRIGGERS.register("holding", () -> new MatchTrigger("holding", MatchTrigger.Instance.CODEC));
    public static final Supplier<MatchTrigger> SLAIN = TRIGGERS.register("slain", () -> new MatchTrigger("slain", MatchTrigger.Instance.CODEC));
    public static final Supplier<MatchTrigger> SKILL = TRIGGERS.register("skill", () -> new MatchTrigger("skill", MatchTrigger.Instance.SKILL_CODEC));
    public static final Supplier<MatchTrigger> WHERE = TRIGGERS.register("where", () -> new MatchTrigger("where", MatchTrigger.Instance.CODEC));
    public static final Supplier<EarnedTrigger> EARNED = TRIGGERS.register("earned", EarnedTrigger::new);

    /** Counts toward counted criteria; kept through death. */
    public static final Supplier<AttachmentType<Tallies>> TALLIES = ATTACHMENTS.register("tallies",
            () -> AttachmentType.builder(Tallies::new).serialize(Tallies.CODEC).copyOnDeath().build());

    /** Players within this many blocks of a kill share a {@code slain} criterion (bosses are fought together). */
    static final double SHARE_KILLS = 48;
    private static final int POLL = 40;

    private static ServerAdvancementManager indexed;
    private static Set<String> hintsInUse = Set.of();

    private ProgressTriggers() {}

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            indexed = null;
            hintsInUse = Set.of();
        });
        TRIGGERS.register(modBus);
        ATTACHMENTS.register(modBus);
        ProgressSounds.init(modBus);
        ActCard.init(modBus);
        Ordeals.init();
        CannonShots.init();
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((AddReloadListenerEvent e) -> e.addListener(ProgressTabs.INSTANCE));
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> { if (e.getEntity() instanceof ServerPlayer p) read(p); });
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> { if (e.getEntity() instanceof ServerPlayer p) read(p); });
        bus.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % POLL == 7) read(p);
        });
        bus.addListener(Warehouse::inspect);
        WorkshopTrial.init(bus);
        bus.addListener(ProgressTriggers::onDeath);
        bus.addListener(ProgressTriggers::onEarned);
    }

    /** A hint trigger happened ({@link ExileHints#fire} passes every trigger here, hints on or not). */
    public static void hint(ServerPlayer player, String trigger, Predicate<String> matches, int amount) {
        if (!player.isSpectator()) HINT.get().event(player, trigger, matches, amount);
    }

    /** Whether any loaded progression criterion counts this hint trigger (a cheap check before polling for it). */
    public static boolean listens(ServerPlayer player, String trigger) {
        ServerAdvancementManager advs = player.server.getAdvancements();
        if (advs != indexed) {
            Set<String> in = new HashSet<>();
            for (AdvancementHolder h : advs.getAllAdvancements()) {
                h.value().criteria().values().forEach(c -> {
                    if (c.trigger() == HINT.get() && c.triggerInstance() instanceof MatchTrigger.Instance i) in.add(i.trigger());
                });
            }
            hintsInUse = Set.copyOf(in);
            indexed = advs;
        }
        return hintsInUse.contains(trigger);
    }

    /** Reads the world for every state criterion this player still has to meet. */
    static void read(ServerPlayer player) {
        if (player.isSpectator()) return;
        HOLDING.get().read(player, new HeldItems(player));
        SKILL.get().read(player, inst -> Skill.byId(inst.trigger())
                .map(sk -> XpCurve.levelForXp(ExileXp.of(player).xp(sk))).orElse(0));
        var biome = player.level().getBiome(player.blockPosition());
        var dim = player.level().dimension();
        WHERE.get().read(player, inst -> {
            boolean b = inst.biome().isEmpty() || Match.any(inst.biome(), Match.biome(biome));
            boolean d = inst.dimension().isEmpty() || Match.any(inst.dimension(), Match.dimension(dim));
            return b && d ? 1 : 0;
        });
        ProgressGroups.sync(player);
        EARNED.get().check(player);
    }

    /** Count literal ids once per trigger pass. Skip the index when no literal listener remains. */
    private static final class HeldItems implements ToIntFunction<MatchTrigger.Instance> {
        private final ServerPlayer player;
        private Map<String, Integer> counts;

        HeldItems(ServerPlayer player) { this.player = player; }

        @Override
        public int applyAsInt(MatchTrigger.Instance inst) {
            String match = inst.match().trim();
            // Alternatives can overlap. Let the original matcher count each stack just once.
            if (match.isEmpty() || match.startsWith("#") || match.indexOf('*') >= 0 || match.indexOf('|') >= 0)
                return held(player, inst.match());
            if (counts == null) {
                counts = new HashMap<>();
                var inv = player.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack stack = inv.getItem(i);
                    if (!stack.isEmpty())
                        counts.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), Integer::sum);
                }
            }
            return counts.getOrDefault(match, 0);
        }
    }

    /** How many items matching a pattern the player carries. */
    static int held(ServerPlayer player, String match) {
        int n = 0;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && Match.any(match, Match.item(st))) n += st.getCount();
        }
        return n;
    }

    private static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide() || dead instanceof ServerPlayer) return;
        Set<ServerPlayer> there = new HashSet<>(dead.level().getEntitiesOfClass(ServerPlayer.class,
                dead.getBoundingBox().inflate(SHARE_KILLS)));
        if (event.getSource().getEntity() instanceof ServerPlayer killer) there.add(killer);
        for (ServerPlayer p : there) if (!p.isSpectator()) SLAIN.get().event(p, "", Match.entity(dead), 1);
    }

    private static void onEarned(AdvancementEvent.AdvancementEarnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var id = event.getAdvancement().id();
        ProgressTabs.Tab tab = ProgressTabs.INSTANCE.byRoot(id);
        if (tab != null && tab.isAct()) ActCard.reached(player, tab.act());
        ProgressGroups.earned(player, id);
        if (writeNotes(player, ProgressTabs.INSTANCE.notes(id))) Ledger.noted(player);
        // whatever waited on this one (an `after`, the next act's opening) is checked once the award has settled
        var server = player.server;
        server.tell(new TickTask(server.getTickCount(), () -> EARNED.get().check(player)));
    }

    /** Writes hint ids into the player's Notes (as if met), returning whether any was new. */
    private static boolean writeNotes(ServerPlayer player, List<String> ids) {
        if (ids.isEmpty()) return false;
        HintsSeen seen = player.getData(ExileHints.SEEN);
        boolean any = false;
        for (String id : ids) {
            if (!seen.has(id)) {
                seen.add(id, WorldCalendar.today(player.server));
                any = true;
            }
        }
        if (any) player.setData(ExileHints.SEEN, seen);
        return any;
    }
}
