package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile_core.ExileCore;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A catch is a study (#414): a critter taken whole with an item in {@code #exile_core:critter_catchers} (a
 * Supplementaries jar or cage, a water bucket, a butterfly net swung at it) counts as one study of its page, like a kill or a sketch. The catch
 * itself is the other mod's: this only notes who used a catcher on what, and after the tick asks whether the creature
 * was taken (discarded, not killed). No mod-specific hooks, so any catching item joins by the tag.
 */
public final class CritterCatch {
    public static final TagKey<Item> CATCHERS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "critter_catchers"));

    private record Watch(ServerPlayer player, Entity target) {}

    /** A set, so two hooks watching one swing (this and the critter net, #626) still make one study. */
    private static final Set<Watch> WATCHING = new LinkedHashSet<>();

    private CritterCatch() {}

    /** A player used a catcher on a living creature (fake players, Create's deployers, study nothing). */
    static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (e.getItemStack().is(CATCHERS) && e.getTarget() instanceof LivingEntity) watch(p, e.getTarget());
    }

    /** A player swung a catcher at a creature: Bok's butterfly nets catch on a hit, not a use (#626). */
    static void onAttack(AttackEntityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (p.getMainHandItem().is(CATCHERS) && e.getTarget() instanceof LivingEntity) watch(p, e.getTarget());
    }

    /** Notes a possible catch, settled at the end of the server tick. */
    public static void watch(ServerPlayer player, Entity target) {
        if (target.isAlive()) WATCHING.add(new Watch(player, target));
    }

    /** Drops the watch on a creature, so a critter moved from one holder to another (net to jar) isn't a second catch. */
    public static void forget(Entity target) {
        WATCHING.removeIf(w -> w.target() == target);
    }

    /** End of tick: every watched creature that was taken whole (removed, not dead) is a study for its catcher. */
    static void settle(ServerTickEvent.Post e) {
        if (WATCHING.isEmpty()) return;
        for (Watch w : List.copyOf(WATCHING)) {
            Entity t = w.target();
            if (t.getRemovalReason() == Entity.RemovalReason.DISCARDED && !(t instanceof LivingEntity l && l.isDeadOrDying())) {
                Bestiary.study(w.player(), BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()), 1);
            }
        }
        WATCHING.clear();
    }
}
