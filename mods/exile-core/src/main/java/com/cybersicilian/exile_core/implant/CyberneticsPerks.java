package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.CharacterVerbs;
import com.cybersicilian.exile_core.gear.ChargeCells;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.skills.FieldMedicine;
import com.cybersicilian.exile_core.skills.NoticePerks;
import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Read the implant provider's own charge, operating status and private sight channels. */
public final class CyberneticsPerks {
    public static final String PHANTOM_FEEL = "cybernetics.phantom_feel", INTERFACE = "cybernetics.interface",
            HARDENED = "cybernetics.hardened", UPLINK = "cybernetics.uplink";
    static final double UPLINK_REACH = 16, INTERFACE_REACH = 8, SIGNAL_REACH = 8;
    private record Sample(long time, double energy) {}
    private static final Map<ServerPlayer,Sample> SAMPLES = new WeakHashMap<>();
    static final long HARDENED_SHIELD_TICKS = 200L;
    private static final Map<UUID, Long> HARDENED_UNTIL = new ConcurrentHashMap<>();

    private CyberneticsPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(CyberneticsPerks::onTick);
        NeoForge.EVENT_BUS.addListener(CyberneticsPerks::onIncoming);
        CharacterVerbs.sight(CyberneticsPerks::contacts);
    }

    /** Whether {@code p}'s implants are currently shock-hardened against limb-damage attenuation. */
    public static boolean isHardenedShielded(ServerPlayer p) {
        if (HARDENED_UNTIL.isEmpty()) return false;
        var key=Characters.id(p);
        Long until = HARDENED_UNTIL.get(key);
        if (until==null) return false;
        if (p.level().getGameTime()>=until || !ExileSkills.has(p,HARDENED)) {
            HARDENED_UNTIL.remove(key);
            return false;
        }
        return true;
    }

    /** Hardened: halve lightning/electric shock damage and shield implants from power drop. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || Implants.count(p) <= 0
                || !ExileSkills.has(p, HARDENED)) return;
        if (!isElectric(e.getSource())) return;
        e.setAmount(e.getAmount() * 0.5F);
        HARDENED_UNTIL.put(Characters.id(p), p.level().getGameTime() + HARDENED_SHIELD_TICKS);
        Implants.used(p);
        Implants.apply(p);
        CelestechImplants.refresh(p);
        p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY(0.8), p.getZ(), 8, 0.3, 0.5, 0.3, 0.05);
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    static boolean isElectric(DamageSource source) {
        if (source.is(DamageTypeTags.IS_LIGHTNING)) return true;
        String id = source.getMsgId().toLowerCase(Locale.ROOT);
        return id.contains("lightning") || id.contains("electric") || id.contains("shock")
                || id.contains("tesla") || id.contains("volt");
    }

    static int transferable(int cell,double reserve,double limit) {
        if (cell<=0 || reserve<0 || !Double.isFinite(reserve) || !Double.isFinite(limit)) return 0;
        return Math.min(cell,Math.max(0,(int)Math.floor(limit-reserve)));
    }

    public static int available(ServerPlayer p,ItemStack held) {
        if (!CelestechImplants.canCharge() || held.getCount()!=1 || !ChargeCells.isCell(held)) return 0;
        return transferable(ChargeCells.charge(held), CelestechImplants.stored(p), CelestechImplants.limit(p));
    }

    public static boolean transfer(ServerPlayer p,ItemStack held) {
        int offer=available(p,held);
        if (offer<=0) return false;
        int accepted=(int)Math.ceil(CelestechImplants.supply(p,offer));
        if (accepted<=0) return false;
        ChargeCells.setCharge(held,ChargeCells.charge(held)-accepted);
        p.displayClientMessage(Component.literal("Charge cell → Core  +" + PhysicalUnits.stored(accepted)),true);
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.5f,1.45f);
        return true;
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount%20!=7) return;
        if (!p.isAlive() || !NicheActs.real(p) || !ExileSkills.has(p, PHANTOM_FEEL) || FieldMedicine.standby(p)) {
            SAMPLES.remove(p);
            return;
        }
        double limit=CelestechImplants.limit(p);
        if (!(limit>0)) { SAMPLES.remove(p); return; }
        long now=p.level().getGameTime();
        double left=CelestechImplants.stored(p);
        var last=SAMPLES.put(p,new Sample(now,left));
        if (last==null || last.time()+20!=now || last.energy()<=left) return;
        long seconds=Math.max(0,Math.round(left/(last.energy()-left)));
        if (left>limit*.15 && seconds>30 || !NicheActs.rationed(p,"phantom_feel",200)) return;
        p.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(),SoundSource.PLAYERS,.6f,.55f);
        p.displayClientMessage(Component.literal("Core " + (int)Math.ceil(left*100/limit) + "% · ~" + seconds
                + " s at this draw"),true);
    }

    private static boolean sensor(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !FieldMedicine.standby(p) && CelestechImplants.powered(p,"intuicion");
    }

    private static boolean receiver(ServerPlayer p) {
        return !FieldMedicine.standby(p) && CelestechImplants.stored(p)>.5;
    }

    /** Use the per-player outline union so only eligible recipients see the contacts. */
    private static Set<Mob> contacts(ServerPlayer viewer) {
        boolean boost=ExileSkills.has(viewer,NoticePerks.SIGNAL_BOOST);
        if (!boost && !receiver(viewer)) return Set.of();
        var result=new HashSet<Mob>();
        if (boost && sensor(viewer)) reveal(viewer,true,false,result);
        if (receiver(viewer)) {
            for (var scout:Fellows.partyNear(viewer,viewer.position(),UPLINK_REACH)) {
                if (scout==viewer || !ExileSkills.has(scout, UPLINK) || !sensor(scout)) continue;
                reveal(scout,ExileSkills.has(scout,NoticePerks.SIGNAL_BOOST),true,result);
            }
        }
        return result;
    }

    private static void reveal(ServerPlayer scout,boolean boost,boolean visible,Set<Mob> out) {
        double range=visible?UPLINK_REACH:SIGNAL_REACH;
        var eye=scout.getEyePosition();
        var look=scout.getLookAngle();
        for (var m:scout.level().getEntitiesOfClass(Mob.class,scout.getBoundingBox().inflate(range))) {
            if (!(m instanceof Enemy) || !m.isAlive() || m.isAlliedTo(scout)) continue;
            double distance=m.distanceToSqr(scout);
            if (boost && distance<=SIGNAL_REACH*SIGNAL_REACH
                    || visible && distance<=range*range && look.dot(m.getEyePosition().subtract(eye).normalize())>=.7
                        && scout.hasLineOfSight(m)) out.add(m);
        }
    }

    /** Interface: sneak-use an empty hand in the air to open/touch a terminal within 8 blocks remotely. */
    public static void remote(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator() || !p.isSecondaryUseActive() || !p.getMainHandItem().isEmpty()
                || !NicheActs.real(p) || !receiver(p) || !ExileSkills.has(p, INTERFACE)) return;
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(INTERFACE_REACH)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = hit.getBlockPos();
        BlockState state = p.level().getBlockState(pos);
        if (!isTerminal(state) || !p.level().mayInteract(p,pos) || Locks.keepsOut(p.serverLevel(),pos,p)
                || !p.level().getWorldBorder().isWithinBounds(pos)) return;
        InteractionResult res = state.useWithoutItem(p.level(), p, hit);
        if (res.consumesAction()) {
            Implants.used(p);
            p.serverLevel().sendParticles(p, ParticleTypes.ELECTRIC_SPARK, true,
                    pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 5, 0.2, 0.2, 0.2, 0.02);
            p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.4F, 1.7F);
        }
    }

    public static boolean isTerminal(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String path = id.getPath();
        return path.contains("terminal") || path.contains("computer")
                || path.contains("monitor") || path.contains("console");
    }
}
