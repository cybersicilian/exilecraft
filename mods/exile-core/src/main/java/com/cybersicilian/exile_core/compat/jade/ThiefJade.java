package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile.rules.lockpick.LockRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.CrimeAccess;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.lockpick.LockSight;
import com.cybersicilian.exile_core.pickpocket.Pickpocket;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.TooltipPosition;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;

/**
 * The thief's look-at lines (docs/crime/thief.md), each an icon then a figure or a word or two, each from the server:
 * <ul>
 *   <li>Owner: a red hand and the owner's name on a block someone else owns ({@link CrimeAccess#ownerOf}), so taking
 *       or breaking it is a crime. Nothing when nobody owns it or the looker does.</li>
 *   <li>Lock: the lock's own item and what it is to the looker ({@link LockSight}): shut, open till dusk, theirs,
 *       picked, or a player's lock no pick opens.</li>
 *   <li>Lift: on a mark the looker could reach into right now (sneaking, empty-handed, behind it), the pickpocketing
 *       icon and the chance nobody catches the lift ({@link Pickpocket#liftChance}).</li>
 * </ul>
 * Each can be turned off in Jade's plugin settings. Jade alone loads this class, so the pack runs without Jade.
 */
@WailaPlugin
public final class ThiefJade implements IWailaPlugin {
    static final ResourceLocation OWNER = id("owner"), LOCK = id("lock"), LIFT = id("lift");
    static final ResourceLocation RED_HAND = id("crime/red_hand"), PICKPOCKET = id("ledger/skill/pickpocketing");
    /** An icon's size on the panel. */
    static final int ICON = 8;
    /** Under the name and the Systema line. */
    static final int PRIORITY = TooltipPosition.HEAD + 2;

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Owner.INSTANCE, Block.class);
        registration.registerBlockDataProvider(Lock.INSTANCE, Block.class);
        registration.registerEntityDataProvider(Lift.INSTANCE, LivingEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Owner.INSTANCE, Block.class);
        registration.registerBlockComponent(Lock.INSTANCE, Block.class);
        registration.registerEntityComponent(Lift.INSTANCE, LivingEntity.class);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path);
    }

    /** One line: the icon, a gap, the words. */
    static void line(ITooltip tooltip, IElement icon, Component text) {
        IElementHelper h = IElementHelper.get();
        tooltip.add(icon);
        tooltip.append(h.spacer(2, 0));
        tooltip.append(h.text(text));
    }

    /** The server's player behind a Jade request, or null on the client. */
    @Nullable
    static ServerPlayer looker(Accessor<?> a) {
        return a.getPlayer() instanceof ServerPlayer p && a.getLevel() instanceof ServerLevel ? p : null;
    }

    enum Owner implements IBlockComponentProvider, StreamServerDataProvider<BlockAccessor, Component> {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            decodeFromData(accessor).ifPresent(name -> line(tooltip, IElementHelper.get().sprite(RED_HAND, ICON, ICON),
                    name.copy().withStyle(ChatFormatting.RED)));
        }

        @Override
        @Nullable
        public Component streamData(BlockAccessor accessor) {
            ServerPlayer p = looker(accessor);
            if (p == null) return null;
            ServerLevel level = p.serverLevel();
            CrimeAccess crimes = ExileServices.crimes();
            return crimes.ownerOf(level, accessor.getPosition()).filter(o -> !Characters.is(p, o))
                    .map(o -> crimes.ownerName(level, o).orElseGet(() -> Component.translatable("exile_core.jade.owner.someone")))
                    .orElse(null);
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Component> streamCodec() { return ComponentSerialization.STREAM_CODEC; }

        @Override
        public ResourceLocation getUid() { return OWNER; }

        @Override
        public int getDefaultPriority() { return PRIORITY; }
    }

    enum Lock implements IBlockComponentProvider, StreamServerDataProvider<BlockAccessor, LockSight> {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            decodeFromData(accessor).ifPresent(sight -> {
                Level level = accessor.getLevel();
                LockRules.Access access = sight.access(level.getGameTime(), level.getDayTime());
                Component text = Component.translatable("exile_core.jade.lock." + access.name().toLowerCase(Locale.ROOT),
                        sight.item().getHoverName());
                line(tooltip, IElementHelper.get().item(sight.item(), 0.5f),
                        access.keepsOut() ? text.copy().withStyle(ChatFormatting.GOLD) : text);
            });
        }

        @Override
        @Nullable
        public LockSight streamData(BlockAccessor accessor) {
            var block=accessor.getBlockState().getBlock();
            if (block instanceof net.minecraft.world.level.block.DoorBlock
                    || block instanceof net.minecraft.world.level.block.FenceGateBlock) return null;
            ServerPlayer p = looker(accessor);
            return p == null ? null : LockSight.of(p.serverLevel(), accessor.getPosition(), p).orElse(null);
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, LockSight> streamCodec() { return LockSight.CODEC.cast(); }

        @Override
        public ResourceLocation getUid() { return LOCK; }

        @Override
        public int getDefaultPriority() { return PRIORITY + 1; }
    }

    enum Lift implements IEntityComponentProvider, StreamServerDataProvider<EntityAccessor, Integer> {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            decodeFromData(accessor).ifPresent(percent -> line(tooltip, IElementHelper.get().sprite(PICKPOCKET, ICON, ICON),
                    Component.translatable("exile_core.jade.lift", percent)));
        }

        /** Asked only while the looker could lift at all: sneaking with an empty hand. */
        @Override
        public boolean shouldRequestData(EntityAccessor accessor) {
            return ready(accessor.getPlayer());
        }

        @Override
        @Nullable
        public Integer streamData(EntityAccessor accessor) {
            ServerPlayer p = looker(accessor);
            if (p == null || !ready(p)) return null;
            var chance = Pickpocket.liftChance(p, accessor.getEntity());
            return chance.isPresent() ? (int) Math.round(chance.getAsDouble() * 100) : null;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Integer> streamCodec() { return ByteBufCodecs.VAR_INT.cast(); }

        @Override
        public ResourceLocation getUid() { return LIFT; }

        @Override
        public int getDefaultPriority() { return PRIORITY; }

        private static boolean ready(Player p) {
            return p.isShiftKeyDown() && p.getMainHandItem().isEmpty();
        }
    }
}
