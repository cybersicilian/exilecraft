package com.cybersicilian.exile_core.skills;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.lockpick.Locks;
import static com.cybersicilian.exile_core.skills.FeatKit.*;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;

public final class FeatTravel {
    static final ResourceLocation STEP = ResourceLocation.fromNamespaceAndPath("exile_core", "sixth_toe");
    /** Riding permission only. Never present a virtual saddle to inventory, loot or persistence. */
    public static boolean bareback(Entity mount, Player rider) {
        if (!feat(rider, "bareback") || !mount.isAlive() || mount instanceof AgeableMob animal && animal.isBaby())
            return false;
        if (mount instanceof net.minecraft.world.entity.animal.horse.AbstractHorse horse) return horse.isTamed();
        if (mount instanceof TamableAnimal pet) return pet.isTame() && pet.isOwnedBy(rider);
        // Aether checks isPlayerGrown in Moa.isSaddleable. Wild adult moas cannot be ridden.
        return mount instanceof Saddleable saddle && saddle.isSaddleable()
                && net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mount.getType()).toString().equals("aether:moa");
    }

    static void init() {
        ServerPerkTicks.add(e -> tick((ServerPlayer) e.getEntity()));
        NeoForge.EVENT_BUS.addListener(FeatTravel::door);
        NeoForge.EVENT_BUS.addListener((LivingIncomingDamageEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && e.getSource().is(DamageTypeTags.IS_FIRE)
                    && feat(p, "chimney_sweep") && chimney(p))
                e.setCanceled(true);
        });
        act("portage", "Lift an empty boat or put it down.",
                c
                -> c.p.onGround()
                        && (c.target instanceof Boat b && !b.isVehicle() && !b.isPassenger()
                                || c.p.getFirstPassenger() instanceof Boat),
                c -> {
                    if (c.p.getFirstPassenger() instanceof Boat b) {
                        b.stopRiding();
                        return true;
                    }
                    return c.target.startRiding(c.p, true);
                });
        act("window_hop", "Vault through a clear opening at a run.", c -> c.p.isSprinting() && c.block, c -> {
            BlockPos sill = c.b;
            var dir = c.p.getDirection();
            if (sill.getY() < c.p.getBlockY() || sill.getY() > c.p.getBlockY() + 1
                    || c.p.distanceToSqr(sill.getCenter()) > 6 || !c.s.isFaceSturdy(c.l, sill, Direction.UP)
                    || sill.getCenter().subtract(c.p.position()).dot(Vec3.atLowerCornerOf(dir.getNormal())) <= 0)
                return false;
            var opening = sill.above();
            var left = opening.relative(dir.getClockWise());
            var right = opening.relative(dir.getCounterClockWise());
            if (c.l.getBlockState(left).getCollisionShape(c.l, left).isEmpty()
                    && c.l.getBlockState(right).getCollisionShape(c.l, right).isEmpty()) return false;
            Vec3 through = opening.relative(dir).getBottomCenter();
            var across = through.subtract(c.p.position());
            var raised = c.p.getBoundingBox().move(0, across.y, 0);
            if (!c.l.noCollision(c.p, c.p.getBoundingBox().expandTowards(0, across.y, 0))
                    || !c.l.noCollision(c.p, raised.expandTowards(across.x, 0, across.z))) return false;
            return step(c.p, through);
        });
        act("latchkey", "Knock on a door you have opened.",
                c -> c.edit() && c.s.getBlock() instanceof DoorBlock && c.data.getBoolean(doorKey(c.p, c.b)), c -> {
                    ((DoorBlock) c.s.getBlock()).setOpen(c.p, c.l, c.s, c.b, true);
                    return true;
                });
        act("stair_counter", "Count floors at a building.",
                c -> c.block, c -> {
                    var floors = com.cybersicilian.exile_core.house.RoomUses.storeys(c.p, c.b.relative(c.face));
                    return floors != null && c.say(floors.above() + " ↑ · " + floors.below() + " ↓");
                });
        act("plumb_eye", "Sight along a tower or wall.",
                c -> c.block && c.face.getAxis().isHorizontal(), c -> plumb(c));
    }
    static String doorKey(ServerPlayer p, BlockPos b) {
        return "door:" + p.level().dimension().location() + ":" + Locks.key(p.level(), b).asLong();
    }
    static void door(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p)
                || !(p.level().getBlockState(e.getPos()).getBlock() instanceof DoorBlock))
            return;
        BlockPos b = e.getPos();
        if (blocked(p.serverLevel(), b)) {
            e.setCanceled(true);
            return;
        }
        if (feat(p, "latchkey") && !p.level().getBlockState(b).getValue(DoorBlock.OPEN))
            pin(p, "knocked", b);
    }
    public static boolean blocked(ServerLevel l, BlockPos b) {
        return l.getBlockState(b).getBlock() instanceof DoorBlock
                && !l.getEntitiesOfClass(ServerPlayer.class, new AABB(Locks.key(l, b)).expandTowards(0, 1, 0),
                             p -> feat(p, "doorstop"))
                            .isEmpty();
    }
    static boolean plumb(PerkAction c) {
        for (int i = 1; i <= 48; i++) {
            BlockPos b = c.b.above(i);
            if (c.l.getBlockState(b.relative(c.face)).isSolid()
                    || c.l.isEmptyBlock(b) && c.l.getBlockState(b.relative(c.face.getOpposite())).isSolid()) {
                point(c.p, b);
                return c.say("Off plumb · " + i + " ↑");
            }
            if (c.l.isEmptyBlock(b))
                break;
        }
        return c.say("Plumb");
    }
    static boolean chimney(ServerPlayer p) {
        var b = p.blockPosition();
        var l = p.level();
        if (name(l.getBlockState(b)).contains("chimney")) return true;
        int sides = 0;
        for (var side : Direction.Plane.HORIZONTAL) {
            var at = b.relative(side);
            if (l.hasChunkAt(at) && l.getBlockState(at).isSolid() && l.getBlockState(at.above()).isSolid()) sides++;
        }
        return sides >= 3 && !l.getBlockState(b.above(2)).isSolid();
    }
    static void tick(ServerPlayer p) {
        var s = p.getBlockStateOn();
        var speed = p.getAttribute(Attributes.STEP_HEIGHT);
        boolean up = p.isSprinting() && feat(p, "sixth_toe");
        if (speed != null && up != speed.hasModifier(STEP)) {
            if (up)
                speed.addTransientModifier(new AttributeModifier(STEP, .45, AttributeModifier.Operation.ADD_VALUE));
            else
                speed.removeModifier(STEP);
        }
        if (p.getFirstPassenger() instanceof Boat && feat(p, "portage"))
            p.setSprinting(false);
        if (p.getVehicle() instanceof Boat b && b.getControllingPassenger() == p) {
            if (feat(p, "ferryman")) {
                if (b.onGround() || b.horizontalCollision)
                    push(b, p.getLookAngle().multiply(.26, 0, .26).add(0, .14, 0));
                if (b.getPaddleState(0) && b.getPaddleState(1))
                    b.setYRot(p.getYRot());
            }
        }
        if (feat(p, "reed_breather") && p.isUnderWater() && still(p)
                && (p.isHolding(Items.SUGAR_CANE) || p.isHolding(Items.BAMBOO)))
            p.setAirSupply(p.getMaxAirSupply());
        if (feat(p, "ladder_slide") && p.onClimbable() && p.isShiftKeyDown()) {
            push(p, new Vec3(0, -.32, 0));
            p.fallDistance = 0;
        }
        if (feat(p, "chimney_sweep")) {
            if (p.horizontalCollision && chimney(p)) {
                push(p, new Vec3(0, p.isShiftKeyDown() ? -.18 : .18, 0));
                p.clearFire();
                p.fallDistance = 0;
                state(p).putBoolean("inFlue", true);
            } else if (state(p).getBoolean("inFlue") && !chimney(p)) {
                state(p).remove("inFlue");
                state(p).remove("soot");
                com.cybersicilian.exile_core.body.Grime.wash(p);
            }
        }
        if (p.tickCount % 5 != 0)
            return;
        if (feat(p, "dune_walker") && s.is(BlockTags.SAND) || feat(p, "scree_runner") && s.is(Blocks.GRAVEL)
                || feat(p, "bog_foot") && !still(p) && name(s).matches(".*(mud|bog|quicksand).*")
                || feat(p, "ice_legs") && s.is(BlockTags.ICE)) {
            fx(p, MobEffects.MOVEMENT_SPEED, 10);
            if (feat(p, "ice_legs") && s.is(Blocks.FROSTED_ICE) && s.getValue(FrostedIceBlock.AGE) > 0
                    && allowed(p, p.getOnPos()))
                p.level().setBlockAndUpdate(p.getOnPos(), s.setValue(FrostedIceBlock.AGE, 0));
        }
        if (feat(p, "latchkey") && close(p, pin(p, "knocked"), 6)) {
            BlockPos b = pin(p, "knocked");
            var door = p.level().getBlockState(b);
            if (door.getBlock() instanceof DoorBlock && door.getValue(DoorBlock.OPEN))
                state(p).putBoolean(doorKey(p, b), true);
            state(p).remove("dim:knocked");
        }
        if (feat(p, "draught_finder") && p.tickCount % 40 == 0) {
            BlockPos b = find(p, 4, t -> t.is(BlockTags.DOORS) || t.is(BlockTags.TRAPDOORS));
            if (b != null)
                point(p, b);
            else
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    b = p.blockPosition().relative(d);
                    if (p.level().getBlockState(b).isSolid() && p.level().isEmptyBlock(b.relative(d))) {
                        point(p, b);
                        break;
                    }
                }
        }
    }
}
