package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile.rules.body.*;
import com.cybersicilian.exile.rules.body.Treatments.Treatment;
import com.cybersicilian.exile_core.body.*;
import com.cybersicilian.exile_core.implant.CelestechImplants;
import com.cybersicilian.exile_core.implant.CyberneticsPerks;
import com.cybersicilian.exile_core.implant.Implants;
import com.cybersicilian.exile_core.event.NicheTicks;

public final class FieldMedicine {
    private static final TagKey<Item> SPIRITS = TagKey.create(net.minecraft.core.registries.Registries.ITEM,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_core","drinks/spirits"));

    static void init() {
        ServerPerkTicks.add(e -> tick((ServerPlayer)e.getEntity()));
        NeoForge.EVENT_BUS.addListener(FieldMedicine::wound);
        NeoForge.EVENT_BUS.addListener(FieldMedicine::hit);
        NeoForge.EVENT_BUS.addListener(FieldMedicine::drink);
        SicknessSources.ward(Sickness.PRESSURE_SICKNESS,p -> has(p,"under_pressure.slow_rise") && p.isInWater()
                && is(p.getMainHandItem(),"string|lead|.*rope") && p.getDeltaMovement().y<=0.12);
        SicknessSources.ward(Sickness.INFECTION,p -> active(p,"washed"));
        add("allergies.bless_you", "a pollen handkerchief", "Sneeze near a townsperson to get a handkerchief. Shake it later for one deliberate sneeze, even away from flowers.",
                c -> c.h.is(Items.PAPER) && marked(c.h,"pollen") && !c.p.isShiftKeyDown()
                        && !c.data.getBoolean("sneeze") && !QuirkPerks.honeyed(c.p) && !FeatKit.feat(c.p,"pollen_proof"),
                c -> {
                    start(c.p,"releasedPollen",10);
                    c.h.consume(1,c.p);
                    NicheTicks.sneeze(c.p);
                    return true;
                });
        add("antivenom.tie_it_off", "one cord and active poison", "Tie with cord to pause poison. Untie with empty hands to recover the cord and resume the poison. You cannot bind a weakened arm.",
                c -> c.p.getPersistentData().contains(HandVerbPerks.TIED) ? c.h.isEmpty()
                        : c.h.is(HandVerbPerks.CORDAGE) && c.p.hasEffect(MobEffects.POISON) && !c.p.hasEffect(MobEffects.WEAKNESS),
                c -> HandVerbPerks.tieOff(c.p,c.h));
        add("antivenom.know_the_bite", "a recent bite on you or a party member", "Inspect yourself or a party member within a minute of a bite. Read the poison time and reveal the attacker for five seconds within 24 blocks.",
                c -> (c.target==null || c.ally()) && active(patient(c),"biteUntil"), FieldMedicine::readBite);
        add("cybernetics.self_surgery", "a workbench, charged cell and energy core", "Hold a charge cell at a workbench. Transfer only what fits in your energy core. The rest stays in the cell.",
                c -> c.edit() && c.at(".*(workbench|crafting_table)") && CyberneticsPerks.available(c.p,c.h)>0,
                c -> CyberneticsPerks.transfer(c.p,c.h));
        add("cybernetics.tap_to_wake", "an empty hand and implants", "Tap to suspend or restore implant effects and energy use. Your stored charge stays in the core.",
                c -> c.h.isEmpty() && (standby(c.p) || switchable(c.p)), c -> {
            boolean sleep=!standby(c.p);
            c.data.putBoolean("standby",sleep);
            c.data.remove("sleepImplant");
            Implants.apply(c.p);
            CelestechImplants.refresh(c.p);
            sound(c.p,SoundEvents.LEVER_CLICK,sleep?.5f:1.5f);
            return c.say(sleep ? "Implants asleep" : "Implants awake");
        });
        add("deep_breaths.test_the_air", "a candle", "Aim up to four blocks ahead. The flame stays alight in clear air and smokes near hazards or clouds.",
                c -> c.h.is(ItemTags.CANDLES), c -> {
            var eye=c.p.getEyePosition();
            var aim=c.p.pick(4,1,false).getLocation();
            if (eye.distanceToSqr(aim)<.36) return false;
            var sample=aim.subtract(c.p.getLookAngle().scale(.15));
            var pos=BlockPos.containing(sample);
            if (!c.l.hasChunkAt(pos)) return false;
            boolean bad=SicknessSources.badAir(c.p,pos) || TrackPerks.smoky(c.l,sample,sample)
                    || !c.l.getEntitiesOfClass(AreaEffectCloud.class,new AABB(sample,sample).inflate(4),
                            cloud -> cloud.isAlive() && cloud.distanceToSqr(sample)<=cloud.getRadius()*cloud.getRadius()).isEmpty();
            Cue.motes(c.l,sample,bad?ParticleTypes.SMOKE:ParticleTypes.FLAME,6,0.1);
            return c.say(bad ? "× Unsafe air" : "✓ Clear air");
        });
        add("deep_breaths.cough_it_up", "dust in your lungs", "Clear accumulated exposure once every ten seconds. Established lung sickness still needs treatment.",
                c -> ExileBody.data(c.p).sicknesses().exposure(Sickness.LUNG_SICKNESS)>0 && !active(c.p,"cough"), c -> {
            if (!ExileBody.data(c.p).sicknesses().ease(Sickness.LUNG_SICKNESS,Double.MAX_VALUE,0)) return false;
            start(c.p,"cough",200);
            sound(c.p,SoundEvents.PANDA_SNEEZE,0.7f); return true;
        });
        add("fasting.tighten_the_belt", "", "Tighten your belt to quiet hunger for an hour.",
                c -> !active(c.p,"belt"), c -> c.buff("belt",1000));
        add("recovery.splint", "stick and off-hand string", "Splint your worst wound.",
                c -> c.h.is(Items.STICK) && c.o.is(Items.STRING), c -> {
            if(ExileBody.treatNeediest(c.p,Treatment.SPLINT).isEmpty()) return false;
            c.h.shrink(1); c.o.shrink(1); return true;
        });
        add("resilience.cold_compress", "snow or wet cloth", "Apply a cold compress.",
                c -> c.hand("snow|snow_block|snowball|wet_.*(cloth|rag|bandage)")
                        || c.p.isInWaterRainOrBubble() && c.hand(".*(cloth|rag|wool|bandage)"), c -> {
            if (!ExileBody.cool(c.p)) return false;
            if (c.hand("snow|snow_block|snowball")) c.h.shrink(1);
            return true;
        });
        add("rotproof.salt_the_wound", "salt", "Stop withering before it spreads.",
                c -> c.hand("salt|.*_salt") && c.p.hasEffect(MobEffects.WITHER), c -> { c.h.shrink(1); return c.p.removeEffect(MobEffects.WITHER); });
        add("rotproof.bind_it", "cloth", "Bind your worst limb during withering.",
                c -> c.hand(".*(cloth|wool|bandage)") && c.p.hasEffect(MobEffects.WITHER), c -> { c.h.shrink(1); ExileBody.treatNeediest(c.p,Treatment.SPLINT); return c.buff("bound",600); });
        add("self_awareness.check_yourself", "a mirror or still water", "Check each limb.",
                c -> c.at(".*mirror") || c.p.isInWater() || c.l.getFluidState(c.b.above()).isSource(), c -> {
            var health=ExileBody.health(c.p); if(health==null) return false;
            List<Component> lines=new ArrayList<>();
            for(BodyPart part:BodyPart.values()) lines.add(ExileBody.name(part).copy().append("  "+(int)health.health(part)+"/"+health.max(part)));
            Cue.read(c.p,lines); return true;
        });
        add("spellshock.ground_out", "", "Ground one lingering spell while standing on solid earth.",
                c -> c.p.onGround(), c -> {
            for(var m:List.of(MobEffects.WEAKNESS,MobEffects.BLINDNESS,MobEffects.LEVITATION,MobEffects.CONFUSION,MobEffects.DIG_SLOWDOWN))
                if(c.p.removeEffect(m)) return true;
            return false;
        });
        add("vampire.clot", "an empty hand", "Close a bleeding wound.",
                c -> c.h.isEmpty() && WardBonds.bleeding(c.p), c -> WardBonds.staunch(c.p));
        com.cybersicilian.exile_core.character.CharacterVerbs.sight(p ->
                has(p,"warding.triage") ? casualties(p) : List.of());
        add("warding.triage", "an empty hand", "Read nearby party injuries, worst first, and follow the bearing to the most urgent.",
                c -> c.h.isEmpty() && !casualties(c.p).isEmpty(), FieldMedicine::triage);
        add("warding.lifeline", "an empty hand and a party member", "Link one ally within reach. Repeat to break the link.",
                c -> c.ally() && c.h.isEmpty(), WardBonds::link);
        add("warding.aegis_ward", "an empty hand and a party member", "Protect this ally from the next hit for one minute.",
                c -> c.ally() && c.h.isEmpty(), c -> WardBonds.ward(c,false));
        add("warding.spell_ward", "an empty hand and a party member", "Protect this ally from the next spell for one minute.",
                c -> c.ally() && c.h.isEmpty(), c -> WardBonds.ward(c,true));
        add("warding.clean_the_wound", "a water bottle, water bucket or spirits", "Wash yourself or a party member with water or spirits.",
                c -> (c.target==null || c.ally()) && (c.h.is(Items.WATER_BUCKET) || c.h.is(SPIRITS) || c.h.getOrDefault(DataComponents.POTION_CONTENTS,net.minecraft.world.item.alchemy.PotionContents.EMPTY).is(net.minecraft.world.item.alchemy.Potions.WATER)), c -> {
            var t=patient(c); start(t,"washed",2400); ExileBody.treatNeediest(t,Treatment.BANDAGE);
            if (c.h.is(SPIRITS)) {
                var empty = c.h.getCraftingRemainingItem();
                c.h.shrink(1);
                if (!empty.isEmpty()) give(c.p,empty);
                return true;
            }
            return c.make(new ItemStack(c.h.is(Items.WATER_BUCKET)?Items.BUCKET:Items.GLASS_BOTTLE));
        });
        add("warding.shoulder_carry", "an injured party member", "Lift your ally. They can dismount to get down.",
                c -> c.ally() && weak(c.living) && !c.p.isVehicle() && !c.living.isPassenger(), c -> c.living.startRiding(c.p,true));
    }

    private static List<ServerPlayer> casualties(ServerPlayer p) {
        return Fellows.partyNear(p,p.position(),24).stream().filter(q -> q != p && q.isAlive()
                && ExileBody.ailing(q).missing() > 0).toList();
    }

    private record Injury(ServerPlayer ally, double fraction, Component line) {}

    private static Injury worst(ServerPlayer patient, ServerPlayer viewer) {
        var body = ExileBody.health(patient);
        var line = patient.getDisplayName().copy().append(" · " + Math.round(viewer.distanceTo(patient)) + " m · ");
        if (body == null) return new Injury(patient,patient.getHealth()/patient.getMaxHealth(),
                line.append(Math.round(patient.getHealth()) + "/" + Math.round(patient.getMaxHealth())));
        BodyPart worst = Arrays.stream(BodyPart.values()).min(Comparator.comparingDouble(body::fraction)).orElseThrow();
        return new Injury(patient, body.fraction(worst), line.append(ExileBody.name(worst))
                .append(" " + Math.round(100*body.fraction(worst)) + "%"));
    }

    static boolean triage(PerkAction c) {
        var injured = casualties(c.p).stream().map(q -> worst(q,c.p))
                .sorted(Comparator.comparingDouble(Injury::fraction)).toList();
        if (injured.isEmpty()) return false;
        NavigationPerks.lead(c.p, injured.getFirst().ally().blockPosition(), 200);
        Cue.read(c.p, injured.stream().map(Injury::line).toList());
        return true;
    }

    private static ServerPlayer patient(PerkAction c) { return c.ally()?(ServerPlayer)c.target:c.p; }
    static boolean weak(LivingEntity p) {
        if (p.getHealth() <= p.getMaxHealth() * .25) return true;
        var body = p instanceof ServerPlayer q ? ExileBody.health(q) : null;
        return body != null && Arrays.stream(BodyPart.values()).anyMatch(part -> part.isLeg() && body.broken(part));
    }

    private static boolean switchable(ServerPlayer p) {
        return CelestechImplants.count(p)>0 || !Implants.data(p).loadout().isEmpty();
    }

    public static boolean standby(ServerPlayer p) {
        return state(p).getBoolean("standby") && has(p,"cybernetics.tap_to_wake");
    }

    public static boolean asleep(ServerPlayer p,BodyPart part,int slot) {
        return standby(p) || slot==0 && part.id().equals(state(p).getString("sleepImplant"))
                && has(p,"cybernetics.tap_to_wake");
    }

    public static boolean holdSneeze(ServerPlayer p) {
        if(FeatKit.feat(p,"pollen_proof") || QuirkPerks.honeyed(p))return true;
        if(has(p,"allergies.hold_it_in") && p.isShiftKeyDown()) { state(p).putBoolean("sneeze",true); return true; }
        if(has(p,"allergies.bless_you") && !active(p,"releasedPollen"))
            for(Mob m:near(p,Mob.class,6)) if(town(m) && p.hasLineOfSight(m) && ready(m,"bless",1200)) {
            var cloth=named(Items.PAPER,"Pollen handkerchief");
            mark(cloth,"pollen","1");
            tell(p,m,"Bless you!");
            give(p,cloth);
            break;
        }
        return false;
    }
    private static void drink(LivingEntityUseItemEvent.Finish e) {
        if(e.getEntity() instanceof ServerPlayer p && has(p,"fasting.water_fast") && e.getItem().getOrDefault(DataComponents.POTION_CONTENTS,
                net.minecraft.world.item.alchemy.PotionContents.EMPTY).is(net.minecraft.world.item.alchemy.Potions.WATER)) {
            start(p,"belt",2400); p.removeEffect(MobEffects.HUNGER);
        }
    }
    private static void wound(LivingDamageEvent.Post e) {
        if (e.getNewDamage()<=0 || !(e.getEntity() instanceof ServerPlayer p)
                || !(e.getSource().getDirectEntity() instanceof Mob beast) || !HazardPerks.venomous(beast)) return;
        var d=state(p);
        d.putString("bite",label(beast));
        d.putUUID("bittenBy",beast.getUUID());
        d.putString("biteWorld",p.level().dimension().location().toString());
        start(p,"biteUntil",1200);
    }

    private static boolean readBite(PerkAction c) {
        var patient=patient(c);
        var d=state(patient);
        var culprit=d.hasUUID("bittenBy") && c.l.dimension().location().toString().equals(d.getString("biteWorld"))
                ? c.l.getEntity(d.getUUID("bittenBy")) : null;
        if (culprit instanceof Mob beast && beast.isAlive() && c.p.distanceToSqr(beast)<=24*24)
            fx(beast,MobEffects.GLOWING,100);
        var poison=patient.getEffect(MobEffects.POISON);
        return c.say(d.getString("bite")+" · "+(poison==null ? "No active poison" :
                poison.isInfiniteDuration() ? "Persistent poison" : "Poison · "+(poison.getDuration()+19)/20+" s"));
    }

    private static void hit(LivingIncomingDamageEvent e) {
        if(!(e.getEntity() instanceof ServerPlayer p)) return;

        if(e.getSource().is(net.minecraft.world.damagesource.DamageTypes.WITHER) && active(p,"bound"))
            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if(e.getSource().is(DamageTypeTags.IS_PROJECTILE) && e.getSource().is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC)
                && has(p,"spellshock.hackles")) sound(p,SoundEvents.AMETHYST_BLOCK_CHIME,2);
    }
    private static void tick(ServerPlayer p) {
        if(p.tickCount%10!=0) return;
        if(state(p).contains("biteUntil") && !active(p,"biteUntil")) {
            for (String key:new String[]{"bite","bittenBy","biteWorld","biteUntil"}) state(p).remove(key);
        }
        if(!p.isShiftKeyDown() && state(p).getBoolean("sneeze")) { state(p).remove("sneeze"); NicheTicks.sneeze(p); }
        if(active(p,"bound")) p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if(has(p,"spellshock.hackles")) for(Projectile bolt:near(p,Projectile.class,12))
            if((bolt instanceof AbstractHurtingProjectile || bolt instanceof ThrownPotion)
                    && bolt.getDeltaMovement().dot(p.position().subtract(bolt.position()))>0
                    && p.getLookAngle().dot(bolt.position().subtract(p.position()))<0 && ready(p,"hackles",30))
                sound(p,SoundEvents.AMETHYST_BLOCK_CHIME,2);
        if(p.tickCount%40!=0) return;
        if(has(p,"afterglow.count_the_ticks") && p.getDeltaMovement().horizontalDistanceSqr()<.001) {
            int units=GeigerCounterItem.units(GeigerCounterItem.dose(p));
            if(units>0) { sound(p,SoundEvents.UI_BUTTON_CLICK.value(),Math.min(2,.5f+units*.05f));
                Cue.show(p,p.blockPosition(),new ItemStack(Items.REDSTONE),units); }
        }
        if(p.isSleeping() && has(p,"recovery.sleep_it_off") && ExileBody.mendWounds(p)>0) p.stopSleepInBed(true,true);
        if(has(p,"warding.bedside_watch") && p.isShiftKeyDown()) for(var friend:near(p,ServerPlayer.class,4))
            if(friend.isSleeping() && Fellows.sameParty(p,friend) && p.hasLineOfSight(friend)) ExileBody.knit(friend,1);
    }
}
