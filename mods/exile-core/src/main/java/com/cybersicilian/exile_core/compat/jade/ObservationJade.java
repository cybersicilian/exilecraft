package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.ShopValues;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.ObservationPerks;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.TooltipPosition;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElementHelper;

/**
 * Observation's perks on the look-at panel (#2421; the rest are in {@code skills/ObservationPerks}):
 * <ul>
 *   <li><b>Appraiser</b>: an item frame's panel shows what its item would fetch at market: the largest coin it comes
 *       to, then the sum ({@link ShopValues#appraise}, sent by the server to holders only).</li>
 *   <li><b>Long Look</b>: when nothing is within the panel's own reach, it looks again twice as far (a ray-trace
 *       callback in {@link ObservationClient}; the client knows the perk from {@code FightSync}).</li>
 * </ul>
 * Jade alone loads this class, so the pack runs without Jade.
 */
@WailaPlugin
public final class ObservationJade implements IWailaPlugin {
    static final ResourceLocation APPRAISE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "appraise");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerEntityDataProvider(Appraise.INSTANCE, ItemFrame.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerEntityComponent(Appraise.INSTANCE, ItemFrame.class);
        registration.addRayTraceCallback((hit, accessor, original) -> accessor != null ? accessor : ObservationClient.farther(registration));
    }

    /** Appraiser: the framed item's market worth, in copper. */
    enum Appraise implements IEntityComponentProvider, StreamServerDataProvider<EntityAccessor, Long> {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            decodeFromData(accessor).filter(c -> c > 0).ifPresent(copper -> {
                IElementHelper h = IElementHelper.get();
                List<ItemStack> coins = Purse.asCoins(copper);
                if (!coins.isEmpty()) {
                    tooltip.add(h.smallItem(coins.get(0)));
                    tooltip.append(h.spacer(2, 0));
                    tooltip.append(h.text(Component.literal(Purse.format(copper))));
                } else {
                    tooltip.add(h.text(Component.literal(Purse.format(copper))));
                }
            });
        }

        @Override
        @Nullable
        public Long streamData(EntityAccessor accessor) {
            if (!(accessor.getPlayer() instanceof ServerPlayer p) || !(accessor.getEntity() instanceof ItemFrame frame)
                    || frame.getItem().isEmpty() || !ExileSkills.has(p, ObservationPerks.APPRAISER)) return null;
            return ShopValues.appraise(p, frame.getItem());
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Long> streamCodec() { return ByteBufCodecs.VAR_LONG.cast(); }

        @Override
        public ResourceLocation getUid() { return APPRAISE; }

        @Override
        public int getDefaultPriority() { return TooltipPosition.BODY; }
    }
}
