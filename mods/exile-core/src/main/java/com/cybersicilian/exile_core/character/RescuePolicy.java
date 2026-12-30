package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.RescueWindow;
import com.cybersicilian.exile_core.body.ExileBody;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** World comparison rules. Default worlds keep the existing rescue economy. */
public final class RescuePolicy {
    static final GameRules.Key<GameRules.BooleanValue> RELIC = GameRules.register("exileTotemRelic",
            GameRules.Category.PLAYER, GameRules.BooleanValue.create(false));
    static final GameRules.Key<GameRules.BooleanValue> SINGLE = GameRules.register("exileSingleRescue",
            GameRules.Category.PLAYER, GameRules.BooleanValue.create(false));

    public enum Source { LIVES, BEAST, NOT_TODAY, DRACONIC, LAST_STAND }

    private RescuePolicy() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RescuePolicy::onTotem);
        NeoForge.EVENT_BUS.addListener(RescuePolicy::onEquip);
        NeoForge.EVENT_BUS.addListener(RescuePolicy::onHit);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> {
            if (!e.isEndConquered() && e.getEntity() instanceof ServerPlayer p) window(p).restore(0);
        });
    }

    private static boolean single(ServerPlayer p) {
        return p.serverLevel().getGameRules().getBoolean(SINGLE);
    }

    private static boolean relic(ServerPlayer p) {
        return single(p) || p.serverLevel().getGameRules().getBoolean(RELIC);
    }

    private static RescueWindow window(ServerPlayer p) {
        return p.getData(Characters.DATA).rescue;
    }

    /** A forced death, including a failed Last Stand, cannot spend another rescue. */
    public static boolean rescuable(LivingDeathEvent event) {
        return !event.isCanceled() && !event.getSource().is(DamageTypes.GENERIC_KILL);
    }

    /** Check before decrementing lives, updating day stamps or drawing charge. */
    public static boolean available(LivingDeathEvent event, ServerPlayer player) {
        return rescuable(event) && (!single(player) || window(player).available(player.level().getGameTime()));
    }

    /** Only the listener that actually pays calls this. Keep vital parts alive as well as vanilla hearts. */
    public static void save(LivingDeathEvent event, ServerPlayer player, float health, Source source) {
        event.setCanceled(true);
        if (single(player)) {
            window(player).spent(player.level().getGameTime(), SleeperSwap.COMBAT_TICKS);
            player.displayClientMessage(Component.translatable("exile_core.rescue." + source.name().toLowerCase(java.util.Locale.ROOT)), true);
        } else if (source == Source.BEAST || source == Source.DRACONIC) {
            player.setHealth(health);
            return;
        }
        ExileBody.keepAlive(player, health);
    }

    private static void onTotem(LivingUseTotemEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)
                && event.getTotem().is(Items.TOTEM_OF_UNDYING) && relic(p)) event.setCanceled(true);
    }

    private static void onEquip(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)
                && event.getSlot().getType() == net.minecraft.world.entity.EquipmentSlot.Type.HAND
                && event.getTo().is(Items.TOTEM_OF_UNDYING) && relic(p)) {
            p.displayClientMessage(Component.translatable("exile_core.rescue.relic"), true);
        }
    }

    private static void onHit(LivingDamageEvent.Post e) {
        if (e.getNewDamage() <= 0 || !(e.getEntity().level() instanceof ServerLevel level)
                || !level.getGameRules().getBoolean(SINGLE)) return;
        long now = level.getGameTime();
        if (e.getEntity() instanceof ServerPlayer p) window(p).hit(now, SleeperSwap.COMBAT_TICKS);
        if (e.getSource().getEntity() instanceof ServerPlayer p) window(p).hit(now, SleeperSwap.COMBAT_TICKS);
    }
}
