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
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.Accessor;
import snownee.jade.api.IBlockComponentProvider;
import net.minecraft.world.level.block.Block;
import com.cybersicilian.exile_core.storage.ShownThings;
import com.cybersicilian.exile_core.house.HomeCollections;
import com.cybersicilian.exile_core.skills.SecondGlance;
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
 *   <li><b>Tells</b>: a red mark on a creature's panel while it is about to strike at you
 *       ({@link ObservationPerks#tell}).</li>
 *   <li><b>Weak Spot</b>: a parted creature's panel names the part that breaks first ({@link ObservationPerks#weakSpot}),
 *       by its id made plain ("left_shin": Left shin) unless {@code exile_core.part.<id>} names it.</li>
 *   <li><b>Appraiser</b>: an item frame's panel shows what its item would fetch at market: the largest coin it comes
 *       to, then the sum ({@link ShopValues#appraise}, sent by the server to holders only).</li>
 *   <li><b>Long Look</b>: when nothing is within the panel's own reach, it looks again twice as far (a ray-trace
 *       callback in {@link ObservationClient}; the client knows the perk from {@code FightSync}).</li>
 * </ul>
 * Jade alone loads this class, so the pack runs without Jade.
 */
@WailaPlugin
public final class ObservationJade implements IWailaPlugin {
    static final ResourceLocation APPRAISE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "appraise"),
            TELL = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tell"),
            WEAK_SPOT = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "weak_spot");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Glance.BLOCK, Block.class);
        registration.registerEntityDataProvider(Glance.ENTITY, Entity.class);
        registration.registerBlockDataProvider(OnDisplay.INSTANCE,Block.class);
        registration.registerEntityDataProvider(Appraise.INSTANCE, ItemFrame.class);
        registration.registerEntityDataProvider(Tell.INSTANCE, LivingEntity.class);
        registration.registerEntityDataProvider(WeakSpot.INSTANCE, LivingEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(OnDisplay.INSTANCE,Block.class);
        registration.registerEntityComponent(Appraise.INSTANCE, ItemFrame.class);
        registration.registerEntityComponent(Tell.INSTANCE, LivingEntity.class);
        registration.registerEntityComponent(WeakSpot.INSTANCE, LivingEntity.class);
        registration.addRayTraceCallback((hit, accessor, original) -> accessor != null ? accessor : ObservationClient.farther(registration));
    }

    static final class Glance<A extends Accessor<?>> implements StreamServerDataProvider<A,String> {
        static final Glance<BlockAccessor> BLOCK = new Glance<>();
        static final Glance<EntityAccessor> ENTITY = new Glance<>();
        private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"second_glance");

        @Override public String streamData(A a) {
            if (!(a.getPlayer() instanceof ServerPlayer p)) return null;
            if (a instanceof BlockAccessor b) return SecondGlance.read(p,null,b.getPosition(),false);
            return a instanceof EntityAccessor e ? SecondGlance.read(p,e.getEntity(),null,false) : null;
        }
        @Override public ResourceLocation getUid() { return ID; }
        @Override public StreamCodec<RegistryFriendlyByteBuf,String> streamCodec() { return ByteBufCodecs.STRING_UTF8.cast(); }
        void show(ITooltip tip, A accessor) {
            decodeFromData(accessor).ifPresent(s -> tip.add(Component.literal("◇ " + s).withStyle(ChatFormatting.AQUA)));
        }
    }

    private static void price(ITooltip tip, long copper) {
        if (copper <= 0) return;
        var helper = IElementHelper.get();
        var coins = Purse.asCoins(copper);
        if (!coins.isEmpty()) {
            tip.add(helper.smallItem(coins.getFirst()));
            tip.append(helper.spacer(2,0));
            tip.append(helper.text(Component.literal(Purse.format(copper))));
        } else tip.add(Component.literal(Purse.format(copper)));
    }

    enum OnDisplay implements IBlockComponentProvider, StreamServerDataProvider<BlockAccessor, Long> {
        INSTANCE;
        @Override public Long streamData(BlockAccessor a) {
            if (!a.getBlockState().is(HomeCollections.DISPLAYS) || !(a.getPlayer() instanceof ServerPlayer p)
                    || !ExileSkills.has(p, ObservationPerks.APPRAISER) || a.getBlockEntity() == null) return null;
            long total = 0;
            for (var stack : ShownThings.of(a.getBlockEntity()).items()) {
                long value = ShopValues.appraise(p,stack);
                if (value > 0) total += Math.min(value, Long.MAX_VALUE-total);
            }
            return total;
        }
        @Override public void appendTooltip(ITooltip tip, BlockAccessor a, IPluginConfig config) {
            decodeFromData(a).ifPresent(value -> price(tip,value));
        }
        @Override public ResourceLocation getUid() { return APPRAISE; }
        @Override public StreamCodec<RegistryFriendlyByteBuf,Long> streamCodec() { return ByteBufCodecs.VAR_LONG.cast(); }
        @Override public int getDefaultPriority() { return TooltipPosition.BODY; }
    }

    enum Appraise implements IEntityComponentProvider, StreamServerDataProvider<EntityAccessor, Long> {
        INSTANCE;

        @Override public void appendTooltip(ITooltip tip, EntityAccessor a, IPluginConfig config) {
            decodeFromData(a).ifPresent(value -> price(tip,value));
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

    /** Tells: the creature is about to strike at the looker; a red mark at the head of its panel. */
    enum Tell implements IEntityComponentProvider, StreamServerDataProvider<EntityAccessor, Boolean> {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            if (decodeFromData(accessor).orElse(false)) {
                tooltip.add(IElementHelper.get().text(Component.literal("\u2694").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
            }
        }

        @Override
        @Nullable
        public Boolean streamData(EntityAccessor accessor) {
            return accessor.getPlayer() instanceof ServerPlayer p && ObservationPerks.tell(p, accessor.getEntity()) ? Boolean.TRUE : null;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Boolean> streamCodec() { return ByteBufCodecs.BOOL.cast(); }

        @Override
        public ResourceLocation getUid() { return TELL; }

        @Override
        public int getDefaultPriority() { return TooltipPosition.HEAD + 100; }
    }

    /** Weak Spot: the part of a parted creature that breaks first, by name. */
    enum WeakSpot implements IEntityComponentProvider, StreamServerDataProvider<EntityAccessor, String> {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            decodeFromData(accessor).filter(id -> !id.isEmpty()).ifPresent(id -> tooltip.add(IElementHelper.get().text(
                    Component.literal("\u25CE ").withStyle(ChatFormatting.GOLD).append(Component.translatableWithFallback(
                            "exile_core.part." + id, plain(id)).withStyle(ChatFormatting.WHITE)))));
        }

        /** "left_shin" as "Left shin". */
        static String plain(String id) {
            String words = id.replace('_', ' ').trim();
            return words.isEmpty() ? id : Character.toUpperCase(words.charAt(0)) + words.substring(1);
        }

        @Override
        @Nullable
        public String streamData(EntityAccessor accessor) {
            return accessor.getPlayer() instanceof ServerPlayer p
                    ? ObservationPerks.weakSpot(p, accessor.getEntity()).orElse(null) : null;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, String> streamCodec() { return ByteBufCodecs.STRING_UTF8.cast(); }

        @Override
        public ResourceLocation getUid() { return WEAK_SPOT; }

        @Override
        public int getDefaultPriority() { return TooltipPosition.BODY; }
    }
}
