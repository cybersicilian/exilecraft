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
        NeoForge.EVENT_BUS.addListener(FeatRest::warmStone);
        NeoForge.EVENT_BUS.addListener(FeatRest::bed);
        // Only replay in-world speech delivered by Words. Player chat keeps its own filtered history.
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
    private static final String HEAT = "exile_stone_until";

    static void warmStone(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown() || !feat(p,"hot_stone")
                || !CampfireBlock.isLitCampfire(p.level().getBlockState(e.getPos())) || !allowed(p,e.getPos())) return;
        ItemStack held = e.getItemStack();
        if (!(held.is(Items.STONE) || held.is(Items.COBBLESTONE) || held.is(Items.SMOOTH_STONE))) return;
        var stone = held.copyWithCount(1);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, stone,
                data -> data.putLong(HEAT, p.level().getGameTime() + 24000L));
        stone.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        held.consume(1,p);
        give(p,stone);
        sound(p, SoundEvents.FIRECHARGE_USE, 0.8f);
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
    }

    private static boolean hasWarmStone(ServerPlayer p) {
        for (ItemStack stone : p.getInventory().items) {
            if (!stone.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)) continue;
            long until = tag(stone).getLong(HEAT);
            if (until <= 0) continue;
            if (until > p.level().getGameTime()) return true;
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, stone,
                    data -> data.remove(HEAT));
            stone.remove(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
        }
        return false;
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
        // RestPerks checks daytime bed safety and keeps Cat Napper asleep on subsequent ticks.
    }
    static void wake(PlayerWakeUpEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p))
            return;
        if (e.wakeImmediately() && night(p) && feat(p, "sleepwalker") && p.hurtTime == 0 && once(p, "sleepwalker", 1)) {
            state(p).putString("restMode", "walk");
            state(p).putLong("restStart", p.level().getGameTime());
            start(p, "asleep", 13000);
        }
        recall(p);
        if (p.isSleepingLongEnough() || feat(p, "heavy_sleeper"))
            rested(p);
        if (p.isSleepingLongEnough()) dream(p);
        if (p.isSleepingLongEnough()) mushrooms(p);
    }
    private static void mushrooms(ServerPlayer p) {
        if (!feat(p, "mushroom_ring") || find(p, 8, s -> s.is(BlockTags.LEAVES)) == null) return;
        var mushroom = Blocks.BROWN_MUSHROOM.defaultBlockState();
        // Validate a complete ring before touching the site or spending the daily use.
        for (int radius = 2; radius <= 5; radius++) {
            var places = new ArrayList<BlockPos>();
            for (int i = 0; i < 8; i++) {
                var base = p.blockPosition().offset((int) Math.round(radius * Math.cos(i * Math.PI / 4)), 0,
                        (int) Math.round(radius * Math.sin(i * Math.PI / 4)));
                for (int dy : new int[]{0, -1, 1, -2}) {
                    var b = base.offset(0, dy, 0);
                    if (allowed(p, b) && p.level().isEmptyBlock(b) && mushroom.canSurvive(p.level(), b)) {
                        places.add(b);
                        break;
                    }
                }
                if (places.size() <= i) break;
            }
            if (places.size() < 8) continue;
            if (once(p, "mushroom_ring", 1))
                for (var b : places) p.level().setBlockAndUpdate(b, mushroom);
            return;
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
        for (Parrot bird : near(source, Parrot.class, 9)) state(bird).putString("heard", line.getString(160));
    }
    public static void remember(ServerPlayer p, Entity speaker, Component line,
                                com.cybersicilian.exile_core.tongue.Heard language) {
        if (p == speaker || !(p.isSleeping() || virtual(p)) || !feat(p, "night_ears"))
            return;
        var d = state(p);
        var lines = d.getList("nightSpeech", 8);
        if (lines.size() >= 32) lines.remove(0);
        String said = line.getString(160);
        if (!language.plain()) {
            var t = com.cybersicilian.exile_core.tongue.Tongues.get(language.tongue());
            if (t.isEmpty()) return;
            var understood = new StringBuilder();
            for (var span : t.get().hear(said, language.known(), language.guess())) {
                understood.append(span.text());
                if (span.sense() == com.cybersicilian.exile.rules.names.Tongue.Sense.GUESS) understood.append('?');
            }
            said = understood.toString();
        }
        lines.add(net.minecraft.nbt.StringTag.valueOf(said));
        d.put("nightSpeech", lines);
    }
    private static void recall(ServerPlayer p) {
        var d = state(p);
        if (feat(p, "night_ears")) {
            var transcript = new ArrayList<Component>();
            if (d.contains("heard")) transcript.add(Component.literal(d.getString("heard")));
            var lines = d.getList("nightSpeech", 8);
            for (int i = 0; i < lines.size(); i++) transcript.add(Component.literal(lines.getString(i)));
            if (!transcript.isEmpty()) com.cybersicilian.exile_core.cue.Words.read(p, transcript);
        }
        d.remove("nightSpeech");
        d.remove("heard");
    }
    // One bit per chunk, 128 bytes per visited region. Never load terrain to pick a dream.
    static boolean visited(net.minecraft.nbt.CompoundTag map, int x, int z, boolean record) {
        String region = (x >> 5) + "," + (z >> 5);
        long[] bits = map.getLongArray(region);
        int cell = ((z & 31) << 5) | (x & 31);
        int word = cell >> 6;
        long mask = 1L << (cell & 63);
        if (bits.length == 16 && (bits[word] & mask) != 0) return true;
        if (record) {
            if (bits.length != 16) bits = new long[16];
            bits[word] |= mask;
            map.putLongArray(region, bits);
        }
        return false;
    }
    private static String atlas(ServerPlayer p) {
        return "dream:" + p.level().dimension().location();
    }
    private static final Set<ServerPlayer> searching = Collections.newSetFromMap(new WeakHashMap<>());

    private static void dream(ServerPlayer p) {
        if (!feat(p, "dream_reader") || clock(p) >= 3000
                || state(p).getLong("day:dream_reader") == day(p) && state(p).contains("day:dream_reader")) return;
        seek(p,false);
    }

    static void seek(ServerPlayer p, boolean vision) {
        if (!searching.add(p)) return;
        var query = new Dream(p.serverLevel(), com.cybersicilian.exile_core.character.Characters.id(p),
                p.chunkPosition(),p.getRandom().nextInt(8),day(p),vision);
        query.seek(p,0);
    }

    // A character's atlas can be newer than the save. Ignore occupied terrain even if no personal bit was stored.
    private record Dream(ServerLevel level, UUID owner, net.minecraft.world.level.ChunkPos start, int first, long morning, boolean vision) {
        boolean eligible(ServerPlayer p) {
            return !p.isRemoved() && p.serverLevel()==level && com.cybersicilian.exile_core.character.Characters.is(p,owner)
                    && (vision ? RestPerks.visionReady(p) : day(p)==morning && feat(p,"dream_reader"));
        }
        void seek(ServerPlayer p,int offset) {
            if (!eligible(p)) {
                searching.remove(p);
                return;
            }
            var map=state(p).getCompound(atlas(p));
            for (int i=offset; i<64; i++) {
                int r=8 << (i/8);
                var dir=Direction8.values()[(first+i)%8];
                var key=new net.minecraft.world.level.ChunkPos(start.x+dir.getStepX()*r,start.z+dir.getStepZ()*r);
                var pos=key.getMiddleBlockPosition(p.getBlockY());
                if (!level.getWorldBorder().isWithinBounds(pos) || visited(map,key.x,key.z,false) || level.hasChunkAt(pos))
                    continue;
                var probe=new net.minecraft.nbt.visitors.CollectFields(new net.minecraft.nbt.visitors.FieldSelector(
                        net.minecraft.nbt.LongTag.TYPE,"InhabitedTime"));
                int next=i+1;
                level.getChunkSource().chunkScanner().scanChunk(key,probe).whenCompleteAsync((ignored,error) -> {
                    if (error!=null || !eligible(p)) {
                        searching.remove(p);
                        return;
                    }
                    if (level.hasChunkAt(pos) || visited(state(p).getCompound(atlas(p)),key.x,key.z,false)
                            || probe.getResult() instanceof net.minecraft.nbt.CompoundTag old
                            && (!old.contains("InhabitedTime") || old.getLong("InhabitedTime")>0)) {
                        seek(p,next);
                        return;
                    }
                    searching.remove(p);
                    if (vision) {
                        state(p).remove("fastTicks");
                        OddJobsWaveFourPerks.triggerVisionQuest(p);
                    } else if (!once(p, "dream_reader", 1)) return;
                    guide(p,pos);
                    tellSelf(p,"☾ " + pos.getX() + " · " + pos.getZ());
                },level.getServer());
                return;
            }
            searching.remove(p);
        }
    }
    static void tick(ServerPlayer p) {
        // Record visits before a player chooses Dream Reader, once per chunk transition.
        if (!p.isSpectator()) {
            var d = state(p);
            String key = atlas(p);
            long chunk = p.chunkPosition().toLong();
            if (!key.equals(d.getString("lastAtlas")) || d.getLong("lastVisit") != chunk) {
                var map = d.getCompound(key);
                visited(map, p.chunkPosition().x, p.chunkPosition().z, true);
                d.put(key, map);
                d.putString("lastAtlas", key);
                d.putLong("lastVisit", chunk);
            }
        }
        if (p.tickCount % 10 != 0)
            return;
        var d = state(p);
        // Ordinary dawn, including a dawn reached awake. A wake event may have already delivered it.
        if (p.tickCount % 100 == 0 && clock(p)<3000 && !p.isSpectator()
                && (!d.contains("lastDreamAttempt") || d.getLong("lastDreamAttempt")!=day(p))
                && feat(p,"dream_reader")) {
            d.putLong("lastDreamAttempt",day(p));
            dream(p);
        }
        boolean early = feat(p, "early_riser") && (clock(p) > 23200 || clock(p) < 1000);
        if (p.isSleeping() || virtual(p)) {
            if (early) {
                rested(p);
                p.removeEffect(MobEffects.CONFUSION);
                p.removeEffect(MobEffects.DARKNESS);
                p.removeEffect(MobEffects.BLINDNESS);
                if (p.isSleeping()) p.stopSleepInBed(true, true);
            }
            if (feat(p, "dry_bed"))
                BodyTemperature.dry(p);
            if (feat(p, "hot_stone") && hasWarmStone(p))
                BodyTemperature.warmFor(p, 60);
        }
        boolean alarm = (p.isSleeping() || virtual(p)) && !feat(p, "heavy_sleeper") && feat(p, "dawn_chorus")
                && (clock(p) > 21500 || clock(p) < 1500)
                && near(p, Mob.class, 16).stream().anyMatch(m -> m instanceof Enemy
                        && (m.getTarget() == p || m.distanceToSqr(p) < 16
                        || m.getDeltaMovement().dot(p.position().subtract(m.position())) > .01));
        if (alarm) {
            sound(p, SoundEvents.PARROT_AMBIENT, 1.2f);
            if (p.isSleeping()) p.stopSleepInBed(true, true);
        }
        if (!d.contains("restMode"))
            return;
        var mode = d.getString("restMode");
        boolean free = mode.equals("walk") || mode.equals("watch");
        if (early || alarm || !night(p) || !virtual(p) || p.hurtTime > 0 || !free && (p.isShiftKeyDown() || switch (mode) {
                case "horse" -> !(p.getVehicle() instanceof AbstractHorse);
                case "boat" -> !(p.getVehicle() instanceof Boat);
                default -> !close(p, pin(p, "restOrigin"), 2);
            })) {
            if ((early || !night(p)) && deep(p)) {
                if (!early) rested(p);
                com.cybersicilian.exile_core.character.FlawEvents.woke(p);
                mushrooms(p);
                dream(p);
            }
            recall(p);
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
