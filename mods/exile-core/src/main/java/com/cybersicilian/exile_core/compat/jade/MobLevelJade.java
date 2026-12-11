package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile.rules.LevelGap;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.combat.LevelPips;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.MobLevels;
import java.util.OptionalInt;
import javax.annotation.Nullable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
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
 * A creature's level against yours on the look-at card (#2475, docs/progression/balance.md § 6): skull pips under the
 * name, grey below your band, white on it, yellow a band above, red two or more ({@link LevelGap}). Pips only, no
 * figure: icons before words, and the bestiary keeps the number. "Yours" is the level of the combat skill of what you
 * hold ({@link CombatEvents#heldSkill}), the one the fight would train. Nothing shows for a creature no band names (it
 * counts as level with you), nor for one that is no threat to you: only a monster, or a creature after you (a
 * townsperson, a wolf), wears skulls. Jade alone loads this class.
 */
@WailaPlugin
public final class MobLevelJade implements IWailaPlugin {
    static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "mob_level");
    static final int ICON = 8;

    /** What the server sends: the creature's level and how it reads against the looker's. */
    record Sight(int level, LevelGap.Read read) {
        static final StreamCodec<RegistryFriendlyByteBuf, Sight> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Sight::level,
                ByteBufCodecs.VAR_INT.map(i -> LevelGap.Read.values()[i], Enum::ordinal), Sight::read,
                Sight::new);
    }

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerEntityDataProvider(Line.INSTANCE, LivingEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerEntityComponent(Line.INSTANCE, LivingEntity.class);
    }

    /** A monster, or a creature whose mind is on the looker: the ones a fight would come from. */
    static boolean threat(Entity e, ServerPlayer looker) {
        return e instanceof Enemy || (e instanceof Mob m && m.getTarget() == looker);
    }

    enum Line implements IEntityComponentProvider, StreamServerDataProvider<EntityAccessor, Sight> {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            decodeFromData(accessor).ifPresent(sight -> {
                IElementHelper h = IElementHelper.get();
                tooltip.add(h.sprite(LevelPips.sprite(sight.read()), ICON, ICON));
                for (int i = 1; i < sight.read().pips; i++) {
                    tooltip.append(h.spacer(1, 0));
                    tooltip.append(h.sprite(LevelPips.sprite(sight.read()), ICON, ICON));
                }
            });
        }

        @Override
        public boolean shouldRequestData(EntityAccessor accessor) {
            return !(accessor.getEntity() instanceof Player);
        }

        @Override
        @Nullable
        public Sight streamData(EntityAccessor accessor) {
            ServerPlayer p = ThiefJade.looker(accessor);
            if (p == null || accessor.getEntity() instanceof Player || !threat(accessor.getEntity(), p)) return null;
            OptionalInt level = MobLevels.levelOf(accessor.getEntity());
            if (level.isEmpty()) return null;
            int yours = ExileXp.of(p).level(CombatEvents.heldSkill(p));
            return new Sight(level.getAsInt(), LevelGap.readForSkill(level.getAsInt(), yours));
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Sight> streamCodec() { return Sight.CODEC; }

        @Override
        public ResourceLocation getUid() { return UID; }

        @Override
        public int getDefaultPriority() { return TooltipPosition.HEAD + 1; }
    }
}
