package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Action;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Spell;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.State;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.skills.Servants;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/** World operations behind the same channel and payment boundary as personal rites. */
final class PlinthRites {
    private static final String SOUL="plinth_soul", OWNER="plinth_slayer", EXPIRES="plinth_expiry";
    private static final String CALL="exile_plinth_call";
    private static final Map<ServerLevel,Long> SKY_REST = new WeakHashMap<>();

    private PlinthRites() {}

    static boolean called(net.minecraft.world.entity.Entity mob) {
        return mob instanceof Mob && CALL.equals(Servants.kind(mob));
    }

    static boolean eligible(Mob mob) {
        return !Servants.isServant(mob) && !mob.getType().is(Tags.EntityTypes.BOSSES);
    }

    /** A single per-plinth memory, separate from the four blood tanks. Only its slayer can claim it. */
    static void remember(FormedMachine m, ServerPlayer p, Mob mob) {
        var tag=m.data();
        if (tag.getLong(EXPIRES)>m.level().getGameTime() && tag.hasUUID(OWNER)
                && !p.getUUID().equals(tag.getUUID(OWNER))) return;
        tag.putString(SOUL,BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString());
        tag.putUUID(OWNER,p.getUUID());
        tag.putLong(EXPIRES,m.level().getGameTime()+6000);
        m.changed();
        Cue.burst(p.serverLevel(),Vec3.atCenterOf(m.controllerPos().above()),SoundEvents.SOUL_ESCAPE.value(),
                .6f,1.2f,ParticleTypes.SOUL,8);
    }

    static String soul(FormedMachine m, ServerPlayer p) {
        if (m==null) return "";
        var tag=m.data();
        return tag.getLong(EXPIRES)>m.level().getGameTime() && tag.hasUUID(OWNER)
                && p.getUUID().equals(tag.getUUID(OWNER)) ? tag.getString(SOUL) : "";
    }

    static void mend(ServerPlayer p,Mob mob) {
        var kind=BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        for (var gear:p.getHandSlots()) {
            if (gear.isDamaged() && kind.equals(gear.get(CraftingRegistry.BOUND_SOUL.get()))) {
                gear.setDamageValue(Math.max(0,gear.getDamageValue()-12));
                Cue.burst(p.serverLevel(),p.position().add(0,1,0),SoundEvents.AMETHYST_BLOCK_CHIME,
                        .55f,1.5f,ParticleTypes.SOUL,6);
                return;
            }
        }
    }

    /** Pin the actual stack and the soul, even if another item of the same kind is selected. */
    record Binding(ItemStack held, ItemStack copy, String soul) {
        static Binding start(FormedMachine m,ServerPlayer p) {
            var hand=p.getMainHandItem();
            return new Binding(hand,hand.copy(),PlinthRites.soul(m,p));
        }
        boolean unchanged(FormedMachine m,ServerPlayer p) {
            return p.getMainHandItem()==held && ItemStack.matches(copy,held) && soul.equals(PlinthRites.soul(m,p));
        }
        State apply(FormedMachine m,ServerPlayer p) {
            var id=ResourceLocation.tryParse(soul);
            if (!unchanged(m,p) || id==null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) return State.BROKEN;
            held.set(CraftingRegistry.BOUND_SOUL.get(),id);
            m.data().remove(SOUL);
            m.data().remove(OWNER);
            m.data().remove(EXPIRES);
            m.changed();
            return State.DONE;
        }
    }

    static State ready(ServerPlayer p,FormedMachine m,Action a) {
        if (a.weather()) return skyReady(p.serverLevel(),m.controllerPos().above(),a);
        if (a.summon()) return p.getPersistentData().getLong(CALL)>p.level().getGameTime() ? State.LIMIT : State.READY;
        if (a==Action.SOUL_STITCH) {
            if (soul(m,p).isEmpty()) return State.SOUL;
            var gear=p.getMainHandItem();
            if (gear.getCount()!=1 || !gear.isDamageableItem() || gear.has(CraftingRegistry.BOUND_SOUL.get()))
                return State.GEAR;
        }
        return State.READY;
    }

    static State release(ServerPlayer p,FormedMachine m,Spell spell,Binding binding) {
        var pos=m.controllerPos().above();
        if (spell.action().weather()) return sky(p.serverLevel(),pos,spell);
        if (spell.action().summon()) {
            State check=ready(p,m,spell.action());
            return check==State.READY ? call(p,pos,spell) : check;
        }
        return binding==null ? State.BROKEN : binding.apply(m,p);
    }

    private static State skyReady(ServerLevel level,BlockPos pos,Action a) {
        if (level.dimension()!=Level.OVERWORLD || !level.canSeeSky(pos.above()) ||
                !level.getGameRules().getBoolean(GameRules.RULE_WEATHER_CYCLE) ||
                !level.getBiome(pos).value().hasPrecipitation()) return State.SKY;
        if (SKY_REST.getOrDefault(level,0L)>level.getGameTime()) return State.WAIT;
        return weatherMatches(level,pos,a) ? State.WEATHER : State.READY;
    }

    /** Vanilla fades rain over several ticks. Check the authoritative flags instead of the interpolation. */
    private static boolean weatherMatches(ServerLevel level,BlockPos pos,Action a) {
        boolean local=Sky.source(level).local();
        boolean wet=local ? Sky.precipitating(level,pos) : level.getLevelData().isRaining();
        boolean thunder=local ? Sky.thunderingAt(level,pos) : level.getLevelData().isThundering();
        return switch(a) {
            case TEMPEST -> thunder && wet;
            case SUNBREAK -> !wet && !thunder;
            case RAIN_SONG -> wet;
            default -> false;
        };
    }

    private static State sky(ServerLevel level,BlockPos pos,Spell spell) {
        State check=skyReady(level,pos,spell.action());
        if (check!=State.READY) return check;
        switch(spell.action()) {
            case TEMPEST -> Sky.summonThunder(level,pos);
            case SUNBREAK -> Sky.clearStorms(level,pos);
            case RAIN_SONG -> Sky.summonRain(level,pos,spell.seconds()*20);
            default -> { return State.BROKEN; }
        }
        if (!weatherMatches(level,pos,spell.action())) return State.BROKEN;
        // Serialize competing calls even from different plinths while the sky changes.
        SKY_REST.put(level,level.getGameTime()+1200);
        return State.DONE;
    }

    private static State call(ServerPlayer p,BlockPos origin,Spell spell) {
        var level=p.serverLevel();
        Mob mob=spell.action()==Action.WOLF_CALL ? EntityType.WOLF.create(level) : EntityType.IRON_GOLEM.create(level);
        if (mob==null) return State.BROKEN;
        if (mob instanceof IronGolem golem) golem.setPlayerCreated(true);
        if (!place(p,origin,mob)) { mob.discard(); return State.SPACE; }
        long end=level.getGameTime()+spell.seconds()*20L;
        // Avoid wild wolf prey behaviour and prevent other players taming a temporary summon.
        if (mob instanceof net.minecraft.world.entity.animal.Wolf wolf) {
            wolf.setOwnerUUID(p.getUUID());
            wolf.setTame(true,true);
            wolf.setHealth(wolf.getMaxHealth());
        }
        mob.setCustomName(Component.translatable(HeartbloodCircle.KEY+spell.action().key()+".ally"));
        if (!Servants.bind(mob,p,CALL,end)) { mob.discard(); return State.LIMIT; }
        if (!level.addFreshEntity(mob)) { mob.discard(); return State.BROKEN; }
        p.getPersistentData().putLong(CALL,end);
        Cue.burst(level,mob.position(),SoundEvents.AMETHYST_BLOCK_RESONATE,.8f,.6f,ParticleTypes.SOUL,18);
        return State.DONE;
    }

    private static boolean place(ServerPlayer p,BlockPos pos,Mob mob) {
        var level=p.serverLevel();
        for (int radius=2;radius<=4;radius++) for (Direction d:Direction.Plane.HORIZONTAL)
            for (int dy=1;dy>=-3;dy--) {
                BlockPos at=pos.relative(d,radius).above(dy);
                if (!level.hasChunksAt(at.offset(-1,-1,-1),at.offset(1,3,1)) ||
                        !level.getWorldBorder().isWithinBounds(at) || !level.mayInteract(p,at) ||
                        !level.getBlockState(at.below()).isFaceSturdy(level,at.below(),Direction.UP)) continue;
                mob.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,p.getYRot(),0);
                var box=mob.getBoundingBox();
                if (level.noCollision(mob,box) && level.getEntities(mob,box).isEmpty()
                        && !level.containsAnyLiquid(box) && !level.getBlockState(at).is(net.minecraft.tags.BlockTags.FIRE))
                    return true;
            }
        return false;
    }
}
