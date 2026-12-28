package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Action;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Spell;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.defense.TurretBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Removable fittings on the exposed steps. All clocks and prepaid shots live with the formed stone. */
final class CairnWatch {
    private static final String WARD="cairn_ward", VOLLEY="cairn_volley", RESERVE="cairn_reserve";
    private static final String REST="exile_core_cairn_rest";
    private static final int DRAW_TICKS=600, PER_CUP=4;
    private CairnWatch() {}

    static BlockPos rod(FormedMachine m) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            var at=m.controllerPos().relative(d,2);
            if (!m.level().hasChunkAt(at)) continue;
            var state=m.level().getBlockState(at);
            if (state.is(Blocks.LIGHTNING_ROD) && state.getValue(LightningRodBlock.FACING)==Direction.UP) return at;
        }
        return null;
    }

    static BlockPos tap(FormedMachine m) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            var at=m.controllerPos().relative(d,3);
            if (m.level().hasChunkAt(at) && m.level().getBlockState(at).is(Blocks.IRON_BARS)
                    && m.level().getBlockState(at.below()).is(Blocks.BONE_BLOCK)) return at;
        }
        return null;
    }

    static Action ward(FormedMachine m) {
        if (m==null || m.data().getInt(VOLLEY)<=0) return Action.NONE;
        String key=m.data().getString(WARD);
        for (Action a : HeartbloodMessages.RITES) if (a.ward() && a.key().equals(key)) return a;
        return Action.NONE;
    }

    static int shots(FormedMachine m) {
        if (m==null) return 0;
        return m.data().getInt(ward(m)==Action.NONE ? RESERVE : VOLLEY);
    }

    static void prime(FormedMachine m, Spell spell) {
        m.data().putString(WARD,spell.action().key());
        m.data().putInt(VOLLEY,spell.blood()*PER_CUP);
        // The enclosing ritual saves this together with its blood debit.
    }

    /** A shard against a base stone projects actual missing stones, then the fittings on that side. */
    static void guide(ServerPlayer player, FormedMachine m, HeartbloodLayout rules, BlockPos side) {
        var center=m.controllerPos();
        int tier=rules.tier(m.level(),center.above());
        var d=Direction.getNearest(side.getX()-center.getX(),0,side.getZ()-center.getZ());
        if (!d.getAxis().isHorizontal()) d=player.getDirection().getOpposite();
        if (tier>=2 && rod(m)==null) Cue.show(player,center.relative(d,2),new ItemStack(Items.LIGHTNING_ROD));
        if (tier>=3 && tap(m)==null) {
            var column=center.relative(d,3);
            Cue.show(player,column.below(),new ItemStack(Items.BONE_BLOCK));
            Cue.show(player,column,new ItemStack(Items.IRON_BARS));
        }
        if (tier==5) return;
        var layer=rules.layers().get(tier-1);
        int r=tier+1;
        var gaps=new java.util.ArrayList<BlockPos>();
        for (int x=-r;x<=r;x++) for (int z=-r;z<=r;z++) {
            var pos=center.offset(x,-tier,z);
            if (m.level().hasChunkAt(pos) && !m.level().getBlockState(pos).is(layer.material(x,z,r))) gaps.add(pos);
        }
        gaps.sort(Comparator.comparingDouble(side::distSqr));
        for (var gap : gaps.subList(0,Math.min(4,gaps.size()))) {
            var offset=gap.subtract(center);
            Cue.show(player,gap,new ItemStack(layer.material(offset.getX(),offset.getZ(),r)));
        }
    }

    static Tell reading(FormedMachine m, String part) {
        int filled=Integer.bitCount(HeartbloodCircle.cups(m));
        var vial=new ItemStack(CraftingRegistry.BLOOD_VESSEL.get());
        var dial=Tell.Dial.of(Cue.Gauge.PROGRESS,ChaliceInlet.amount(m)/(4.*RitualRules.CUP_MB),vial);
        if (part.equals("chalice")) return new Tell.Reading(dial,null,java.util.List.of(
                new Tell.Figure(Tell.Figure.COUNT,vial,Component.literal(ChaliceInlet.amount(m)+" / 1000 mB"))));
        var lines=new java.util.ArrayList<Tell.Figure>();
        lines.add(new Tell.Figure(Tell.Figure.COUNT,vial,Component.literal(filled+"/4")));
        if (rod(m)!=null) {
            Action a=ward(m);
            var name=Component.translatable(HeartbloodCircle.KEY+(a==Action.NONE ? "plain" : a.key()));
            lines.add(new Tell.Figure(Tell.Figure.COUNT,new ItemStack(Items.LIGHTNING_ROD),
                    name.append(" ×"+(shots(m)+(a==Action.NONE ? PER_CUP*filled : 0)))));
        }
        if (tap(m)!=null) lines.add(Tell.Figure.of(Tell.Figure.TIME,Items.IRON_BARS,
                Tell.Figure.time((int)Math.max(0,m.data().getLong(REST)-m.level().getGameTime()))));
        int links=Integer.bitCount(CairnConfluence.linked(m));
        if (links>0) lines.add(new Tell.Figure(Tell.Figure.COUNT,new ItemStack(Items.RED_STAINED_GLASS),
                Component.translatable(HeartbloodCircle.KEY+"confluence",links,links*10)));
        for (Action a : java.util.List.of(Action.BATTLE,Action.PEACE)) {
            int count=CairnSpawns.count(m,a);
            if (count>0) lines.add(new Tell.Figure(Tell.Figure.COUNT,
                    new ItemStack(a==Action.BATTLE ? Items.IRON_SWORD : Items.LILY_OF_THE_VALLEY),
                    Component.translatable(HeartbloodCircle.KEY+a.key()).append(" ×"+count)
                            .append(CairnSpawns.paused(m) ? Component.literal(" · ").append(Component.translatable(HeartbloodCircle.KEY+"dormant"))
                                    : Component.literal(StarAura.charged(m) ? " ✦" : ""))));
        }
        lines.add(StarAura.reading(m));
        return new Tell.Reading(dial,null,lines);
    }

    private static long beat(FormedMachine m) {
        return m.level().getGameTime()+m.controllerPos().hashCode();
    }

    static boolean due(FormedMachine m) { return Math.floorMod(beat(m),20)==0; }

    static void pulse(FormedMachine m, HeartbloodLayout rules) { pulse(m,rules,true); }

    static void pulse(FormedMachine m, HeartbloodLayout rules, boolean free) {
        if (!(m.level() instanceof ServerLevel level)) return;
        BlockPos rod=rod(m), tap=tap(m);
        if (rod==null && tap==null && m.data().contains("cairn_tier") && Math.floorMod(beat(m),100)!=0) return;
        BlockPos altar=m.controllerPos().above();
        int tier=rules.tier(level,altar);
        if (tier!=m.data().getInt("cairn_tier")) {
            m.data().putInt("cairn_tier",tier);
            for (int n=2;n<=5;n++) m.data().putBoolean("course_"+n,n<=tier);
            m.changed();
        }
        if (Math.floorMod(beat(m),100)==0) StarAura.pulse(level,m,tier);
        if (!free) return;
        if (tap!=null && tier>=3) draw(level,m,tap);
        if (rod==null || tier<2 || shots(m)==0 && HeartbloodCircle.cups(m)==0) return;
        Action a=ward(m);
        Spell spell=null;
        if (a!=Action.NONE) {
            var focus=rules.rites().stream().filter(r -> r.action()==a).findFirst().orElseThrow();
            if (focus.minimum()>tier) return;
            spell=focus.spell(tier);
        }
        // Emit above the basin so the altar itself cannot screen the opposite approach.
        Vec3 source=Vec3.atCenterOf(altar).add(0,.75,0);
        Vec3 tip=Vec3.atCenterOf(rod).add(0,.6,0);
        if (!clear(level,tip,source)) return;
        ParticleOptions mote=spell==null ? ParticleTypes.ELECTRIC_SPARK : HeartbloodEffects.mote(a);
        level.sendParticles(mote,tip.x,tip.y,tip.z,2,.05,.08,.05,.01);
        var priority=a==Action.BELL_BRAND ? Turrets.Priority.FLIERS : Turrets.Priority.RAIDERS;
        Mob target=TurretBlockEntity.target(level,source,8+2*tier,priority,
                mob -> threat(mob) && loaded(level,source,mob.getBoundingBox().getCenter()));
        if (target==null) return;
        Vec3 hit=target.getBoundingBox().getCenter();
        if (!target.hurt(level.damageSources().magic(),6)) return;
        spend(m,a);
        trace(level,tip,source,mote);
        trace(level,source,hit,mote);
        Cue.burst(level,source,SoundEvents.AMETHYST_BLOCK_RESONATE,.55f,1.6f,mote,6);
        if (spell!=null) enchant(level,source,target,hit,spell);
    }

    private static void spend(FormedMachine m, Action a) {
        int left=shots(m);
        if (a!=Action.NONE) {
            m.data().putInt(VOLLEY,left-1);
            if (left==1) m.data().remove(WARD);
        } else if (left>0) m.data().putInt(RESERVE,left-1);
        else {
            int cup=RitualRules.firstCup(HeartbloodCircle.cups(m),true);
            m.data().putInt(RESERVE,PER_CUP-1);
            HeartbloodCircle.fill(m,cup,false);
            return;
        }
        m.changed();
    }

    private static boolean eligible(Mob mob) {
        return mob.isAlive() && mob instanceof Enemy && !mob.isInvulnerable() && !mob.isSpectator()
                && !CairnFriends.allied(mob) && PlinthRites.eligible(mob);
    }

    static boolean threat(Mob mob) {
        return eligible(mob) && !mob.isPassenger() && !mob.isLeashed();
    }

    static boolean captive(Mob mob) {
        return eligible(mob) && !TurretBlockEntity.raider(mob)
                && (mob.getVehicle() instanceof Boat || mob.getVehicle() instanceof Minecart);
    }

    private static void draw(ServerLevel level, FormedMachine m, BlockPos tap) {
        long now=level.getGameTime();
        int cup=ChaliceInlet.available(m);
        if (cup<0 || now<m.data().getLong(REST)) return;
        Vec3 mouth=Vec3.atCenterOf(tap).add(0,1.05,0);
        level.sendParticles(ParticleTypes.CRIMSON_SPORE,mouth.x,mouth.y,mouth.z,2,.08,.1,.08,.01);
        Mob donor=level.getEntitiesOfClass(Mob.class,new AABB(tap).inflate(5),
                mob -> captive(mob) && RitualRules.canDraw(mob.getHealth(),now,mob.getPersistentData().getLong(REST))
                        && mob.distanceToSqr(Vec3.atCenterOf(tap))<=25 && clear(level,mouth,mob.getEyePosition()))
                .stream().min(Comparator.comparingDouble(mob -> mob.distanceToSqr(mouth))).orElse(null);
        if (donor==null) return;
        // A fixed transfer avoids damage multipliers, kill credit and retaliation. All taps share donor rest.
        float before=donor.getHealth();
        donor.setHealth(before-2);
        if (donor.getHealth()>=before) return;
        donor.getPersistentData().putLong(REST,now+DRAW_TICKS);
        m.data().putLong(REST,now+DRAW_TICKS);
        HeartbloodCircle.fill(m,cup,true);
        Vec3 vessel=Vec3.atCenterOf(HeartbloodCircle.cupPos(m,cup)).add(0,.22,0);
        trace(level,donor.getEyePosition(),mouth,ParticleTypes.CRIMSON_SPORE);
        trace(level,mouth,vessel,ParticleTypes.CRIMSON_SPORE);
        Cue.burst(level,vessel,SoundEvents.BOTTLE_FILL,.6f,.8f,ParticleTypes.CRIMSON_SPORE,12);
    }

    private static void enchant(ServerLevel level, Vec3 source, Mob target, Vec3 hit, Spell spell) {
        int duration=spell.seconds()*20;
        switch (spell.action()) {
            case FROST_THORN -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,duration,2));
            case BELL_BRAND -> target.addEffect(new MobEffectInstance(MobEffects.GLOWING,duration));
            case GALE_NAIL -> target.knockback(1.5,source.x-hit.x,source.z-hit.z);
            case FORKED_SKY -> {
                var second=TurretBlockEntity.target(level,hit,6,Turrets.Priority.NEAREST,
                        mob -> mob!=target && threat(mob) && loaded(level,hit,mob.getBoundingBox().getCenter()));
                if (second!=null && second.hurt(level.damageSources().magic(),4))
                    trace(level,hit,second.getBoundingBox().getCenter(),ParticleTypes.ELECTRIC_SPARK);
            }
            case RED_BRIAR -> CairnFriends.targets(level,source,8).stream()
                    .filter(p -> p.getHealth()<p.getMaxHealth())
                    .min(Comparator.comparingDouble(p -> p.distanceToSqr(source))).ifPresent(p -> {
                        p.heal(2);
                        trace(level,hit,p.getEyePosition(),ParticleTypes.HEART);
                    });
            default -> throw new IllegalArgumentException("Unknown rod rite");
        }
    }

    static boolean aid(ServerLevel level, BlockPos altar, Spell spell) {
        boolean helped=false;
        Vec3 center=Vec3.atCenterOf(altar);
        for (var p : CairnFriends.targets(level,center,spell.radius())) {
            boolean changed=false;
            if (spell.action()==Action.RALLY) changed=p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,spell.seconds()*20));
            else for (var effect : java.util.List.of(MobEffects.POISON,MobEffects.WITHER,MobEffects.WEAKNESS,MobEffects.BLINDNESS))
                changed|=p.removeEffect(effect);
            if (changed) trace(level,center,p.getEyePosition(),HeartbloodEffects.mote(spell.action()));
            helped|=changed;
        }
        return helped;
    }

    private static boolean loaded(ServerLevel level, Vec3 from, Vec3 to) {
        var bounds=new AABB(from,to);
        return level.hasChunksAt(BlockPos.containing(bounds.minX,bounds.minY,bounds.minZ),
                BlockPos.containing(bounds.maxX,bounds.maxY,bounds.maxZ));
    }

    private static boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
        return loaded(level,from,to) && TurretBlockEntity.inSight(level,from,to);
    }

    private static void trace(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions mote) {
        int steps=Math.min(32, (int)Math.ceil(from.distanceTo(to)*3));
        for (int i=0;i<steps;i++) {
            var point=from.lerp(to,(i+.5)/steps);
            level.sendParticles(mote,point.x,point.y,point.z,1,0,0,0,0);
        }
    }
}
