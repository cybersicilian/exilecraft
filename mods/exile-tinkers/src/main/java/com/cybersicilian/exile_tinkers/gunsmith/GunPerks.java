package com.cybersicilian.exile_tinkers.gunsmith;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.vise.ItemFitter;
import com.cybersicilian.exile_tinkers.vise.Vise;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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

    /** How much harder a round from {@code gun} hits {@code target}: every seated perk's multiplier, together. */
    public static double damage(ItemStack gun, LivingEntity target) {
        double m = 1.0;
        for (GunPerk p : on(gun)) m *= p.damage().against(target);
        return m;
    }

    static void onHurt(LivingIncomingDamageEvent e) {
        Entity round = e.getSource().getDirectEntity();
        if (round == null || e.getEntity().level().isClientSide) {
            return;
        }
        ItemStack gun = Gunsmith.firedFrom(round);
        if (!gun.isEmpty()) {
            double m = damage(gun, e.getEntity());
            if (m != 1.0) {
                e.setAmount((float) (e.getAmount() * m));
            }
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
