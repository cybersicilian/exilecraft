package com.cybersicilian.exile_core.compat.effortless;

import com.cybersicilian.exile.rules.BuildingCaps;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.function.ToIntFunction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Effortless Building fitted (#2186): its replace mode (the block swap), build modes (the rulers), mirror and array are
 * all open, and what one placement may do is Construction's ({@link BuildingCaps}): at Construction 0 a three-block
 * line. Effortless Building reads its caps on both sides (the client previews, the server places), so the player's
 * Construction level rides on a synced attribute, {@code exile_core:construction_build}, set once a second; the mixin
 * on its {@code ServerConfig} getters lowers each survival cap to the level's. Creative is never capped. Loaded only
 * with Effortless Building.
 */
public final class EffortlessCaps {
    static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(Registries.ATTRIBUTE, ExileCore.MODID);
    /** The player's Construction level, for Effortless Building's caps on either side. */
    public static final DeferredHolder<Attribute, Attribute> LEVEL = ATTRIBUTES.register("construction_build",
            () -> new RangedAttribute("attribute.exile_core.construction_build", 0, 0, 999).setSyncable(true));

    private EffortlessCaps() {}

    public static void init(IEventBus modBus, IEventBus game) {
        ATTRIBUTES.register(modBus);
        modBus.addListener((EntityAttributeModificationEvent e) -> e.add(EntityType.PLAYER, LEVEL));
        game.addListener((PlayerTickEvent.Post e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
            AttributeInstance inst = p.getAttribute(LEVEL);
            int level = ExileSkills.level(p, Skill.CONSTRUCTION);
            if (inst != null && inst.getBaseValue() != level) inst.setBaseValue(level);
        });
        game.addListener(EventPriority.LOWEST, (ServerStartedEvent e) -> noWelcome());
    }

    /**
     * No welcome line in chat when a character spawns in (Ian, 2026-12-09). Effortless Building keeps the switch in each
     * world's own {@code effortlessbuilding/server_config.json}, read when the server has started, so it is turned off
     * after that read rather than in a pack config.
     */
    static void noWelcome() {
        try {
            Class<?> config = Class.forName("neoforge.nl.requios.effortlessbuilding.config.ServerConfig");
            config.getField("showWelcomeMessage").setBoolean(config.getField("INSTANCE").get(null), false);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            ExileCore.LOGGER.warn("Effortless Building's welcome message could not be turned off: {}", ex.toString());
        }
    }

    /** A survival player's Construction caps; null in creative (or before the attribute exists), leaving the config's. */
    static BuildingCaps caps(Player player) {
        if (player == null || player.isCreative() || player.isSpectator()) return null;
        AttributeInstance inst = player.getAttribute(LEVEL);
        return inst == null ? null : BuildingCaps.at((int) inst.getValue());
    }

    /** The configured figure, lowered to the player's Construction cap. */
    public static int capped(Player player, int configured, ToIntFunction<BuildingCaps> cap) {
        BuildingCaps caps = caps(player);
        return caps == null ? configured : Math.min(configured, cap.applyAsInt(caps));
    }
}
