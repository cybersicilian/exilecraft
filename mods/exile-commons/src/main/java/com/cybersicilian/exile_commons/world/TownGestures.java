package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_core.body.BodyInit;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Made;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Crouch-use within arm's reach. No talk page, language roll, purchase or relationship credit. */
final class TownGestures {
    private static final String HINT = "exile_commons.seen_gestures";

    private TownGestures() {}

    static void hint(ServerPlayer player) {
        if (player.getPersistentData().getBoolean(HINT)) return;
        player.getPersistentData().putBoolean(HINT, true);
        player.displayClientMessage(Component.translatable("exile_commons.gesture.hint",
                Component.keybind("key.sneak"), Component.keybind("key.use")), true);
    }

    /** Only after normal refusal, guard, lodging and hand-in checks. A held conversation still takes priority. */
    static boolean tryUse(ServerPlayer player, TownspersonEntity person) {
        if (!player.isShiftKeyDown() || player.isSpectator() || person.isBound() || person.isSleeping()
                || !person.isAlive() || !player.canInteractWithEntity(person, 0) || !player.hasLineOfSight(person)) return false;
        ItemStack hand = player.getMainHandItem();
        if (RoleMaterials.writingSurface(hand) && !person.isBaby() && !person.occupied() && person.getTarget() == null
                && !person.isMigrating() && TownTopics.held(player, person).isEmpty()) {
            CountingHouse.open(player,person.getUUID());
            return true;
        }
        boolean aid = hand.is(BodyInit.BANDAGE.get());
        if (!aid && (person.isBaby() || !hand.is(Items.STICK))) return false;
        if (TownTopics.held(player, person).isPresent()) return false;
        if (person.occupied() || person.getTarget() != null || person.isMigrating() || person.showing().on()) {
            Cue.no(player, person, Why.BUSY);
        } else if (aid) {
            bandage(player, person, hand);
        } else if (pointsLow(player, person)) {
            aside(player, person);
        } else {
            demonstrate(player, person);
        }
        return true;
    }

    /** Leave the empty hand to pickpocketing and family orders. Aim at the lower third to ask for space. */
    private static boolean pointsLow(ServerPlayer player, TownspersonEntity person) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(player.entityInteractionRange() + person.getBbWidth()));
        return pointsLow(eye, end, person.getBoundingBox());
    }

    static boolean pointsLow(Vec3 eye, Vec3 end, AABB body) {
        return body.clip(eye, end).filter(hit -> hit.y < body.minY + body.getYsize() / 3.0).isPresent();
    }

    private static void bandage(ServerPlayer player, TownspersonEntity person, ItemStack wrap) {
        if (Law.stolen(wrap)) {
            Cue.no(player, person, Why.OWNED);
            return;
        }
        float before = person.getHealth();
        if (before < person.getMaxHealth()) person.heal(4);
        if (person.getHealth() <= before) {
            Cue.no(player, person, before >= person.getMaxHealth() ? Why.DONE : Why.BUSY);
            return;
        }
        person.pauseGestures(20);
        wrap.consume(1, player);
        person.swing(InteractionHand.MAIN_HAND);
        Cue.glance(player, person.getEyePosition().add(0, 0.45, 0), Cue.Gauge.LIFE,
                person.getHealth() / person.getMaxHealth(), new ItemStack(BodyInit.BANDAGE.get()));
    }

    record Sample<T>(List<T> inputs, T product) {}

    /** Workplaces and commodity tags can be supplied separately, including in small packs. */
    static <T> Optional<Sample<T>> sample(Profession job, Function<String, Optional<T>> goods,
            Function<String, Optional<T>> tool) {
        if (job == null || job.product() == null || job.output() <= 0) return Optional.empty();
        return goods.apply(job.product()).map(product -> {
            List<T> inputs = job.inputs().keySet().stream().sorted().map(goods)
                    .flatMap(Optional::stream).distinct().limit(4).toList();
            if (inputs.isEmpty()) inputs = tool.apply(job.id()).stream().toList();
            return new Sample<>(inputs, product);
        });
    }

    /** Show representative goods, never recipe quantities. This is the station animation sent to one observer. */
    private static void demonstrate(ServerPlayer player, TownspersonEntity person) {
        person.pauseGestures(24);
        Profession job = person.talkPerson(player.serverLevel()).map(p -> p.profession).map(DailyTick.professions::get).orElse(null);
        var example = sample(job, TownShop::goods, Workplaces.INSTANCE::held);
        if (example.isEmpty()) {
            Cue.no(player, person, Why.EMPTY);
            return;
        }
        var inputs = example.get().inputs().stream().map(ItemStack::new).toList();
        var product = new ItemStack(example.get().product());
        Vec3 face = person.getEyePosition();
        Vec3 toward = player.position().subtract(person.position()).multiply(1, 0, 1).normalize();
        Vec3 across = new Vec3(-toward.z, 0, toward.x);
        Vec3 hands = face.add(toward.scale(0.45)).add(0, -0.4, 0);
        List<Made.Piece> pieces = new ArrayList<>();
        var caption = Component.empty();
        for (int i = 0; i < inputs.size(); ++i) {
            ItemStack input = inputs.get(i);
            pieces.add(new Made.Piece(input, hands.add(across.scale((i - (inputs.size() - 1) * 0.5) * 0.4))));
            if (i > 0) caption.append(" + ");
            caption.append(input.getHoverName());
        }
        if (!inputs.isEmpty()) caption.append(" → ");
        player.displayClientMessage(caption.append(product.getHoverName()), true);
        person.swing(InteractionHand.MAIN_HAND);
        ToClient.send(player, new Made.Show(face.add(0, 0.65, 0), pieces, List.of(product), Made.NOBODY));
    }

    /** One level step across the approach, then away if both sides are blocked. Never path around a wall. */
    private static void aside(ServerPlayer player, TownspersonEntity person) {
        if (person.fights() || person.keepsPost() || person.chatting().on() || person.isPassenger()
                || person.isNoAi() || !person.onGround() || person.busyMoving()) {
            Cue.no(player, person, Why.BUSY);
            return;
        }
        person.pauseGestures(40);
        Vec3 away = person.position().subtract(player.position());
        for (Direction dir : steps(away.x, away.z)) {
            BlockPos dest = person.blockPosition().relative(dir);
            if (!clear(person, dest)) continue;
            var navigation = person.getNavigation();
            var path = navigation.createPath(dest, 0);
            if (path == null || !path.canReach() || path.getNodeCount() > 2 || !navigation.moveTo(path, 0.75)) continue;
            person.swing(InteractionHand.MAIN_HAND);
            return;
        }
        Cue.no(player, person, Why.PLACE);
    }

    static List<Direction> steps(double dx, double dz) {
        if (dx == 0 && dz == 0) return List.of();
        Direction forward = Direction.getNearest(dx, 0, dz);
        return List.of(forward.getClockWise(), forward.getCounterClockWise(), forward);
    }

    private static boolean clear(TownspersonEntity person, BlockPos dest) {
        var level = person.level();
        if (!level.hasChunkAt(dest) || !level.getWorldBorder().isWithinBounds(dest)
                || !level.getBlockState(dest.below()).isFaceSturdy(level, dest.below(), Direction.UP)
                || WalkNodeEvaluator.getPathTypeStatic(person, dest) != PathType.WALKABLE) return false;
        var box = person.getBoundingBox().move(Vec3.atBottomCenterOf(dest).subtract(person.position()));
        return level.noCollision(person, box) && level.getEntities(person, box, e -> e.isAlive() && e.isPickable()).isEmpty();
    }
}
