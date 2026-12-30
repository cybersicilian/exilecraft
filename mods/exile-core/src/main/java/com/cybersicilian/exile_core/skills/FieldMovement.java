package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.agility.Agility;
import com.cybersicilian.exile_core.stamina.Stamina;
import com.cybersicilian.exile.rules.agility.AgilityRules;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.AbstractMinecart;

final class FieldMovement {
    static void init() {
        ServerPerkTicks.add(e->tick((ServerPlayer)e.getEntity()));
        NeoForge.EVENT_BUS.addListener(FieldMovement::jump);
        NeoForge.EVENT_BUS.addListener(FieldMovement::fall);
        NeoForge.EVENT_BUS.addListener(FieldMovement::pushback);
        NeoForge.EVENT_BUS.addListener(FieldMovement::damage);
        NeoForge.EVENT_BUS.addListener(FieldMovement::toss);
        add("running_away.scream", "once a minute", "Call nearby guards, golems and allies to your position.",
                c -> true, c -> QuirkPerks.scream(c.p,MovePerks.chasers(c.p).stream().findFirst().orElse(null)));
        add("clumsiness.stop_drop_and_roll", "burning on solid ground", "Crouch facing clear ground and roll to put the fire out. Crawling also works.",
                c -> c.p.isOnFire() && c.p.onGround() && c.p.isShiftKeyDown() && !c.p.isInLava() && !c.p.isPassenger(), c -> {
            Vec3 step = Vec3.directionFromRotation(0,c.p.getYRot()).scale(.7);
            if (!c.l.noCollision(c.p, c.p.getBoundingBox().move(step)) || !Stamina.spend(c.p, 4f)) return false;
            c.p.clearFire();
            push(c.p, step);
            sound(c.p, SoundEvents.FIRE_EXTINGUISH, 1);
            return true;
        });
        add("agility.chalk_up", "chalk or white dye", "Chalk your grip before climbing.",
                c -> c.hand(".*chalk|white_dye"), c -> { c.h.shrink(1); return c.buff("grip",12000); });
        add("dodging.feint", "a nearby aggressive foe targeting you", "Step aside just before a swing. The foe strikes at the false step instead.",
                c -> c.mob!=null && c.mob.getTarget()==c.p && readyToDodge(c) && MishapPerks.foe(c.p,c.mob), c -> {
            Vec3 side=Vec3.directionFromRotation(0,c.p.getYRot()+90);
            Vec3 decoy=c.p.getEyePosition().add(side.scale(-3));
            if (!c.l.noCollision(c.p,c.p.getBoundingBox().move(side.scale(.65)))) return false;
            c.mob.getLookControl().setLookAt(decoy.x,decoy.y,decoy.z,180,90);
            c.mob.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,decoy);
            state(c.mob).putUUID("feintTarget",Characters.id(c.p));
            // Ordinary melee goals swing and hit in the same call. Allow a short prediction before contact.
            start(c.mob,"feint",12);
            start(c.p,"dodged",50);
            push(c.p,side.scale(.65));
            return true;
        });
        add("falling.look_out_below", "a fall of over two blocks and a party member below", "Warn allies in your landing path. Crouching allies hold their ground.",
                c -> c.p.fallDistance>2 && !below(c.p).isEmpty(), FieldMovement::warn);
        add("gliding.wind_sock", "dust, redstone or sand", "Show up to four updrafts at your height. Still air costs nothing.",
                c -> c.hand(".*dust|sand|redstone"), c -> {
            var columns = currents(c.p.blockPosition(), GlidePerks.updrafts(c.p));
            if (columns.isEmpty()) return false;
            c.h.shrink(1);
            for (var column : columns) {
                var at = column.at().getBottomCenter();
                line(c.p,at,at.add(0,column.height(),0));
            }
            return true;
        });
        add("helm.heave_to", "aboard a vessel", "Stop your vessel.",
                c -> HelmPerks.aboard(c.p) && c.p.getVehicle().getControllingPassenger()==c.p, c -> {
                    c.data.putUUID("heaveVessel",c.p.getVehicle().getUUID());
                    push(c.p.getVehicle(),Vec3.ZERO);
                    return c.buff("heave",60);
                });
        add("helm.read_the_wind", "aboard a vessel", "Read the wind from the bow.",
                c -> c.p.isPassenger(), c -> {
            Vec3 bow=c.p.getVehicle().position().add(c.p.getVehicle().getForward().scale(1.4)).add(0,1,0);
            line(c.p,bow,bow.add(wind(c.l))); return true;
        });
        add("hitchhiking.thumb", "an empty hand", "Signal a passing boat or cart.",
                c -> c.h.isEmpty() && !c.p.isPassenger(), c -> {
            var ride = near(c.p,Entity.class,9).stream()
                    .filter(e -> (e instanceof Boat || e instanceof AbstractMinecart)
                            && e.getDeltaMovement().horizontalDistanceSqr()>.0001 && c.p.hasLineOfSight(e))
                    .min(Comparator.comparingDouble(e -> c.p.distanceToSqr(e))).orElse(null);
            if (ride==null) return false;
            push(ride,ride.getDeltaMovement().multiply(.25,1,.25));
            return true;
        });
        add("hitchhiking.good_company", "a ride with a driver", "Tell the driver a story to extend your ride.",
                c -> c.p.isPassenger() && c.p.getVehicle().getControllingPassenger() instanceof Mob, c -> {
            Mob driver=(Mob)c.p.getVehicle().getControllingPassenger();
            var next=c.l.findNearestMapStructure(StructureTags.VILLAGE,c.p.blockPosition().relative(c.p.getDirection(),300),3,false);
            return next!=null && driver.getNavigation().moveTo(next.getX(),next.getY(),next.getZ(),1);
        });
        add("last_legs.crawl", "", "Drag yourself forward while injured.",
                c -> FieldMedicine.weak(c.p) && c.p.onGround(), c -> { push(c.p,c.p.getLookAngle().multiply(.16,0,.16)); return true; });
        add("running_away.duck_in", "hay, tall grass or a barrel", "Duck into cover.",
                c -> c.at("hay_block|.*barrel|tall_grass") || name(c.s).contains("grass"), c -> {
            if(c.p.distanceToSqr(c.b.getCenter())>4) return false;
            fx(c.p,MobEffects.INVISIBILITY,80);
            for(Mob m:near(c.p,Mob.class,12)) if(m.getTarget()==c.p) m.setTarget(null);
            return true;
        });
        add("skating.tow", "an ally on ice", "Take their hand to tow them. Crouch to let go.",
                c -> c.ally() && c.l.getBlockState(c.p.getOnPos()).is(BlockTags.ICE), c -> { c.data.putUUID("tow",c.target.getUUID()); return true; });
        add("under_pressure.hand_signs", "underwater", "Signal the direction you are looking.",
                c -> c.p.isUnderWater(), c -> {
            for(ServerPlayer a:Fellows.partyNear(c.p,c.p.position(),24)) line(a,c.p.getEyePosition(),c.p.getEyePosition().add(c.p.getLookAngle().scale(5)));
            return true;
        });
        add("watchkeeping.shade_the_lantern", "a lantern", "Shade it to see in the dark.",
                c -> c.hand(".*lantern") && LocalSky.nightAt(c.l,c.p.blockPosition()), c -> { fx(c.p,MobEffects.NIGHT_VISION,600); return true; });
    }
    record Current(BlockPos at, double height) {}

    /** Show the nearest usable columns at flying height, without disclosing heat sources under a roof. */
    static List<Current> currents(BlockPos here, java.util.function.ToDoubleFunction<BlockPos> lift) {
        List<Current> out = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(here.offset(-5,0,-5),here.offset(5,0,5))) {
            double height = lift.applyAsDouble(pos);
            if (height > 0) out.add(new Current(pos.immutable(),Math.min(8,height)));
        }
        return out.stream().sorted(Comparator.comparingDouble(c -> c.at().distSqr(here))).limit(4).toList();
    }

    private static List<ServerPlayer> below(ServerPlayer p) {
        return near(p,ServerPlayer.class,12).stream().filter(a -> a.getY()<p.getY()
                && a.position().subtract(p.position()).horizontalDistanceSqr()<=2.25
                && Fellows.sameParty(p,a) && p.hasLineOfSight(a)).toList();
    }

    private static boolean warn(PerkAction c) {
        var allies=below(c.p);
        if (c.p.fallDistance<=2 || allies.isEmpty()) return false;
        sound(c.p,SoundEvents.GOAT_SCREAMING_AMBIENT,1);
        for (var ally : allies) {
            Cue.mark(ally,c.p.blockPosition());
            if (ally.isShiftKeyDown() || !ally.onGround() || ally.isPassenger() || ally.isSleeping()) continue;
            var side=c.p.getDirection().getClockWise();
            for (var direction : List.of(side,side.getOpposite())) {
                var at=ally.blockPosition().relative(direction);
                if (!c.l.hasChunkAt(at) || !c.l.getWorldBorder().isWithinBounds(at) || !TrapSurvey.safe(c.l,at)) continue;
                Vec3 step=at.getBottomCenter().subtract(ally.position()).multiply(1,0,1);
                if (at.getBottomCenter().subtract(c.p.position()).horizontalDistanceSqr()<1
                        || !c.l.noCollision(ally,ally.getBoundingBox().expandTowards(step))) continue;
                push(ally,step.scale(.45));
                break;
            }
        }
        return true;
    }

    static Vec3 wind(ServerLevel l) {
        double angle=l.getGameTime()/2400.0;
        return new Vec3(Math.sin(angle),0,Math.cos(angle)).scale(l.isRaining()?4:2);
    }
    private static boolean readyToDodge(PerkAction c) { return !active(c.p,"dodged") && c.mob.isAggressive(); }
    /** Rising jump edges are requests. The server checks the current body and pays once per flight. */
    static void jumpPressed(ServerPlayer p, boolean getUp) {
        if (!ready(p,"pressJump",3)) return;
        if (getUp) {
            if (has(p,"agility.kip_up") || GritPerks.supported(p,ExileBody.health(p))) ExileBody.revive(p);
            return;
        }
        if (p.onGround() || p.isPassenger() || p.getAbilities().flying || p.isFallFlying() || p.isInWaterOrBubble()
                || p.isInLava() || p.onClimbable() || p.isShiftKeyDown() || state(p).getBoolean("dashed")
                || Agility.allowed(p, AgilityRules.Move.AIR_DASH) != AgilityRules.Verdict.ALLOWED) return;
        boolean free = p.isSprinting() && has(p, MovePerks.WINDRUNNER);
        if (!free && !Stamina.spend(p, 10f)) return;
        state(p).putBoolean("dashed",true);
        Vec3 forward = Vec3.directionFromRotation(0, p.getYRot());
        push(p, forward.scale(.92).add(0, p.getDeltaMovement().y, 0));
    }

    private static void jump(LivingEvent.LivingJumpEvent e) {
        if(!(e.getEntity() instanceof ServerPlayer p)) return;
        IceMoves.kick(p);
        if(p.isShiftKeyDown() && has(p,"jumping.tuck_jump")) tuck(p);
        if(p.getServer().getPlayerCount()>1)start(p,"boostJump",12);
    }

    // Rise beside the fence before crossing. A low ceiling or obstructed landing leaves the normal jump alone.
    private static void tuck(ServerPlayer p) {
        var forward=p.getDirection();
        var feet=p.blockPosition();
        var rail=feet.relative(forward);
        if (!p.level().getBlockState(rail).is(BlockTags.FENCES)) return;
        var landing=rail.relative(forward);
        Vec3 across=landing.getBottomCenter().subtract(p.position()).multiply(1,0,1);
        var body=p.getDimensions(Pose.STANDING).makeBoundingBox(p.position()).deflate(.001);
        if (!p.level().noCollision(p,body.expandTowards(0,2.3,0))
                || !p.level().noCollision(p,body.move(0,1.55,0).expandTowards(0,.75,0).expandTowards(across))
                || !p.level().noCollision(p,body.move(across).expandTowards(0,2.3,0))) return;
        var d=state(p);
        d.putLong("tuckLanding",landing.asLong());
        start(p,"tuckRise",10);
        push(p,new Vec3(0,Math.max(.57,p.getDeltaMovement().y),0));
    }

    /** A short run-up still needs to cross the crouching ally's shoulders, directly against the wall. */
    private static void boost(ServerPlayer p){
        if(p.onGround() || p.getDeltaMovement().y<-.25 || p.isPassenger())return;
        var level=p.serverLevel();
        for(var ally:near(p,ServerPlayer.class,2)){
            if(!ally.isShiftKeyDown() || !Fellows.sameParty(p,ally) || !has(ally,"agility.give_a_boost")
                    || p.getY()<ally.getY()+.85 || !ally.getBoundingBox().intersects(p.getBoundingBox()))continue;
            for(var dir:Direction.Plane.HORIZONTAL){
                var wall=ally.blockPosition().relative(dir);
                if(!level.getBlockState(wall).isFaceSturdy(level,wall,dir.getOpposite())
                        || !wall.closerToCenterThan(ally.position(),1.3))continue;
                for(int h=1;h<=5;h++){
                    var landing=wall.above(h);
                    if(!level.getBlockState(landing.below()).isFaceSturdy(level,landing.below(),Direction.UP))break;
                    if(!level.isEmptyBlock(landing))continue;
                    var top=landing.getBottomCenter();
                    var lift=top.y-p.getY();
                    if(lift<=0 || level.getBlockCollisions(p,p.getBoundingBox().expandTowards(0,lift+.3,0)).iterator().hasNext()
                            || !level.noCollision(p,p.getBoundingBox().move(top.subtract(p.position()))))break;
                    // Raise the jumper beside the wall first. Move over the lip only after clearing it.
                    state(p).remove("boostJump");
                    state(p).putLong("boostTop",landing.asLong());
                    start(p,"boostRise",24);
                    push(p,new Vec3(0,Math.sqrt(.17*(lift+.35)),0));
                    return;
                }
            }
        }
    }
    private static void fall(LivingFallEvent e) {
        if(!(e.getEntity() instanceof ServerPlayer p)) return;
        if (has(p,"clumsiness.catch_yourself") && e.getDistance() < 6 && handhold(p)) e.setDistance(0);
    }

    /** Test beside the body. The floor under both feet is not a handhold. */
    static boolean handhold(ServerPlayer p) {
        if (near(p, LivingEntity.class, 1.7).stream().anyMatch(p::hasLineOfSight)) return true;
        var box = p.getBoundingBox();
        var reach = new AABB(box.minX - .7, box.minY + .12, box.minZ - .7, box.maxX + .7, box.maxY, box.maxZ + .7);
        return p.level().getBlockCollisions(p, reach).iterator().hasNext();
    }
    private static void pushback(LivingKnockBackEvent e) {
        if(!(e.getEntity() instanceof ServerPlayer p) || !p.onGround() || !has(p,"bravery.stand_your_ground")) return;
        // Knockback ratios point towards the source. A threat ahead cannot cover a blow from behind.
        Vec3 from = new Vec3(e.getRatioX(), 0, e.getRatioZ()).normalize();
        if(p.getLookAngle().dot(from) <= 0) return;
        for(Mob m : near(p,Mob.class,8)) {
            if(m.getTarget()!=p || !p.hasLineOfSight(m)) continue;
            Vec3 facing = m.position().subtract(p.position()).multiply(1,0,1).normalize();
            if(facing.dot(from) > .8 && p.getLookAngle().dot(facing) > 0) {
                e.setCanceled(true);
                return;
            }
        }
    }
    private static void damage(LivingIncomingDamageEvent e) {
        if(!(e.getEntity() instanceof ServerPlayer p)) return;
        if (e.getSource().getDirectEntity() instanceof Mob m && m==e.getSource().getEntity() && m.swinging
                && active(m,"feint") && state(m).hasUUID("feintTarget") && state(m).getUUID("feintTarget").equals(Characters.id(p))) {
            state(m).remove("feintTarget");
            e.setCanceled(true);
            return;
        }
        if(has(p,"improvised_armour.pot_lid") && p.isShiftKeyDown() && (is(p.getOffhandItem(),".*lid|bowl") || is(p.getMainHandItem(),".*lid|bowl"))
                && e.getSource().getSourcePosition()!=null && p.getLookAngle().dot(e.getSource().getSourcePosition().subtract(p.position()))>0)
            e.setAmount(e.getAmount()*.4f);
        if(e.getSource().getDirectEntity() instanceof ServerPlayer other && Fellows.sameParty(p,other)
                && (has(p,"coaching.spar") || has(other,"coaching.spar"))
                && Coaching.practiceWeapon(p) && Coaching.practiceWeapon(other)) {
            e.setCanceled(true);
            if (ready(other,"sparHit",8)) {
                Cue.mark(other,p.blockPosition());
                Cue.mark(p,other.blockPosition());
                sound(p,SoundEvents.WOOD_HIT,1);
            }
        }
    }
    private static void toss(net.neoforged.neoforge.event.entity.item.ItemTossEvent e) {
        if(!e.isCanceled() && e.getPlayer() instanceof ServerPlayer p && has(p,"clumsiness.oops")
                && !(has(p, "clumsiness.fumble") && e.getEntity().getItem().isDamageableItem())) near(p,Mob.class,5).stream()
            .filter(m->m.getTarget()==p && !m.isAlliedTo(p) && p.hasLineOfSight(m)).min(Comparator.comparingDouble(p::distanceToSqr))
            .ifPresent(m->{ e.getEntity().setPos(m.position()); e.getEntity().setDeltaMovement(Vec3.ZERO); fx(m,MobEffects.MOVEMENT_SLOWDOWN,40); });
    }
    private static void tick(ServerPlayer p) {
        var d=state(p);
        if (p.onGround() && d.contains("dashed")) d.remove("dashed");
        if(active(p,"tuckRise") && d.contains("tuckLanding")) {
            var goal=BlockPos.of(d.getLong("tuckLanding")).getBottomCenter();
            var delta=goal.subtract(p.position()).multiply(1,0,1);
            if (delta.lengthSqr()>9 || p.isPassenger()) d.remove("tuckLanding");
            else if (p.getY()>=goal.y+1.55 && p.level().noCollision(p,p.getBoundingBox().expandTowards(delta))) {
                d.remove("tuckLanding");
                push(p,delta.scale(.19).add(0,Math.max(.24,p.getDeltaMovement().y),0));
            }
        }
        if(active(p,"boostJump"))boost(p);
        if(active(p,"boostRise")){
            var top=BlockPos.of(d.getLong("boostTop")).getBottomCenter();
            if(p.getY()>=top.y && p.position().distanceToSqr(top)<6){
                d.remove("boostRise");
                push(p,top.subtract(p.position()).multiply(.25,0,.25));
            }
        }
        if(active(p,"grip")) {
            if(!p.isShiftKeyDown() && p.horizontalCollision && p.getDeltaMovement().y<0) { push(p,p.getDeltaMovement().multiply(1,0,1)); p.fallDistance=0; }
        }
        if(d.hasUUID("tow")) {
            var q=p.server.getPlayerList().getPlayer(d.getUUID("tow"));
            if(q==null || p.isShiftKeyDown() || q.isShiftKeyDown() || !has(p,"skating.tow") || !Fellows.sameParty(p,q)
                    || p.distanceTo(q)>5 || !p.level().getBlockState(p.getOnPos()).is(BlockTags.ICE)) d.remove("tow");
            else if(p.distanceTo(q)>1.5) push(q,p.position().subtract(q.position()).scale(.23));
        }
        if(p.tickCount%5!=0) return;
        if(active(p,"heave") && p.isPassenger() && p.getVehicle().getControllingPassenger()==p
                && d.hasUUID("heaveVessel") && d.getUUID("heaveVessel").equals(p.getVehicle().getUUID()))
            push(p.getVehicle(),Vec3.ZERO);
        if(has(p,"jumping.puddle_jump")) {
            if(p.isInWater() && active(p,"landing")) {
                for(LivingEntity t:near(p,LivingEntity.class,3)) { t.clearFire(); Cue.motes(p.serverLevel(),t.getEyePosition(),ParticleTypes.SPLASH,10,.5); }
                d.remove("landing");
            } else if(p.fallDistance>.3f) start(p,"landing",10);
        }
        if(has(p,"bravery.stare_down") && p.getDeltaMovement().horizontalDistanceSqr()<.002)
            for(Mob m:near(p,Mob.class,7)) if(m.getTarget()==p && p.hasLineOfSight(m)
                    && p.getLookAngle().dot(m.getEyePosition().subtract(p.getEyePosition()).normalize())>.98) {
                var side=m.position().subtract(p.position()).cross(new Vec3(0,1,0)).normalize();
                m.getNavigation().moveTo(m.getX()+side.x*3,m.getY(),m.getZ()+side.z*3,1);
                push(m,side.scale(.18));
            }
    }
}
