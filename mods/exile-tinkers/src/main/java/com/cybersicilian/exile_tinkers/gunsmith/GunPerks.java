package com.cybersicilian.exile_tinkers.gunsmith;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.vise.ItemFitter;
import com.cybersicilian.exile_tinkers.vise.Vise;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Gun perks (#609, {@link GunPerk}): one item each, seated in any gun a {@link GunAdapter} handles at the gunsmith's
 * vise (or in the field, {@link GunsmithPerks}), and kept on the gun as a list of perk ids in its custom data, so the
 * same perk works on every gun mod. A round's damage is scaled where it lands: the gun it came from is asked of the
 * adapters ({@link Gunsmith#firedFrom}), and each perk seated on it multiplies the hit. Registered from
 * {@link Gunsmith#register}. The vise takes perks out after the gun mod's own fittings (fitters are asked in turn).
 */
public final class GunPerks implements ItemFitter {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);
    /** Custom-data key: the perk ids seated on a gun, first seated first. */
    static final String KEY = "exile_tinkers_perks";
    private static final GunPerks INSTANCE = new GunPerks();

    static {
        GunPerk.ALL.forEach(p -> ITEMS.register(p.id(), () -> new PerkItem(new Item.Properties().stacksTo(16), p)));
    }

    private GunPerks() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        Vise.register(INSTANCE);
        NeoForge.EVENT_BUS.addListener(GunPerks::onHurt);
        NeoForge.EVENT_BUS.addListener(GunPerks::onImpact);
        NeoForge.EVENT_BUS.addListener(GunPerks::onDeath);
        NeoForge.EVENT_BUS.addListener(GunPerks::onTooltip);
    }

    /** A perk's item: inert in the hand, it names what it does. */
    public static final class PerkItem extends Item {
        private final GunPerk perk;

        public PerkItem(Properties properties, GunPerk perk) {
            super(properties);
            this.perk = perk;
        }

        public GunPerk perk() {
            return perk;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.exile_tinkers." + perk.id() + ".description").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("exile_tinkers.gun_perk.kind." + perk.kind().name().toLowerCase(java.util.Locale.ROOT))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** The perks seated on {@code gun}, first seated first; ids no longer known are skipped. */
    public static List<GunPerk> on(ItemStack gun) {
        List<GunPerk> out = new ArrayList<>();
        for (String id : ids(gun)) GunPerk.byId(id).ifPresent(out::add);
        return out;
    }

    /** How long a kill opens the kill window (Kill Clip, Killing Tally), in ticks; each kill in it renews it. */
    static final int KILL_WINDOW = 100;
    /** How long a run of hits on one target holds between hits (Target Lock), in ticks. */
    static final int CHAIN_WINDOW = 40;
    /** How long Subsistence rests after a refill, in ticks. */
    static final int SUBSISTENCE_REST = 200;
    /** Where each round last struck an entity (a projectile impact event), for the headshot test; weak, so rounds go. */
    private static final Map<Entity, Vec3> IMPACTS = java.util.Collections.synchronizedMap(new WeakHashMap<>());
    /** Per shooter: kills in the open window, and the game time it shuts. */
    private static final Map<UUID, Run> KILLS = new ConcurrentHashMap<>();
    /** Per shooter: the target of their current run of hits, how many landed, and when it lapses. */
    private static final Map<UUID, Chain> CHAINS = new ConcurrentHashMap<>();
    /** Per shooter: the game time Subsistence may refill again. */
    private static final Map<UUID, Long> SUBSISTED = new ConcurrentHashMap<>();

    /** A count that lapses at {@code until} (game time). */
    private record Run(int count, long until) {
    }

    /** A run of hits on one target. */
    private record Chain(UUID target, int count, long until) {
    }

    /** How much harder a round from {@code gun} lands for this hit: every seated perk's multiplier, together. */
    public static double damage(ItemStack gun, GunPerk.Hit hit) {
        double m = 1.0;
        for (GunPerk p : on(gun)) {
            if (!hit.melee() || GunPerk.MELEE.contains(p)) m *= p.damage().against(hit);
        }
        return m;
    }

    /** The same, for a plain body shot on {@code target} by no one (no headshot, no kill window). */
    public static double damage(ItemStack gun, LivingEntity target) {
        return damage(gun, new GunPerk.Hit(target, null, false, false));
    }

    /** Whether {@code shooter}'s kill window is open now. */
    static boolean afterKill(LivingEntity shooter) {
        return streak(shooter) > 0;
    }

    /** How many kills {@code shooter} has in their open kill window (0 when shut or no shooter). */
    static int streak(LivingEntity shooter) {
        if (shooter == null) {
            return 0;
        }
        Run run = KILLS.get(shooter.getUUID());
        return run != null && shooter.level().getGameTime() < run.until() ? run.count() : 0;
    }

    /** {@code shooter} has just killed with a perked gun: opens or renews their kill window, one more kill in it. */
    static void killed(LivingEntity shooter) {
        KILLS.put(shooter.getUUID(), new Run(streak(shooter) + 1, shooter.level().getGameTime() + KILL_WINDOW));
    }

    /** How many hits in a row {@code shooter} has already landed on {@code target} (0 when the run is new). */
    static int chain(LivingEntity shooter, LivingEntity target) {
        if (shooter == null) {
            return 0;
        }
        Chain c = CHAINS.get(shooter.getUUID());
        return c != null && c.target().equals(target.getUUID()) && shooter.level().getGameTime() < c.until() ? c.count() : 0;
    }

    /** {@code shooter} has just hit {@code target}: the run on it grows, or a new one starts. */
    static void struck(LivingEntity shooter, LivingEntity target) {
        CHAINS.put(shooter.getUUID(), new Chain(target.getUUID(), chain(shooter, target) + 1,
                shooter.level().getGameTime() + CHAIN_WINDOW));
    }

    /** Subsistence's kill: refills the gun in hand, then rests. */
    static void subsist(LivingEntity shooter, ItemStack held) {
        long now = shooter.level().getGameTime();
        Long ready = SUBSISTED.get(shooter.getUUID());
        if (ready != null && now < ready) {
            return;
        }
        if (Gunsmith.adapter(held).map(a -> a.refill(shooter, held)).orElse(false)) {
            SUBSISTED.put(shooter.getUUID(), now + SUBSISTENCE_REST);
        }
    }

    /** How long Brain Storm's and One-Two Punch's windows stay open, in ticks. */
    static final int WINDOW_TICKS = 60;
    /** Per shooter: when Brain Storm's window (after a headshot) shuts. */
    private static final Map<UUID, Long> BRAIN = new ConcurrentHashMap<>();
    /** Per shooter: when One-Two Punch's window (after a bayonet blow) shuts. */
    private static final Map<UUID, Long> PUNCH = new ConcurrentHashMap<>();

    private static boolean open(Map<UUID, Long> windows, LivingEntity who) {
        Long until = who == null ? null : windows.get(who.getUUID());
        return until != null && who.level().getGameTime() < until;
    }

    private static void opens(Map<UUID, Long> windows, LivingEntity who) {
        if (who != null) windows.put(who.getUUID(), who.level().getGameTime() + WINDOW_TICKS);
    }

    /** Brain Storm's hit: a headshot opens the window. */
    static void brainStorm(GunPerk.Hit hit) {
        if (hit.headshot() && !hit.melee()) opens(BRAIN, hit.shooter());
    }

    static boolean brainStormed(LivingEntity shooter) {
        return open(BRAIN, shooter);
    }

    /** One-Two Punch's hit: a bayonet blow opens the window. */
    static void punch(GunPerk.Hit hit) {
        if (hit.melee()) opens(PUNCH, hit.shooter());
    }

    static boolean punched(LivingEntity shooter) {
        return open(PUNCH, shooter);
    }

    /** Cast No Shadows: the target is not facing the attacker (the attacker is outside its forward half). */
    static boolean unseen(GunPerk.Hit hit) {
        if (hit.shooter() == null) {
            return false;
        }
        Vec3 look = hit.target().getViewVector(1F);
        Vec3 to = hit.shooter().position().subtract(hit.target().position()).normalize();
        return look.dot(to) < 0;
    }

    /** Per shooter: headshots in a row (Fourth Time's the Charm). */
    private static final Map<UUID, Integer> HEADSHOTS = new ConcurrentHashMap<>();
    /** How many headshots in a row refill the gun (Fourth Time's the Charm). */
    static final int CHARM_EVERY = 4;

    /** The shot effects the perks on {@code gun} add (fire rate, damage by the magazine; empty for most). */
    public static List<com.cybersicilian.exile.rules.gunsmithing.GunForm.Effect> shot(ItemStack gun) {
        List<com.cybersicilian.exile.rules.gunsmithing.GunForm.Effect> out = new ArrayList<>();
        for (GunPerk p : on(gun)) out.addAll(p.shot());
        return out;
    }

    /** Fourth Time's the Charm's hit: a headshot counts one more in a row, any other hit starts over. */
    static void charm(GunPerk.Hit hit) {
        LivingEntity shooter = hit.shooter();
        if (shooter == null) {
            return;
        }
        int run = hit.headshot() ? HEADSHOTS.getOrDefault(shooter.getUUID(), 0) + 1 : 0;
        if (run >= CHARM_EVERY) {
            ItemStack held = shooter.getMainHandItem();
            Gunsmith.adapter(held).ifPresent(a -> a.refill(shooter, held));
            run = 0;
        }
        HEADSHOTS.put(shooter.getUUID(), run);
    }

    /** Whether the hit is one player's round striking another (Field Doctor heals instead of harming). */
    static boolean ally(GunPerk.Hit hit) {
        return hit.shooter() instanceof net.minecraft.world.entity.player.Player
                && hit.target() instanceof net.minecraft.world.entity.player.Player && hit.target() != hit.shooter();
    }

    /** Where the round struck: the impact event's point when the gun mod posts one (Iron's does), else the round. */
    private static Vec3 impact(Entity round) {
        return IMPACTS.getOrDefault(round, round.position());
    }

    /** A headshot: the round struck at or above the target's eyes less a quarter block. */
    static boolean headshot(Entity round, LivingEntity target) {
        return impact(round).y >= target.getEyeY() - 0.25;
    }

    /** A gut shot: the round struck between 30% and 70% of the target's height. */
    static boolean gutshot(Entity round, LivingEntity target) {
        double f = (impact(round).y - target.getY()) / Math.max(target.getBbHeight(), 1e-3);
        return f >= 0.3 && f <= 0.7;
    }

    static void onImpact(ProjectileImpactEvent e) {
        if (e.getRayTraceResult() instanceof EntityHitResult hit) {
            IMPACTS.put(e.getProjectile(), hit.getLocation());
        }
    }

    static void onHurt(LivingIncomingDamageEvent e) {
        Entity round = e.getSource().getDirectEntity();
        if (round == null || e.getEntity().level().isClientSide) {
            return;
        }
        if (round == e.getSource().getEntity() && round instanceof LivingEntity wielder) {
            bayonet(e, wielder);
            return;
        }
        ItemStack gun = Gunsmith.firedFrom(round);
        List<GunPerk> perks = on(gun);
        if (perks.isEmpty()) {
            return;
        }
        LivingEntity target = e.getEntity();
        LivingEntity shooter = e.getSource().getEntity() instanceof LivingEntity l ? l : null;
        GunPerk.Hit hit = new GunPerk.Hit(target, shooter, headshot(round, target), gutshot(round, target),
                streak(shooter), chain(shooter, target));
        double m = damage(gun, hit);
        if (m == 0.0) {
            e.setCanceled(true);   // Field Doctor: no harm at all, its heal comes on the hit below
        } else if (m != 1.0) {
            e.setAmount((float) (e.getAmount() * m));
        }
        perks.forEach(p -> p.onHit().landed(hit));
        if (shooter != null) {
            struck(shooter, target);
        }
    }

    /** A blow with a perked gun in the main hand: the bayonet perks weigh it and act on it. */
    private static void bayonet(LivingIncomingDamageEvent e, LivingEntity wielder) {
        ItemStack gun = wielder.getMainHandItem();
        List<GunPerk> perks = on(gun);
        if (perks.isEmpty() || Gunsmith.adapter(gun).isEmpty()) {
            return;
        }
        GunPerk.Hit hit = new GunPerk.Hit(e.getEntity(), wielder, false, false, streak(wielder), 0, true);
        double m = damage(gun, hit);
        if (m != 1.0) {
            e.setAmount((float) (e.getAmount() * m));
        }
        perks.stream().filter(GunPerk.MELEE::contains).forEach(p -> p.onHit().landed(hit));
    }

    /** A kill by a round from a perked gun: the shooter's kill window opens or grows, and each perk's kill acts. */
    static void onDeath(LivingDeathEvent e) {
        Entity round = e.getSource().getDirectEntity();
        if (round == null || e.getEntity().level().isClientSide || !(e.getSource().getEntity() instanceof LivingEntity shooter)) {
            return;
        }
        List<GunPerk> perks = on(Gunsmith.firedFrom(round));
        if (perks.isEmpty()) {
            return;
        }
        killed(shooter);
        CHAINS.remove(shooter.getUUID());
        ItemStack held = shooter.getMainHandItem();
        perks.forEach(p -> p.onKill().killed(shooter, held));
    }

    static void onTooltip(ItemTooltipEvent e) {
        for (GunPerk p : on(e.getItemStack())) {
            e.getToolTip().add(Component.translatable("item.exile_tinkers." + p.id()).withStyle(ChatFormatting.BLUE));
        }
    }

    @Override
    public boolean handles(ItemStack held) {
        return Gunsmith.adapter(held).isPresent();
    }

    @Override
    public boolean fits(ItemStack held, ItemStack fitting) {
        if (!(fitting.getItem() instanceof PerkItem item) || !handles(held)) {
            return false;
        }
        String only = GunPerk.ONLY_ON.get(item.perk());
        if (only != null && !only.equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()).toString())) {
            return false;
        }
        return on(held).stream().noneMatch(p -> p.kind() == item.perk().kind());
    }

    @Override
    public boolean seat(ItemStack held, ItemStack fitting, ServerPlayer smith) {
        if (!fits(held, fitting)) {
            return false;
        }
        List<String> ids = ids(held);
        ids.add(((PerkItem) fitting.getItem()).perk().id());
        ids(held, ids);
        changed(held, smith);
        return true;
    }

    @Override
    public ItemStack unseat(ItemStack held, ServerPlayer smith) {
        List<String> ids = ids(held);
        if (ids.isEmpty()) {
            return ItemStack.EMPTY;
        }
        String last = ids.removeLast();
        ids(held, ids);
        changed(held, smith);
        Optional<Item> item = ITEMS.getEntries().stream().map(h -> (Item) h.get())
                .filter(i -> i instanceof PerkItem p && p.perk().id().equals(last)).findFirst();
        return item.map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    @Override
    public com.cybersicilian.exile.rules.Skill skill() {
        return com.cybersicilian.exile.rules.Skill.GUNSMITHING;
    }

    /** Tells the gun's adapter its perks changed (no smith, as in a GameTest: nothing to rewrite with). */
    private static void changed(ItemStack gun, ServerPlayer smith) {
        if (smith != null) {
            Gunsmith.adapter(gun).ifPresent(a -> a.perksChanged(gun, smith.registryAccess()));
        }
    }

    private static List<String> ids(ItemStack gun) {
        List<String> out = new ArrayList<>();
        CompoundTag tag = gun.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        for (Tag t : tag.getList(KEY, Tag.TAG_STRING)) out.add(t.getAsString());
        return out;
    }

    private static void ids(ItemStack gun, List<String> ids) {
        ListTag list = new ListTag();
        ids.forEach(id -> list.add(StringTag.valueOf(id)));
        CustomData.update(DataComponents.CUSTOM_DATA, gun, tag -> {
            if (ids.isEmpty()) tag.remove(KEY);
            else tag.put(KEY, list);
        });
    }
}
