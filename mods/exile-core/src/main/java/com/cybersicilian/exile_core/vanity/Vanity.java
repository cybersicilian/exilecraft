package com.cybersicilian.exile_core.vanity;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.character.BareBody;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.vanity.VanityContainer.VanitySlot;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.dye.DyeSlot;
import com.cybersicilian.exile_core.vanity.dye.Dyes;
import com.cybersicilian.exile_core.vanity.dye.WarmthSync;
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
 * Vanity: four places mirroring the armour column, four beside them for what armour has no slot for (face, neck, waist,
 * hands) and a cape place, in every inventory menu (vanilla's, Exile's, a worn backpack's), each view placing them by its
 * {@link VanityLayout}. Any row can be hidden ({@link #toggle}): it then shows nothing, not even the armour under it. What is in them is drawn instead of the armour, but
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
    public static final Supplier<RecipeSerializer<CloakCutRecipe>> CLOAK_CUT_RECIPE =
            SERIALIZERS.register("cloak_cut", () -> new SimpleCraftingRecipeSerializer<>(CloakCutRecipe::new));

    public static final TagKey<Item> VANITY_ONLY = TagKey.create(Registries.ITEM, id("vanity_only"));
    /** Cosmetics with a head model but no helmet equip rule. Kept separate from starter clothes and restyling. */
    public static final TagKey<Item> VANITY_HEAD = TagKey.create(Registries.ITEM, id("vanity_head"));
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
        CloakItem.init(modBus);
        SERIALIZERS.register(modBus);
        Dyes.init(modBus);
        WarmthSync.init(modBus);
        Clothes.init(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeSections.APPAREL) return;
            for (DyeColor c : DyeColor.values()) e.accept(CloakItem.of(c));
        });
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(VanityHidePayload.TYPE, VanityHidePayload.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) msg.apply(p);
                }))
                .playToServer(VanityOutfitPayload.TYPE, VanityOutfitPayload.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) msg.apply(p);
                })));
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(VanityPayload.TYPE, VanityPayload.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> msg.apply(ctx.player()))));
        NeoForge.EVENT_BUS.addListener(Vanity::onEquip);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer target && e.getEntity() instanceof ServerPlayer watcher) {
                ToClient.send(watcher, VanityPayload.of(target));
            }
        });
        // The owner's own hidden rows and outfit tab, for a client whose player is new (a join, a respawn, a new dimension).
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> sendOwn(e.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> sendOwn(e.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> sendOwn(e.getEntity()));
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
        for (Place p : Place.values()) out.add(new VanitySlot(c, p, at.x(p, false), at.y(p), at.has(p)));
        for (Place p : Place.values()) out.add(new DyeSlot(c, p, at.x(p, true), at.y(p), at.has(p)));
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
        boolean look = stack.is(VANITY_ONLY) || stack.is(CAPES) || stack.is(VANITY_HEAD);
        if (!inBag || !look && !Dyes.fits(stack)) return null;
        for (Slot v : vanity) {
            if ((look ? v instanceof VanitySlot : v instanceof DyeSlot) && v.isActive() && !v.hasItem() && v.mayPlace(stack)) {
                v.setByPlayer(stack.split(1), ItemStack.EMPTY);
                slot.setChanged();
                return ItemStack.EMPTY;   // one per click: an empty return ends the menu's shift-click loop
            }
        }
        return null;
    }

    /** The items a place beside the armour takes: {@code exile_core:clothes/<place>} (a mod adds its own there). */
    public static TagKey<Item> tag(Place p) { return TagKey.create(Registries.ITEM, id("clothes/" + p.name().toLowerCase(java.util.Locale.ROOT))); }

    /**
     * Whether {@code stack} may sit in place {@code p}: a cape on the back, anything wearable over its armour slot, and
     * in a place beside the armour what its tag holds.
     */
    public static boolean fits(Place p, ItemStack stack, Player player) {
        if (stack.isEmpty()) return true;
        if (barred(player, p)) return false;
        if (stack.is(VANITY_HEAD)) return p == Place.HEAD;
        if (p == Place.CAPE) return stack.is(CAPES);
        if (p.beside()) return stack.is(tag(p));
        return !stack.is(CAPES) && stack.canEquip(p.over, player);
    }

    /**
     * What to draw in armour slot {@code slot} of {@code player}: their vanity item there, else what they wear; nothing
     * while that row is hidden.
     */
    public static ItemStack shown(Player player, EquipmentSlot slot, ItemStack worn) {
        Place p = Place.over(slot);
        if (p == null || barred(player, p)) return worn;
        VanityItems items = player.getData(ITEMS.get());
        if (items.hidden(p)) return ItemStack.EMPTY;
        ItemStack v = items.get(p);
        return v.isEmpty() ? worn : v;
    }

    /** What is shown in a vanity place, empty while its row is hidden (for the cape and the places beside the armour). */
    public static ItemStack worn(Player player, Place p) {
        VanityItems items = player.getData(ITEMS.get());
        return items.hidden(p) || barred(player, p) ? ItemStack.EMPTY : items.get(p);
    }

    /**
     * Whether {@code player}'s body takes nothing in place {@code p}: a place over an armour slot its species is bare in
     * (BareBody). Such a place is not offered, takes nothing and draws nothing.
     */
    public static boolean barred(Player player, Place p) {
        return p.over != null && BareBody.refuses(player, p.over);
    }

    /** Takes what a body can't wear off its barred places, and their row dyes, back to the bag (BareBody's tick). */
    public static void shed(ServerPlayer player) {
        VanityItems items = player.getData(ITEMS.get());
        boolean off = false;
        for (Place p : Place.values()) {
            if (!barred(player, p)) continue;
            for (int i : new int[] {p.ordinal(), VanityItems.dyeIndex(p)}) {
                ItemStack s = items.all().get(i);
                if (s.isEmpty()) continue;
                items.set(i, ItemStack.EMPTY);
                if (!player.getInventory().add(s) && !s.isEmpty()) player.drop(s, false);
                off = true;
            }
        }
        if (!off) return;
        broadcast(player);
        player.inventoryMenu.broadcastChanges();
    }

    /** The cloak on {@code player}'s back, or empty (also while the cape row is hidden). */
    public static ItemStack cape(Player player) { return worn(player, Place.CAPE); }

    /** Whether {@code player} hides row {@code p}. */
    public static boolean hidden(Player player, Place p) { return player.getData(ITEMS.get()).hidden(p); }

    /** Shows or hides a row, as everyone sees it. */
    public static void toggle(ServerPlayer player, Place p) {
        player.getData(ITEMS.get()).toggle(p);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, VanityPayload.of(player));
    }

    /**
     * Wears outfit {@code outfit} (#2152): the worn one is put away whole and that one comes out, in one click, as
     * everyone sees it. Anything it holds that the body can't wear now goes back to the bag ({@link #shed}).
     */
    public static void wearOutfit(ServerPlayer player, int outfit) {
        if (!player.getData(ITEMS.get()).wearOutfit(outfit)) return;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, VanityPayload.of(player));
        player.inventoryMenu.broadcastChanges();
        player.containerMenu.broadcastChanges();
        shed(player);
    }

    private static void sendOwn(Player p) {
        if (p instanceof ServerPlayer sp) ToClient.send(sp, VanityPayload.of(sp));
    }

    /** Inventory placement and direct wear both count a new hat once, on the server. */
    static void setPlace(Player player, int slot, ItemStack stack) {
        player.getData(ITEMS.get()).set(slot, stack);
        if (slot == Place.HEAD.ordinal() && player instanceof ServerPlayer sp && !stack.isEmpty()) {
            com.cybersicilian.exile_core.event.NicheMods.hatOn(sp, stack);
        }
    }

    /** Puts {@code stack} in a vanity place, as everyone sees it; returns what was there. */
    public static ItemStack wear(ServerPlayer player, Place p, ItemStack stack) {
        VanityItems items = player.getData(ITEMS.get());
        ItemStack before = items.get(p);
        setPlace(player, p.ordinal(), stack);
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
            Cue.no(player, Why.FULL);
        }
    }
}
