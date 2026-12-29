package com.cybersicilian.exile_core.anim.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.technique.client.TechniqueClient;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Share Better Combat's existing layer with clients that query playerAnimator by name. */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class CombatPose {
    private static final ResourceLocation ATTACK = ResourceLocation.parse("bettercombat:attack");

    private CombatPose() {}

    // Better Combat 2.4 adds the attack to the stack at priority 2000 without naming it.
    // Its mixin owns a single substack of this type. The field name can change at transformation.
    private record Access(Field stack, Field base) {
        static Access find() {
            try {
                for (Field field : AbstractClientPlayer.class.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers()) && field.getType().getName()
                            .equals("net.bettercombat.client.animation.AttackAnimationSubStack")) {
                        Field base = field.getType().getField("base");
                        if (IAnimation.class.isAssignableFrom(base.getType()) && field.trySetAccessible()) {
                            return new Access(field, base);
                        }
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                ExileCore.LOGGER.warn("Could not find Better Combat's attack layer", ex);
            }
            return null;
        }
    }

    // Resolve after the player has been constructed. Never look up fields in the render loop.
    private static final class Binding {
        static final Access ACCESS = Access.find();
    }

    @SubscribeEvent
    static void join(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) return;
        var data = PlayerAnimationAccess.getPlayerAssociatedData(player);
        if (data.get(ATTACK) != null) return;
        Access access = Binding.ACCESS;
        if (access == null) return;
        try {
            Object stack = access.stack().get(player);
            if (stack != null && access.base().get(stack) instanceof IAnimation layer) data.set(ATTACK, layer);
        } catch (IllegalAccessException ex) {
            ExileCore.LOGGER.warn("Could not expose Better Combat's attack layer", ex);
        }
    }

    static boolean busy(Entity entity) {
        if (!(entity instanceof AbstractClientPlayer player)) return false;
        IAnimation attack = PlayerAnimationAccess.getPlayerAssociatedData(player).get(ATTACK);
        if ((attack != null && attack.isActive()) || TechniqueClient.playing(player)) return true;
        return player.isUsingItem() && switch (player.getUseItem().getUseAnimation()) {
            case BLOCK, BOW, CROSSBOW, SPEAR -> true;
            default -> false;
        };
    }
}
