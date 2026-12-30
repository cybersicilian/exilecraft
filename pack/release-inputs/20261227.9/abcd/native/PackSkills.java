package trial;
import com.cybersicilian.exile.rules.AimSpread;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.combat.RangedAim;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.StillnessPerks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
final class PackSkills {
    public static final String SNAP_SHOT = "gunnery.snap_shot", FAN = "gunnery.fan_the_hammer", LAST_ROUND = "gunnery.last_round",
            BACKBLAST = "gunnery.backblast", TWO_GUNS = "gunnery.two_guns", HIP_BRACE = "gunnery.hip_brace";
    static final TagKey<Item> SIDEARMS = tag("sidearms"), REVOLVERS = tag("revolvers"), LAUNCHERS = tag("launchers"),
            HEAVY = tag("heavy_guns");
    static final double FAN_SPREAD = 9, BLAST_REACH = 5, BEHIND = -0.5;
    static final float RECOIL = 0.9F, BLAST_PUSH = 1.2F;
    static final int KNOCKED_DOWN = 40;


    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "weapons/" + name));
    }

    private static boolean has(ServerPlayer p, String perk) { return NicheActs.real(p) && ExileSkills.has(p, perk); }

    public static final String SUPPRESSOR = "gunsmithing.suppressor", PERCUSSION_LOCK = "gunsmithing.percussion_lock";
    static final double XP = 6.0;
    static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY || !NicheActs.real(p)
                || !e.getSlot().allowModification(p)) return;
        ItemStack gun = e.getStackedOnItem(), wool = e.getCarriedItem();
        if (!wool.is(ItemTags.WOOL) || !(gun.getItem() instanceof Arms.Tool) || gun.is(LAUNCHERS)
                || !ExileSkills.has(p, SUPPRESSOR)) return;
        e.setCanceled(true);
        if (Arms.state(gun).getBoolean("blocked")) return;
        if (Arms.state(gun).getBoolean("silenced")) {
            Cue.no(p, Why.DONE);
            return;
        }
        var data=Arms.state(gun); data.putBoolean("silenced",true); Arms.save(gun,data);
        wool.shrink(1);
        e.getSlot().setChanged();
        ExileXp.awardFirst(p, Skill.GUNSMITHING, XP, "suppressor:" + BuiltInRegistries.ITEM.getKey(gun.getItem()));
        p.level().playSound(null, p.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.8F, 0.8F);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.6F, 1.3F);
    }


    static void fired(ServerPlayer p, ItemStack gun){
        boolean quiet=Arms.state(gun).getBoolean("silenced");
        p.level().playSound(null,p.blockPosition(),quiet ? SoundEvents.WOOL_HIT : SoundEvents.FIREWORK_ROCKET_BLAST,
            SoundSource.PLAYERS,quiet ? .15f : .8f,quiet ? 1.5f : 1f);
        if (!quiet) {
            p.gameEvent(net.minecraft.world.level.gameevent.GameEvent.PROJECTILE_SHOOT);
            p.serverLevel().sendParticles(ParticleTypes.SMOKE,p.getX()+p.getLookAngle().x,p.getEyeY()+p.getLookAngle().y,
                p.getZ()+p.getLookAngle().z,1,0,0,0,0);
        }
        if (!gun.is(LAUNCHERS) || !has(p, BACKBLAST)) return;
        Vec3 look = p.getLookAngle();
        p.setDeltaMovement(p.getDeltaMovement().add(look.x * -RECOIL, 0.25, look.z * -RECOIL));
        p.hurtMarked = true;   // the client owns its player's motion: send the throw
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(BLAST_REACH), m -> m.isAlive() && m instanceof Enemy)) {
            Vec3 to = m.position().subtract(p.position());
            if (to.lengthSqr() > BLAST_REACH * BLAST_REACH || to.normalize().dot(look) > BEHIND) continue;
            m.knockback(BLAST_PUSH, -to.x, -to.z);
            m.hurtMarked = true;
            m.getNavigation().stop();
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, KNOCKED_DOWN, 4), p);
        }
        if (p.level() instanceof ServerLevel level) {
            Vec3 back = p.position().add(look.scale(-1.5)).add(0, 1, 0);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, back.x, back.y, back.z, 20, 0.6, 0.4, 0.6, 0.05);
        }
    }


    static void aim(ServerPlayer p,ItemStack gun,RoundEntity shot){
        if (!NicheActs.real(p) || !gun.is(HEAVY) || !onTheMove(p) || ExileSkills.has(p, HIP_BRACE)) return;
        Vec3 v = shot.getDeltaMovement();
        if (v.lengthSqr() < 1.0E-6) return;
        double stray = Math.abs(AimSpread.onTheMove(p.getRandom().nextGaussian()));
        shot.setDeltaMovement(RangedAim.turn(v, Math.toRadians(stray), p.getRandom()));
    }

    /** Walking or sprinting this tick; standing, or creeping crouched, is not. */
    static boolean onTheMove(ServerPlayer p) {
        return p.isSprinting() || (!p.isShiftKeyDown() && StillnessPerks.stillTicks(p) == 0);
    }
}
