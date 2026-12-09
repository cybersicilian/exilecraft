package com.cybersicilian.exile_core.resist;

import com.cybersicilian.exile.rules.resist.Resist;
import com.cybersicilian.exile.rules.resist.Resists;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.Affinities;
import com.cybersicilian.exile_core.vanity.ClothesItem;
import com.cybersicilian.exile_core.vanity.CloakItem;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityItems;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * What worn clothes and armour resist (docs/resistances.md). An item's pips are the synced data map
 * {@code exile_core:resistances}, plus what a mod reads off the stack ({@link #add}: Exile Tinkers, its material).
 * Armour counts from its slot, and clothes and cloaks from their vanity place; armour worn there is a look only.
 * Damage in the tag {@code exile_core:resists/<id>} lands by the wearer's pips, and so does a sickness's dose.
 * What the body itself resists for a while (a brewed draught: hearthblood's cold) adds through {@link #addBody}.
 */
public final class Resistances {
    private static final Codec<Resist> NAME = Codec.STRING.comapFlatMap(
            s -> Resist.byId(s).map(DataResult::success).orElseGet(() -> DataResult.error(() -> "unknown resistance " + s)), Resist::id);
    public static final Codec<Resists> CODEC = Codec.unboundedMap(NAME, Codec.intRange(Resists.MIN, Resists.MAX)).xmap(Resists::new, Resists::pips);
    public static final DataMapType<Item, Resists> ITEMS = DataMapType.builder(id("resistances"), Registries.ITEM, CODEC).synced(CODEC, false).build();

    private static final Map<Resist, TagKey<DamageType>> DAMAGE = new EnumMap<>(Resist.class);
    static {
        for (Resist r : Resist.values()) DAMAGE.put(r, TagKey.create(Registries.DAMAGE_TYPE, id("resists/" + r.id())));
    }

    private static final List<BiFunction<ItemStack, HolderLookup.Provider, Resists>> SOURCES = new CopyOnWriteArrayList<>();

    private static final List<Function<LivingEntity, Resists>> BODY = new CopyOnWriteArrayList<>();

    private Resistances() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterDataMapTypesEvent.class, e -> e.register(ITEMS));
        NeoForge.EVENT_BUS.addListener(Resistances::onDamage);
    }

    /** Adds what a mod reads off a stack: the stack and the registries in, its pips out. */
    public static void add(BiFunction<ItemStack, HolderLookup.Provider, Resists> source) { SOURCES.add(source); }

    /** Adds pips a creature has on itself rather than worn: the creature in, its pips out. */
    public static void addBody(Function<LivingEntity, Resists> source) { BODY.add(source); }

    /** One piece's pips. */
    public static Resists of(ItemStack stack, HolderLookup.Provider registries) {
        if (stack.isEmpty()) return Resists.NONE;
        Resists out = stack.getItemHolder().getData(ITEMS);
        if (out == null) out = Resists.NONE;
        for (BiFunction<ItemStack, HolderLookup.Provider, Resists> s : SOURCES) out = out.plus(s.apply(stack, registries));
        return out;
    }

    /** Everything a creature wears, summed. */
    public static Resists worn(LivingEntity e) {
        HolderLookup.Provider registries = e.registryAccess();
        Resists out = Resists.NONE;
        for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmor()) out = out.plus(of(e.getItemBySlot(slot), registries));
        if (e instanceof Player p) {
            VanityItems vanity = p.getData(Vanity.ITEMS.get());
            for (VanityItems.Place place : VanityItems.Place.values()) {
                ItemStack s = vanity.get(place);
                if (s.getItem() instanceof ClothesItem || s.getItem() instanceof CloakItem) out = out.plus(of(s, registries));
            }
        }
        for (Function<LivingEntity, Resists> b : BODY) out = out.plus(b.apply(e));
        return out;
    }

    /** The share of a harm that lands on a creature as it is dressed, and as a player's affinity has it. */
    public static double lands(LivingEntity e, Resist r) {
        double lands = Resists.lands(worn(e).get(r));
        return NicheActs.real(e) ? lands * Affinities.share((ServerPlayer) e, r) : lands;
    }

    /** What resists this damage, if anything does. */
    @Nullable
    public static Resist against(DamageSource source) {
        for (Map.Entry<Resist, TagKey<DamageType>> d : DAMAGE.entrySet()) if (source.is(d.getValue())) return d.getKey();
        return null;
    }

    private static void onDamage(LivingIncomingDamageEvent e) {
        Resist r = e.getAmount() > 0 ? against(e.getSource()) : null;
        if (r == null) return;
        double lands = lands(e.getEntity(), r);
        if (lands != 1) e.setAmount((float) (e.getAmount() * lands));
    }
}
