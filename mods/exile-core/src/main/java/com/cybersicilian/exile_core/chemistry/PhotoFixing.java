package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Fixing photographs (#987). Exposure film developed with salt alone (Talbot's stabilising bath, Act 2) carries
 * {@value #UNFIXED} in its custom data, set by the developing recipe's result; the lightroom copies it onto each print
 * it makes from that roll ({@code mixin/LightroomFixMixin}). An unfixed print a player carries in daylight under open
 * sky darkens: after {@link #FADE_CHECKS} such checks, a check every {@link #CHECK_TICKS} ticks, it becomes an aged
 * photograph (Exposure's own ageing, the frame kept). Film fixed with hypo (sodium thiosulfate, Act 3) carries no mark,
 * and neither do its prints, Create's developing line or loot photographs. Reads Exposure's items by id, so Core needs
 * no Exposure classes, and does nothing when Exposure is absent.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class PhotoFixing {
    /** Custom-data key of an unfixed roll or print. */
    public static final String UNFIXED = "exile_core:unfixed";
    /** Custom-data key: how many sunlit checks an unfixed print has seen. */
    static final String SUNLIT = "exile_core:sunlit";
    static final int CHECK_TICKS = 100;
    /** Six minutes of carried daylight. */
    static final int FADE_CHECKS = 72;

    private static final ResourceLocation PHOTOGRAPH = ResourceLocation.fromNamespaceAndPath("exposure", "photograph");
    private static final ResourceLocation AGED = ResourceLocation.fromNamespaceAndPath("exposure", "aged_photograph");

    private PhotoFixing() {}

    public static boolean unfixed(ItemStack s) {
        CustomData data = s.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains(UNFIXED);
    }

    /** The lightroom made {@code print} from {@code film}: an unfixed roll gives an unfixed print. */
    public static void carry(ItemStack film, ItemStack print) {
        if (print.isEmpty() || !unfixed(film)) return;
        CustomData.update(DataComponents.CUSTOM_DATA, print, t -> t.putBoolean(UNFIXED, true));
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % CHECK_TICKS != 0) return;
        ServerLevel level = p.serverLevel();
        if (!level.isDay() || !level.canSeeSky(p.blockPosition().above())) return;
        Item photo = BuiltInRegistries.ITEM.get(PHOTOGRAPH);
        Item aged = BuiltInRegistries.ITEM.get(AGED);
        if (photo == Items.AIR || aged == Items.AIR) return;   // Exposure is not loaded
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(photo) || !unfixed(s)) continue;
            CompoundTag tag = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            int seen = tag.getInt(SUNLIT) + 1;
            if (seen < FADE_CHECKS) {
                CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putInt(SUNLIT, seen));
                continue;
            }
            ItemStack faded = s.transmuteCopy(aged, s.getCount());
            CustomData.update(DataComponents.CUSTOM_DATA, faded, t -> {
                t.remove(UNFIXED);
                t.remove(SUNLIT);
            });
            if (faded.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).isEmpty()) faded.remove(DataComponents.CUSTOM_DATA);
            inv.setItem(i, faded);
        }
    }

    /** An unfixed roll or print says so on its card (plain words, #987). */
    @SubscribeEvent
    static void tooltip(ItemTooltipEvent e) {
        if (unfixed(e.getItemStack())) {
            e.getToolTip().add(Component.translatable("exile_core.photo.unfixed").withStyle(ChatFormatting.GRAY));
        }
    }
}
