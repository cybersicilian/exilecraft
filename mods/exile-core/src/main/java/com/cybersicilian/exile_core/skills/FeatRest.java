package com.cybersicilian.exile_core.skills;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.stamina.Stamina;
import com.cybersicilian.exile_core.body.BodyTemperature;
import com.cybersicilian.exile_core.house.Sleep;
import static com.cybersicilian.exile_core.skills.FeatKit.*;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;

/** Non-bed rest contributes to the server sleep vote without teleporting or dismounting riders. */
public final class FeatRest {
    private FeatRest() {}
    static void init() {
        NeoForge.EVENT_BUS.addListener(FeatRest::wake);
        NeoForge.EVENT_BUS.addListener(FeatRest::bed);
        ServerPerkTicks.add(e -> tick((ServerPlayer) e.getEntity()));
        act("standing_sleeper", "Lean against a wall at night. Sneak to wake.",
                c -> c.p.horizontalCollision && night(c.p), c -> rest(c, "wall"));
        act("tree_sleeper", "Rest among branches at night. Sneak to wake.",
                c
                -> night(c.p) && c.l.getBlockState(c.p.getOnPos()).is(BlockTags.LOGS)
                        && find(c.p, 3, s -> s.is(BlockTags.LEAVES)) != null,
                c -> rest(c, "tree"));
        act("saddle_sleeper", "Rest on a mount at night.",
                c -> night(c.p) && c.p.getVehicle() instanceof AbstractHorse, c -> rest(c, "horse"));
        act("boat_sleeper", "Rest in your boat at night.",
                c -> night(c.p) && c.p.getVehicle() instanceof Boat, c -> rest(c, "boat"));
        act("yawn", "Yawn near animals or townsfolk.", c -> true, c -> {
            for (Mob m : near(c.p, Mob.class, 9))
                if (m instanceof Animal || village(m)) {
                    fx(m, MobEffects.MOVEMENT_SLOWDOWN, 200);
                    m.getNavigation().stop();
                    if (m instanceof Villager v)
                        v.getBrain().setActiveActivityIfPossible(net.minecraft.world.entity.schedule.Activity.REST);
                }
            return true;
        });
        act("lullaby_voice", "Hum to a frightened youngster.", c -> c.mob != null && c.mob.isBaby(), c -> {
            c.mob.setLastHurtByMob(null);
            c.mob.setTarget(null);
            c.mob.getNavigation().stop();
            c.mob.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.HURT_BY_ENTITY);
            fx(c.mob, MobEffects.REGENERATION, 100);
            sound(c.p, SoundEvents.NOTE_BLOCK_HARP.value(), 1);
            return true;
        });
        act("pillow_stone", "Rest on stone after sunset.",
                c -> night(c.p) && c.block && c.s.is(BlockTags.BASE_STONE_OVERWORLD), c -> rest(c, "stone"));
        act("night_watch", "Take the night watch.", c -> night(c.p) && onceAvailable(c.p), c -> {
            if (!once(c.p, "night_watch", 7))
                return false;
            return rest(c, "watch");
        });
    }
    static boolean onceAvailable(ServerPlayer p) {
        return !state(p).contains("day:night_watch") || day(p) >= state(p).getLong("day:night_watch") + 7;
    }
    static boolean rest(PerkAction c, String mode) {
        if (virtual(c.p) || c.p.isSleeping())
            return false;
        c.data.putString("restMode", mode);
        pin(c.p, "restOrigin", c.p.blockPosition());
        c.data.putLong("restStart", c.now);
        start(c.p, "asleep", 13000);
        c.l.updateSleepingPlayerList();
        return c.say("☾");
    }
    public static boolean virtual(ServerPlayer p) {
        return !p.isSpectator() && p.isAlive() && p.getPersistentData().contains(Player.PERSISTED_NBT_TAG)
                && active(p, "asleep");
    }
    public static boolean deep(ServerPlayer p) {
        return virtual(p) && p.level().getGameTime() - state(p).getLong("restStart") >= 100;
    }
    static void bed(CanPlayerSleepEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && feat(p, "stranger_s_welcome") && active(p, "guestBed")
                && close(p, pin(p, "bed"), 3) && e.getProblem() == Player.BedSleepingProblem.NOT_SAFE)
            e.setProblem(null);
        if (e.getProblem() == Player.BedSleepingProblem.NOT_POSSIBLE_NOW && feat(e.getEntity(), "cat_napper"))
            e.setProblem(null);
    }
    static void wake(PlayerWakeUpEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p))
            return;
        if (e.wakeImmediately() && night(p) && feat(p, "sleepwalker") && p.hurtTime == 0 && once(p, "sleepwalker", 1)) {
            state(p).putString("restMode", "walk");
            state(p).putLong("restStart", p.level().getGameTime());
            start(p, "asleep", 13000);
        }
        if (feat(p, "night_ears") && state(p).contains("heard")) {
            tellSelf(p, state(p).getString("heard"));
            state(p).remove("heard");
        }
        if (p.isSleepingLongEnough() || feat(p, "heavy_sleeper"))
            rested(p);
        if (feat(p, "dream_reader") && once(p, "dream_reader", 1)) {
            var l = p.serverLevel();
            for (int i = 0; i < 16; i++) {
                BlockPos pos = p.blockPosition().offset(
                        p.getRandom().nextInt(1024) - 512, 0, p.getRandom().nextInt(1024) - 512);
                if (!l.hasChunkAt(pos)) {
                    guide(p, pos);
                    tellSelf(p, "☾ " + pos.getX() + " · " + pos.getZ());
                    break;
                }
            }
        }
        if (feat(p, "mushroom_ring") && find(p, 8, s -> s.is(BlockTags.LEAVES)) != null && once(p, "mushroom_ring", 1))
            for (int i = 0; i < 8; i++) {
                var b = p.blockPosition().offset((int) Math.round(3 * Math.cos(i * Math.PI / 4)), 0,
                        (int) Math.round(3 * Math.sin(i * Math.PI / 4)));
                var s = Blocks.BROWN_MUSHROOM.defaultBlockState();
                if (allowed(p, b) && p.level().isEmptyBlock(b) && s.canSurvive(p.level(), b))
                    p.level().setBlockAndUpdate(b, s);
            }
    }
    static void rested(ServerPlayer p) {
        Sleep.slept(p);
        Stamina.refill(p);
        p.resetStat(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.TIME_SINCE_REST));
    }
    public static void heard(Entity source, Component line) {
        if (!(source.level() instanceof ServerLevel l) || source instanceof Player)
            return;
        for (ServerPlayer p : l.players())
            if (p.isSleeping() && p.distanceTo(source) < 12 && feat(p, "night_ears"))
                state(p).putString("heard", line.getString(160));
        for (Parrot bird : near(source, Parrot.class, 9)) state(bird).putString("heard", line.getString(160));
    }
    static void tick(ServerPlayer p) {
        if (p.tickCount % 10 != 0)
            return;
        var d = state(p);
        if (p.isSleeping()) {
            if (feat(p, "early_riser") && (clock(p) > 23200 || clock(p) < 1000)) {
                rested(p);
                p.removeEffect(MobEffects.CONFUSION);
                p.removeEffect(MobEffects.DARKNESS);
                p.stopSleepInBed(true, true);
            }
            if (feat(p, "dry_bed"))
                BodyTemperature.dry(p);
            if (feat(p, "hot_stone") && active(p, "hotStone"))
                BodyTemperature.warmFor(p, 60);
            if (feat(p, "dawn_chorus") && (clock(p) > 21500 || clock(p) < 1500)
                    && near(p, Mob.class, 16).stream().anyMatch(m -> m instanceof Enemy)) {
                sound(p, SoundEvents.PARROT_AMBIENT, 1.2f);
                p.stopSleepInBed(true, true);
            }
        }
        if (!d.contains("restMode"))
            return;
        var mode = d.getString("restMode");
        boolean free = mode.equals("walk") || mode.equals("watch");
        if (!night(p) || !virtual(p) || p.hurtTime > 0 || !free && (p.isShiftKeyDown() || switch (mode) {
                case "horse" -> !(p.getVehicle() instanceof AbstractHorse);
                case "boat" -> !(p.getVehicle() instanceof Boat);
                default -> !close(p, pin(p, "restOrigin"), 2);
            })) {
            if (!night(p) && deep(p))
                rested(p);
            d.remove("asleep");
            d.remove("restMode");
            p.serverLevel().updateSleepingPlayerList();
            return;
        }
        if (mode.equals("watch"))
            rested(p);
        if (free)
            return;
        if (p.getVehicle() instanceof Boat boat) {
            Vec3 flow = p.level().getFluidState(boat.blockPosition()).getFlow(p.level(), boat.blockPosition());
            if (!p.level().getFluidState(BlockPos.containing(boat.position().add(flow.scale(2)))).is(FluidTags.WATER))
                flow = Vec3.ZERO;
            push(boat, flow.scale(.07));
        } else if (p.getVehicle() instanceof AbstractHorse horse) {
            for (int i = 4; i > 0; i--) {
                var pos = p.blockPosition().relative(horse.getDirection(), i);
                if (name(p.level().getBlockState(pos.below())).matches(".*(path|road).*")) {
                    horse.getNavigation().moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, .8);
                    break;
                }
            }
        } else
            push(p, new Vec3(0, p.getDeltaMovement().y, 0));
        fx(p, MobEffects.BLINDNESS, 30);
    }
}
