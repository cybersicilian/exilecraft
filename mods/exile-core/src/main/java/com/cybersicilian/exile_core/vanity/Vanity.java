package com.cybersicilian.exile_core.vanity;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.vanity.VanityContainer.VanitySlot;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.dye.DyeSlot;
import com.cybersicilian.exile_core.vanity.dye.Dyes;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Vanity: four places mirroring the armour column and a cape place, in every inventory menu (vanilla's, Exile's, a worn
 * backpack's), each view placing them by its {@link VanityLayout}. What is in them is drawn instead of the armour, but
 * it gives nothing; only clothes and cloaks resist what they resist there ({@code resist/Resistances}). Cloaks are banners worn on the back: a banner and string make one, carrying the banner's colour and
 * pattern; clothes ({@link Clothes}) are worn in the other four. Items tagged {@code exile_core:vanity_only} are
 * cosmetics the gear rule keeps out of the armour slots: equipping one puts it in its vanity place instead. Each place has a dye slot too ({@link Dyes}): what it holds
 * colours that row.
 */
public final class Vanity {
    private Vanity() {}

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    private static final DeferredRegister.Items ITEM_REG = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExileCore.MODID);

    public static final Supplier<AttachmentType<VanityItems>> ITEMS = ATTACHMENTS.register("vanity",
            () -> AttachmentType.serializable(VanityItems::new).copyOnDeath().build());
    public static final DeferredItem<CloakItem> CLOAK = ITEM_REG.register("cloak",
            () -> new CloakItem(new Item.Properties().stacksTo(1).component(DataComponents.BASE_COLOR, DyeColor.WHITE)));
    public static final Supplier<RecipeSerializer<CloakRecipe>> CLOAK_RECIPE =
            SERIALIZERS.register("cloak", () -> new SimpleCraftingRecipeSerializer<>(CloakRecipe::new));

    public static final TagKey<Item> VANITY_ONLY = TagKey.create(Registries.ITEM, id("vanity_only"));
    public static final TagKey<Item> CAPES = TagKey.create(Registries.ITEM, id("capes"));
    public static final ResourceLocation EMPTY_CAPE_SLOT = id("item/empty_slot_cape");

    /** Vanilla's inventory screen: the offhand moves below the crafting grid, right of the cape ({@link VanityLayout#VANILLA}). */
    public static final int OFFHAND_X = 152, BOTTOM_Y = 62;
    /** Menu index of vanilla's offhand slot. */
    public static final int OFFHAND_INDEX = 45;

    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        ITEM_REG.register(modBus);
        SERIALIZERS.register(modBus);
        Dyes.init(modBus);
        Clothes.init(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.TOOLS_AND_UTILITIES) return;
            for (DyeColor c : DyeColor.values()) e.accept(CloakItem.of(c));
        });
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(VanityPayload.TYPE, VanityPayload.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> msg.apply(ctx.player()))));
        NeoForge.EVENT_BUS.addListener(Vanity::onEquip);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer target && e.getEntity() instanceof ServerPlayer watcher) {
                ToClient.send(watcher, VanityPayload.of(target));
            }
        });
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.vanity.client.VanityClient.init(modBus);
    }

    /**
     * The menu slots for {@code owner}'s vanity places, then their row dyes, each in place order, where {@code at} puts
     * them (called from an inventory menu's constructor, which adds them after its own so none of its indices move).
     * While {@code shut} says so they take nothing.
     */
    public static List<Slot> slots(Player owner, VanityLayout at, BooleanSupplier shut) {
        VanityContainer c = new VanityContainer(owner, shut);
        List<Slot> out = new ArrayList<>();
        for (Place p : Place.values()) out.add(new VanitySlot(c, p, at.x(p, false), at.y(p)));
        for (Place p : Place.values()) out.add(new DyeSlot(c, p, at.x(p, true), at.y(p)));
        return out;
    }

    public static List<Slot> slots(Player owner, VanityLayout at) { return slots(owner, at, () -> false); }

    /** How a menu puts a stack back in its bag (your rows and hotbar, and a worn pack's rows where it has them). */
    @FunctionalInterface
    public interface Bag {
        /** True when anything moved. */
        boolean take(ItemStack stack);
    }

    /**
     * Shift-click in any inventory menu with the vanity slots ({@code vanity}, from {@link #slots}): out of a vanity or
     * dye slot goes to the bag; from the bag ({@code inBag}), a cosmetic (vanity-only, or a cape) goes to its free
     * place and a dye to the first empty dye slot, one per click. Null when neither applies: the menu moves the stack its
     * own way.
     */
    @Nullable
    public static ItemStack quickMove(Slot slot, boolean inBag, List<Slot> vanity, Bag bag) {
        if (!slot.hasItem()) return null;
        ItemStack stack = slot.getItem();
        if (slot.container instanceof VanityContainer) {
            ItemStack before = stack.copy();
            if (!bag.take(stack)) return ItemStack.EMPTY;
            slot.setByPlayer(ItemStack.EMPTY, before);
            return before;
        }
        boolean look = stack.is(VANITY_ONLY) || stack.is(CAPES);
        if (!inBag || !look && !Dyes.fits(stack)) return null;
        for (Slot v : vanity) {
            if ((look ? v instanceof VanitySlot : v instanceof DyeSlot) && !v.hasItem() && v.mayPlace(stack)) {
                v.setByPlayer(stack.split(1), ItemStack.EMPTY);
                slot.setChanged();
                return ItemStack.EMPTY;   // one per click: an empty return ends the menu's shift-click loop
            }
        }
        return null;
    }

    /** Whether {@code stack} may sit in place {@code p}: a cape on the back, anything wearable over its armour slot. */
    public static boolean fits(Place p, ItemStack stack, Player player) {
        if (stack.isEmpty()) return true;
        if (p == Place.CAPE) return stack.is(CAPES);
        return !stack.is(CAPES) && stack.canEquip(p.over, player);
    }

    /** What to draw in armour slot {@code slot} of {@code player}: their vanity item there, else what they wear. */
    public static ItemStack shown(Player player, EquipmentSlot slot, ItemStack worn) {
        Place p = Place.over(slot);
        if (p == null) return worn;
        ItemStack v = player.getData(ITEMS.get()).get(p);
        return v.isEmpty() ? worn : v;
    }

    /** The cloak on {@code player}'s back, or empty. */
    public static ItemStack cape(Player player) { return player.getData(ITEMS.get()).get(Place.CAPE); }

    /** Puts {@code stack} in a vanity place, as everyone sees it; returns what was there. */
    public static ItemStack wear(ServerPlayer player, Place p, ItemStack stack) {
        VanityItems items = player.getData(ITEMS.get());
        ItemStack before = items.get(p);
        items.set(p.ordinal(), stack);
        broadcast(player);
        player.inventoryMenu.broadcastChanges();
        return before;
    }

    /** Sends {@code player}'s vanity to everyone tracking them (the owner has it through the menu). */
    static void broadcast(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntity(player, VanityPayload.of(player));
    }

    /** A vanity-only cosmetic put on as armour goes to its vanity place instead (or back to the bag if that is full). */
    private static void onEquip(LivingEquipmentChangeEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || !e.getSlot().isArmor()) return;
        ItemStack to = e.getTo();
        if (!to.is(VANITY_ONLY)) return;
        Place p = Place.over(e.getSlot());
        ItemStack moved = to.copy();
        player.setItemSlot(e.getSlot(), ItemStack.EMPTY);
        VanityItems items = player.getData(ITEMS.get());
        Consumer<ItemStack> toBag = s -> { if (!player.getInventory().add(s)) player.drop(s, false); };
        if (p != null && items.get(p).isEmpty()) {
            wear(player, p, moved);
            Cue.done(player.serverLevel(), player.blockPosition());
        } else {
            toBag.accept(moved);
            Cue.no(player);
        }
    }
}
