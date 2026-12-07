package com.cybersicilian.exile_core.critters.vat;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.BestiaryBook;
import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.critters.NettedCritterItem;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Genome samples for the cloning vat (#2360): what a creature is, as its saved data with everything that makes it one
 * individual stripped (where it stands, its id, its gear, its owner). A sample comes two ways:
 * <ul>
 *   <li>a <b>netted critter</b> ({@link CritterNet}): the creature itself, whole in the net;</li>
 *   <li>a <b>gene swab</b> ({@link GeneSwabItem}, {@value #SWAB_PATH}): wiped on living livestock or a critter, it
 *   holds the sample in its {@code entity_data}.</li>
 * </ul>
 * Only livestock ({@code #exile_core:livestock}) and critters (the bestiary's kind) are clonable; never a boss or
 * townsfolk, whatever a tag says. Registers the swab itself ({@link RegisterEvent}), so {@code ExileCore} needs no line.
 */
public final class Genomes {
    static final String SWAB_PATH = "gene_swab";
    public static final ResourceLocation SWAB_ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, SWAB_PATH);
    public static final DeferredHolder<Item, GeneSwabItem> SWAB = DeferredHolder.create(Registries.ITEM, SWAB_ID);
    public static final TagKey<EntityType<?>> LIVESTOCK =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "livestock"));
    /** What makes a creature one individual: left out of a sample, so a clone is new. */
    private static final List<String> INDIVIDUAL = List.of("UUID", "Pos", "Motion", "Rotation", "Leash", "Passengers",
            "Owner", "Brain", "Health", "HurtTime", "HurtByTimestamp", "DeathTime", "FallDistance", "Fire", "Air",
            "OnGround", "PortalCooldown", "Tags", "active_effects", "ArmorItems", "HandItems", "ArmorDropChances",
            "HandDropChances", "body_armor_item", "body_armor_drop_chance", "Items", "SaddleItem", "DecorItem",
            "ChestedHorse", "InLove", "LoveCause", "Age", "ForcedAge", "CustomName", "CustomNameVisible", "Sitting");

    private Genomes() {}

    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void register(RegisterEvent e) {
            e.register(Registries.ITEM, helper -> helper.register(SWAB_ID, new GeneSwabItem(new Item.Properties().stacksTo(16))));
        }
    }

    /** Livestock or a critter, and never a boss or townsfolk. */
    public static boolean clonable(EntityType<?> type) {
        Optional<BestiaryEntry.Kind> kind = BestiaryBook.of(BuiltInRegistries.ENTITY_TYPE.getKey(type)).map(BestiaryEntry::kind);
        if (kind.map(k -> k == BestiaryEntry.Kind.BOSS || k == BestiaryEntry.Kind.TOWNSFOLK).orElse(false)) return false;
        return type.is(LIVESTOCK) || kind.map(k -> k == BestiaryEntry.Kind.CRITTER).orElse(false);
    }

    /** A living, clonable creature that isn't a player. */
    public static boolean clonable(LivingEntity e) {
        return e.isAlive() && !(e instanceof Player) && clonable(e.getType());
    }

    /** A sampled swab of {@code e}: its genome, stripped of the individual. Empty when it can't be saved. */
    public static ItemStack sample(LivingEntity e) {
        CompoundTag saved = new CompoundTag();
        if (!e.save(saved)) return ItemStack.EMPTY;
        ItemStack swab = new ItemStack(SWAB.get());
        swab.set(DataComponents.ENTITY_DATA, CustomData.of(strip(saved)));
        return swab;
    }

    /** The genome a sample holds (a sampled swab or a netted critter), if it is a clonable creature. */
    public static Optional<CompoundTag> genome(ItemStack stack) {
        CompoundTag tag = null;
        if (stack.is(SWAB.get())) {
            CustomData data = stack.get(DataComponents.ENTITY_DATA);
            if (data != null) tag = data.copyTag();
        } else {
            NettedCritterItem.Netted netted = stack.get(CritterNet.NETTED.get());
            if (netted != null) tag = strip(netted.entity().copyTag());
        }
        if (tag == null) return Optional.empty();
        CompoundTag genome = tag;
        return EntityType.by(genome).filter(t -> clonable(t)).map(t -> genome);
    }

    /** The creature a sample holds, by its kind's name; empty when it holds none. */
    public static Optional<Component> name(ItemStack stack) {
        return genome(stack).flatMap(EntityType::by).map(EntityType::getDescription);
    }

    /** The common individual keys, then the creature's own ({@link GenomeStrips}, #2611). */
    private static CompoundTag strip(CompoundTag saved) {
        for (String key : INDIVIDUAL) saved.remove(key);
        GenomeStrips.strip(saved);
        return saved;
    }
}
