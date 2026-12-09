package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.LookLines;
import javax.annotation.Nullable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElementHelper;

/**
 * What a creature is doing, on its look-at card (#2517): the line a {@link LookLines} source gives, its icon then its
 * plain words, under the name. Exile Command's workers show their current work goal here. Jade alone loads this class.
 */
@WailaPlugin
public final class DoingJade implements IWailaPlugin {
    static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "doing");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerEntityDataProvider(Line.INSTANCE, LivingEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerEntityComponent(Line.INSTANCE, LivingEntity.class);
    }

    enum Line implements IEntityComponentProvider, StreamServerDataProvider<EntityAccessor, LookLines.Line> {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            decodeFromData(accessor).ifPresent(line -> {
                if (line.icon().isEmpty()) {
                    tooltip.add(IElementHelper.get().text(line.text()));
                } else {
                    ThiefJade.line(tooltip, IElementHelper.get().item(line.icon(), 0.5f), line.text());
                }
            });
        }

        /** Asked only when some mod says what creatures do. */
        @Override
        public boolean shouldRequestData(EntityAccessor accessor) {
            return LookLines.any();
        }

        @Override
        @Nullable
        public LookLines.Line streamData(EntityAccessor accessor) {
            return ThiefJade.looker(accessor) == null ? null : LookLines.of(accessor.getEntity()).orElse(null);
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, LookLines.Line> streamCodec() { return LookLines.Line.CODEC; }

        @Override
        public ResourceLocation getUid() { return UID; }

        @Override
        public int getDefaultPriority() { return ThiefJade.PRIORITY + 2; }
    }
}
