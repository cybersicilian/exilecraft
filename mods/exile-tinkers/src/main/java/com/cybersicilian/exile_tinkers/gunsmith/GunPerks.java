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

    /** How long a kill opens the kill window (Kill Clip), in ticks. */
    static final int KILL_WINDOW = 100;
    /** Where each round last struck an entity (a projectile impact event), for the headshot test; weak, so rounds go. */
    private static final Map<Entity, Vec3> IMPACTS = java.util.Collections.synchronizedMap(new WeakHashMap<>());
    /** Per shooter: the game time their kill window shuts. */
    private static final Map<UUID, Long> KILLS = new ConcurrentHashMap<>();

    /** How much harder a round from {@code gun} lands for this hit: every seated perk's multiplier, together. */
    public static double damage(ItemStack gun, GunPerk.Hit hit) {
        double m = 1.0;
        for (GunPerk p : on(gun)) m *= p.damage().against(hit);
        return m;
    }

    /** The same, for a plain body shot on {@code target} by no one (no headshot, no kill window). */
    public static double damage(ItemStack gun, LivingEntity target) {
        return damage(gun, new GunPerk.Hit(target, null, false, false));
    }

    /** Whether {@code shooter}'s kill window is open now. */
    static boolean afterKill(LivingEntity shooter) {
        if (shooter == null) {
            return false;
        }
        Long until = KILLS.get(shooter.getUUID());
        return until != null && shooter.level().getGameTime() < until;
    }

    /** {@code shooter} has just killed with a round: opens their kill window. */
    static void killed(LivingEntity shooter) {
        KILLS.put(shooter.getUUID(), shooter.level().getGameTime() + KILL_WINDOW);
    }

    /**
     * A headshot: the round struck at or above the target's eyes less a quarter block. The impact point comes from the
     * projectile impact event when the gun mod posts one (Iron's does); else the round's own position is used.
     */
    static boolean headshot(Entity round, LivingEntity target) {
        Vec3 at = IMPACTS.getOrDefault(round, round.position());
        return at.y >= target.getEyeY() - 0.25;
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
        ItemStack gun = Gunsmith.firedFrom(round);
        if (!gun.isEmpty()) {
            LivingEntity shooter = e.getSource().getEntity() instanceof LivingEntity l ? l : null;
            double m = damage(gun, new GunPerk.Hit(e.getEntity(), shooter, headshot(round, e.getEntity()), afterKill(shooter)));
            if (m != 1.0) {
                e.setAmount((float) (e.getAmount() * m));
            }
        }
    }

    /** A kill by a round from a gun with Kill Clip opens the shooter's kill window (later on-kill perks hook here too). */
    static void onDeath(LivingDeathEvent e) {
        Entity round = e.getSource().getDirectEntity();
        if (round == null || e.getEntity().level().isClientSide || !(e.getSource().getEntity() instanceof LivingEntity shooter)) {
            return;
        }
        if (on(Gunsmith.firedFrom(round)).contains(GunPerk.KILL_CLIP)) {
            killed(shooter);
        }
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
        Optional<Item> item = ITEMS.getEntries().stream().map(h -> (Item) h.get())
                .filter(i -> i instanceof PerkItem p && p.perk().id().equals(last)).findFirst();
        return item.map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    @Override
    public com.cybersicilian.exile.rules.Skill skill() {
        return com.cybersicilian.exile.rules.Skill.GUNSMITHING;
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
