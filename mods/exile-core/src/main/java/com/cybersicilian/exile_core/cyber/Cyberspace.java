package com.cybersicilian.exile_core.cyber;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Cyberspace as an extension of Applied Energistics (Ian, 2026-12-05, #2375): the pack's two things for it. The
 * <b>Cyberspace store</b> is a storage cell for an ME drive whose goods are not in the cell: they stand as tiny
 * blocks on a floor in its owner's Cyberspace ({@link StoreLedger}; AE2's side is {@code compat/ae2/CyberStores}).
 * The <b>neural jack</b>, worn on the head, lets its wearer jack in at any ME terminal and walk that floor
 * ({@code compat/ae2/CyberJack}). Both are plain items here, so they exist with or without AE2; nothing they do
 * runs without it.
 */
public final class Cyberspace {
    private Cyberspace() {}

    /** The per-player pocket world the Virtual Machine opens (the Cyberspace mod's own dimension). */
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath("cyberspace", "cyberspace_dimension"));
    /** ME terminals a jack takes: the terminal parts, by their items. */
    public static final TagKey<Item> TERMINALS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "me_terminals"));

    private static final String OWNER = "exile_cyber_owner", OWNER_NAME = "exile_cyber_owner_name";

    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredItem<StoreItem> STORE = ITEMS.registerItem("cyberspace_store", StoreItem::new,
            new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> JACK = ITEMS.registerSimpleItem("neural_jack", new Item.Properties().stacksTo(1));

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                e.accept(STORE.get());
                e.accept(JACK.get());
            }
        });
    }

    /** Whose Cyberspace a store's goods stand in; empty for a store nobody has taken up yet. */
    public static Optional<UUID> owner(ItemStack store) {
        CustomData data = store.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(OWNER)) return Optional.empty();
        try {
            return Optional.of(UUID.fromString(data.copyTag().getString(OWNER)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Ties a store to a player: its goods stand in their Cyberspace from now on. */
    public static void bind(ItemStack store, Player player) {
        CustomData.update(DataComponents.CUSTOM_DATA, store, (CompoundTag tag) -> {
            tag.putString(OWNER, player.getUUID().toString());
            tag.putString(OWNER_NAME, player.getGameProfile().getName());
        });
    }

    /** The store: used in the hand, it becomes the holder's. A store that is someone's stays theirs. */
    public static final class StoreItem extends Item {
        public StoreItem(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (owner(stack).isPresent()) return InteractionResultHolder.pass(stack);
            if (player instanceof ServerPlayer) {
                bind(stack, player);
                level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.6F);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        /** A store that is someone's carries their name. */
        @Override
        public Component getName(ItemStack stack) {
            CustomData data = stack.get(DataComponents.CUSTOM_DATA);
            if (data != null && data.contains(OWNER_NAME)) {
                return Component.translatable(getDescriptionId(stack) + ".of", data.copyTag().getString(OWNER_NAME));
            }
            return super.getName(stack);
        }
    }
}
