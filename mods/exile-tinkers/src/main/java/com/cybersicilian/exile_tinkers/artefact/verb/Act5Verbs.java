package com.cybersicilian.exile_tinkers.artefact.verb;

import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.tools.entity.ThrownTool;

/** The Act 5 Artefacts' verbs (the Foundry's six, #2586): frost, wind, stone and the masked tribe. */
final class Act5Verbs {
    /** Frostmaw's Tusk: how far the rime runs, how wide, and how long past frozen through it holds. */
    static final double RIME_LENGTH = 6.0, RIME_WIDTH = 1.2;
    static final int RIME_EXTRA = 200;
    /** Orrery Staff: how long a spun foe turns on others, and how far it looks for one. */
    static final int SPUN_TICKS = 80;
    static final double SPUN_RANGE = 8.0;
    /** Leeward Bow: how near you an arrow must land to lift you, and how hard it lifts (about 6 blocks). */
    static final double UPDRAFT_RANGE = 3.0, UPDRAFT_LIFT = 1.1;
    static final int UPDRAFT_SAFE = 100;
    /** Sun Disc: how long a dazzled foe's blows miss. */
    static final int DAZZLE_TICKS = 60;
    /** Damper Crossbow: how long a damped foe launches nothing. */
    static final int DAMPER_TICKS = 100;
    /** Sculptor's Wand: the pillar's height and how long it stands. */
    static final int PILLAR_HEIGHT = 3, PILLAR_TICKS = 400;
    /** Frostmaw Staff: the field's reach and how long it lasts; Speed V is twice as fast. */
    static final double FIELD_RANGE = 5.0;
    static final int FIELD_TICKS = 200, FIELD_SPEED = 4;
    /** Mask-Song Staff: how far it looks for the weakest ally, and the heal. */
    static final double MASK_RANGE = 12.0;
    static final float MASK_HEAL = 4.0F;
    /** Guardian's Lash: how far its ward reaches your summons, and how long it holds. */
    static final double GUARD_RANGE = 16.0;
    static final int GUARD_TICKS = 200;
    /** Raptor Horn: how long the pack hunts, how near packmates must be, and the most they add. */
    static final int PACK_TICKS = 400, PACK_MOST = 4;
    static final double PACK_RANGE = 4.0;
    /** Sculptor's Lute: how far from you summons share harm. */
    static final double SHARE_RANGE = 24.0;

    static final ModifierId RIME_LINE = ArtefactVerbs.verb("rime_line", RimeLine::new);
    static final ModifierId UNPLATE = ArtefactVerbs.verb("unplate", Unplate::new);
    static final ModifierId ORRERY = ArtefactVerbs.verb("orrery", Orrery::new);
    static final ModifierId UPDRAFT = ArtefactVerbs.marker("updraft");
    static final ModifierId DAZZLE = ArtefactVerbs.marker("dazzle");
    static final ModifierId DAMPER = ArtefactVerbs.marker("damper");
    static final ModifierId PILLAR = ArtefactVerbs.marker("pillar");
    static final ModifierId ICE_FIELD = ArtefactVerbs.marker("ice_field");
    static final ModifierId MASK_SONG = ArtefactVerbs.marker("mask_song");
    static final ModifierId GUARD = ArtefactVerbs.verb("guard", Guard::new);
    static final ModifierId PACK_CALL = ArtefactVerbs.marker("pack_call");
    static final ModifierId SHARED_STONE = ArtefactVerbs.marker("shared_stone");

    private static final Map<Mob, Spun> SPUN = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> SAFE_FALL = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> DAZZLED = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> DAMPED = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> WARDED = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> PACKS = new WeakHashMap<>();
    private static final List<Field> FIELDS = new ArrayList<>();
    private static boolean sharing;

    private record Field(ServerLevel level, Vec3 at, long until) {}

    private record Spun(LivingEntity by, long until) {}

    private Act5Verbs() {}

    static void load() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(Act5Verbs::onUse);
        NeoForge.EVENT_BUS.addListener(Act5Verbs::onImpact);
        NeoForge.EVENT_BUS.addListener(Act5Verbs::onFall);
        NeoForge.EVENT_BUS.addListener(Act5Verbs::onDamaged);
        NeoForge.EVENT_BUS.addListener(Act5Verbs::onIncoming);
        NeoForge.EVENT_BUS.addListener(Act5Verbs::onJoin);
        NeoForge.EVENT_BUS.addListener(Act5Verbs::onStopUsing);
        NeoForge.EVENT_BUS.addListener(Act5Verbs::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(Act5Verbs::onLevelTick);
        NeoForge.EVENT_BUS.addListener(Act5Verbs::onTarget);
    }

    private static boolean live(Map<LivingEntity, Long> marks, LivingEntity who) {
        Long until = marks.get(who);
        return until != null && until > who.level().getGameTime();
    }

    /** Frostmaw's Tusk: a charged blow runs rime along the ground ahead and freezes the foes on it. */
    static final class RimeLine extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (context.isFullyCharged()) rime(attacker);
        }
    }

    /** Freezes through every foe on the ground in the line {@link #RIME_LENGTH} ahead of {@code from}; how many. */
    static int rime(LivingEntity from) {
        Vec3 dir = from.getLookAngle().multiply(1, 0, 1);
        if (dir.lengthSqr() < 1.0E-4) return 0;
        dir = dir.normalize();
        Vec3 start = from.position(), end = start.add(dir.scale(RIME_LENGTH));
        int n = 0;
        for (LivingEntity l : from.level().getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(RIME_WIDTH, 1.0, RIME_WIDTH),
                l -> ArtefactVerbs.foe(l, from) && l.onGround())) {
            Vec3 to = l.position().subtract(start);
            double along = to.dot(dir);
            if (along < 0 || along > RIME_LENGTH || to.subtract(dir.scale(along)).multiply(1, 0, 1).length() > RIME_WIDTH) continue;
            l.setTicksFrozen(Math.max(l.getTicksFrozen(), l.getTicksRequiredToFreeze() + RIME_EXTRA));
            n++;
        }
        if (from.level() instanceof ServerLevel level) {
            for (int i = 1; i <= RIME_LENGTH; i++) {
                Vec3 at = start.add(dir.scale(i));
                level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 0.1, at.z, 4, 0.3, 0.05, 0.3, 0.01);
            }
            level.playSound(null, from.getX(), from.getY(), from.getZ(), SoundEvents.POWDER_SNOW_PLACE, SoundSource.PLAYERS, 1.0F, 0.7F);
        }
        return n;
    }

    /** Wroughtnaut's Maul: a blow from behind knocks a piece of a mob's armour off, and it breaks. */
    static final class Unplate extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (target instanceof Mob m && Act2Verbs.fromBehind(m, m.position().subtract(attacker.position()))) unplate(m);
        }
    }

    /** Knocks one piece of {@code m}'s armour off, the outermost first; whether it wore any. */
    static boolean unplate(Mob m) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (m.getItemBySlot(slot).isEmpty()) continue;
            m.setItemSlot(slot, ItemStack.EMPTY);
            m.level().playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1.0F, 0.7F);
            return true;
        }
        return false;
    }

    /** Orrery Staff: a charged blow sets a mob spinning, and it turns on the creature nearest it. */
    static final class Orrery extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (context.isFullyCharged() && target instanceof Mob m && m.isAlive()) spinAround(m, attacker);
        }
    }

    /** {@code m} turns on the creature nearest it but {@code by} for {@link #SPUN_TICKS}; whom it turned on, or null. */
    static LivingEntity spinAround(Mob m, LivingEntity by) {
        SPUN.put(m, new Spun(by, m.level().getGameTime() + SPUN_TICKS));
        LivingEntity next = null;
        double bestD = SPUN_RANGE * SPUN_RANGE;
        for (LivingEntity l : m.level().getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(SPUN_RANGE),
                l -> l != m && l != by && l.isAlive() && !(l instanceof Player) && ArtefactVerbs.ownerOf(l) != by)) {
            double d = l.distanceToSqr(m);
            if (d < bestD) {
                bestD = d;
                next = l;
            }
        }
        m.setTarget(next);
        if (m.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ENCHANTED_HIT, m.getX(), m.getEyeY() + 0.3, m.getZ(), 10, 0.4, 0.1, 0.4, 0.1);
        }
        return next;
    }

    /** Whether {@code m} is spinning from a blow of {@code by}'s now. */
    static boolean spun(Mob m, LivingEntity by) {
        Spun s = SPUN.get(m);
        return s != null && s.by() == by && s.until() > m.level().getGameTime();
    }

    /** Guardian's Lash: a crack wards your summons; the first blow each takes turns back on its striker. */
    static final class Guard extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            guard(attacker);
        }
    }

    /** Wards every summon of {@code owner}'s within {@link #GUARD_RANGE} for {@link #GUARD_TICKS}; how many. */
    static int guard(LivingEntity owner) {
        long until = owner.level().getGameTime() + GUARD_TICKS;
        List<Mob> mine = ArtefactVerbs.summons(owner, GUARD_RANGE);
        for (Mob m : mine) WARDED.put(m, until);
        if (owner.level() instanceof ServerLevel level) {
            for (Mob m : mine) level.sendParticles(ParticleTypes.ENCHANT, m.getX(), m.getY(0.6), m.getZ(), 8, 0.3, 0.4, 0.3, 0.2);
        }
        return mine.size();
    }

    /** Spends {@code m}'s ward on a blow from {@code striker}: it takes none, and the striker takes it; whether it had one. */
    static boolean turnBack(LivingEntity m, LivingEntity striker, float amount) {
        if (!live(WARDED, m) || striker == ArtefactVerbs.ownerOf(m)) return false;
        WARDED.remove(m);
        striker.hurt(m.damageSources().thorns(m), amount);
        m.level().playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    /** Raptor Horn makes a pack. */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = e.getItemStack();
        if (ArtefactVerbs.has(stack, PACK_CALL) && !p.getCooldowns().isOnCooldown(stack.getItem())) {
            PACKS.put(p, p.level().getGameTime() + PACK_TICKS);
        }
    }

    /** Leeward Bow's arrows lift you; the Sculptor's Wand's bolts raise pillars where they land. */
    private static void onImpact(ProjectileImpactEvent e) {
        Projectile pr = e.getProjectile();
        if (!(pr.level() instanceof ServerLevel level)) return;
        Vec3 at = e.getRayTraceResult().getLocation();
        if (ArtefactVerbs.stamped(pr, UPDRAFT) && pr.getOwner() instanceof LivingEntity owner && owner.level() == level
                && owner.position().distanceTo(at) <= UPDRAFT_RANGE) {
            updraft(owner);
        }
        if (ArtefactVerbs.stamped(pr, PILLAR) && e.getRayTraceResult() instanceof BlockHitResult hit && hit.getDirection() == Direction.UP) {
            pillar(level, hit.getBlockPos().above(), pr.getOwner() instanceof Player p ? p : null);
        }
    }

    /** Leeward Bow: throws {@code who} up about six blocks and spares them the fall. */
    static void updraft(LivingEntity who) {
        Vec3 v = who.getDeltaMovement();
        who.setDeltaMovement(v.x, UPDRAFT_LIFT, v.z);
        who.hurtMarked = true;
        who.fallDistance = 0;
        SAFE_FALL.put(who, who.level().getGameTime() + UPDRAFT_SAFE);
        if (who.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.GUST, who.getX(), who.getY(), who.getZ(), 2, 0.3, 0.1, 0.3, 0);
            level.playSound(null, who.getX(), who.getY(), who.getZ(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
        }
    }

    private static void onFall(LivingFallEvent e) {
        if (SAFE_FALL.remove(e.getEntity()) != null) e.setCanceled(true);
    }

    /** Sculptor's Wand: a stone pillar rises from {@code base}, lifting what stands there; its height. */
    static int pillar(ServerLevel level, BlockPos base, Player by) {
        int h = 0;
        while (h < PILLAR_HEIGHT && level.getBlockState(base.above(h)).isAir()) h++;
        if (h == 0) return 0;
        AABB column = new AABB(base).expandTowards(0, h, 0);
        List<LivingEntity> lifted = level.getEntitiesOfClass(LivingEntity.class, column);
        int placed = 0;
        while (placed < h && TempBlocks.place(level, base.above(placed), Blocks.SMOOTH_STONE.defaultBlockState(), PILLAR_TICKS, by)) placed++;
        for (LivingEntity l : lifted) l.teleportTo(l.getX(), base.getY() + placed, l.getZ());
        if (placed > 0) level.playSound(null, base, SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 1.0F, 0.6F);
        return placed;
    }

    /** Sun Disc dazzles; Damper Crossbow damps; Sculptor's Wand's spells raise a pillar under the foe. */
    private static void onDamaged(LivingDamageEvent.Post e) {
        DamageSource src = e.getSource();
        LivingEntity target = e.getEntity();
        if (!(target.level() instanceof ServerLevel level) || e.getNewDamage() <= 0 || src.getDirectEntity() == null) return;
        long now = level.getGameTime();
        if (src.getDirectEntity() instanceof ThrownTool disc && ArtefactVerbs.has(disc.getDisplayTool(), DAZZLE)
                && disc.getOwner() instanceof LivingEntity thrower && sunlit(thrower)) {
            DAZZLED.put(target, now + DAZZLE_TICKS);
            level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getEyeY(), target.getZ(), 8, 0.2, 0.2, 0.2, 0.05);
        }
        if (ArtefactVerbs.stamped(src.getDirectEntity(), DAMPER)) DAMPED.put(target, now + DAMPER_TICKS);
        if (src.getEntity() instanceof ServerPlayer p && target.onGround() && ArtefactVerbs.spellHit(src, p, PILLAR)) {
            pillar(level, target.blockPosition(), p);
        }
    }

    /** Whether {@code who} stands in daylight under open sky, by the sun over them (#1689). */
    static boolean sunlit(LivingEntity who) {
        Level level = who.level();
        return LocalSky.dayAt(level, who.blockPosition()) && !Sky.rainingNear(level, who.blockPosition()) && level.canSeeSky(BlockPos.containing(who.getEyePosition()));
    }

    /** A dazzled foe's blows miss; a pack strikes harder together; a warded summon turns a blow back; Sculptor's Lute shares harm. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        LivingEntity target = e.getEntity();
        if (target.level().isClientSide) return;
        if (e.getSource().getEntity() instanceof LivingEntity by && live(DAZZLED, by)) {
            e.setCanceled(true);
            return;
        }
        if (e.getSource().getEntity() instanceof Mob m && ArtefactVerbs.ownerOf(m) instanceof LivingEntity owner && live(PACKS, owner)) {
            e.setAmount(e.getAmount() + packmates(m, owner));
        }
        if (e.getSource().getEntity() instanceof LivingEntity striker && striker != target && turnBack(target, striker, e.getAmount())) {
            e.setCanceled(true);
            return;
        }
        if (!sharing && target instanceof Mob m && ArtefactVerbs.ownerOf(m) instanceof Player owner
                && ArtefactVerbs.using(owner, SHARED_STONE) && owner.distanceToSqr(m) <= SHARE_RANGE * SHARE_RANGE) {
            share(e, m, owner);
        }
    }

    /** How many other summons of {@code owner}'s stand within {@link #PACK_RANGE} of {@code m}, at most {@link #PACK_MOST}. */
    static int packmates(Mob m, LivingEntity owner) {
        int n = m.level().getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(PACK_RANGE),
                x -> x != m && x.isAlive() && ArtefactVerbs.ownerOf(x) == owner).size();
        return Math.min(PACK_MOST, n);
    }

    /** Sculptor's Lute: the harm to {@code m} is split evenly among {@code owner}'s summons near them. */
    private static void share(LivingIncomingDamageEvent e, Mob m, Player owner) {
        List<Mob> all = ArtefactVerbs.summons(owner, SHARE_RANGE);
        all.remove(m);
        if (all.isEmpty()) return;
        float each = e.getAmount() / (all.size() + 1);
        e.setAmount(each);
        sharing = true;
        try {
            for (Mob other : all) {
                other.invulnerableTime = 0;
                other.hurt(e.getSource(), each);
            }
        } finally {
            sharing = false;
        }
    }

    /** Damper Crossbow: nothing a damped foe launches leaves it. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (!e.loadedFromDisk() && !e.getLevel().isClientSide() && e.getEntity() instanceof Projectile pr
                && pr.getOwner() instanceof LivingEntity owner && live(DAMPED, owner)) {
            e.setCanceled(true);
        }
    }

    /** Frostmaw Staff lays an ice field; Mask-Song Staff heals the weakest ally. */
    private static void onStopUsing(LivingEntityUseItemEvent.Stop e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ServerLevel level = (ServerLevel) p.level();
        if (ArtefactVerbs.has(e.getItem(), ICE_FIELD)) {
            FIELDS.add(new Field(level, p.position(), level.getGameTime() + FIELD_TICKS));
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.POWDER_SNOW_PLACE, SoundSource.PLAYERS, 1.0F, 1.2F);
        }
        if (ArtefactVerbs.has(e.getItem(), MASK_SONG)) maskSong(p);
    }

    /** Mask-Song Staff: heals the ally with the least health (by share) near {@code p}, themself too; who it healed. */
    static LivingEntity maskSong(Player p) {
        List<LivingEntity> allies = new ArrayList<>(p.level().getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(MASK_RANGE),
                LivingEntity::isAlive));
        allies.addAll(ArtefactVerbs.summons(p, MASK_RANGE));
        LivingEntity worst = null;
        for (LivingEntity a : allies) {
            if (worst == null || a.getHealth() / a.getMaxHealth() < worst.getHealth() / worst.getMaxHealth()) worst = a;
        }
        if (worst == null) return null;
        worst.heal(MASK_HEAL);
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.HEART, worst.getX(), worst.getY(1.1), worst.getZ(), 3, 0.3, 0.2, 0.3, 0);
        return worst;
    }

    /** Ice fields speed players on them. */
    private static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        long now = p.level().getGameTime();
        for (Field f : FIELDS) {
            if (f.level() == p.level() && f.until() > now && p.position().subtract(f.at()).multiply(1, 0, 1).length() <= FIELD_RANGE
                    && Math.abs(p.getY() - f.at().y) < 3) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 15, FIELD_SPEED, false, false));
                break;
            }
        }
    }

    /** Ice fields show and melt. */
    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (now % 10 == 0 && !FIELDS.isEmpty()) {
            Iterator<Field> it = FIELDS.iterator();
            while (it.hasNext()) {
                Field f = it.next();
                if (f.level() != level) continue;
                if (f.until() <= now) it.remove();
                else level.sendParticles(ParticleTypes.SNOWFLAKE, f.at().x, f.at().y + 0.1, f.at().z, 12, FIELD_RANGE / 2, 0.05, FIELD_RANGE / 2, 0);
            }
        }
    }

    /** A spun mob can't turn back on who spun it. */
    private static void onTarget(LivingChangeTargetEvent e) {
        LivingEntity next = e.getNewAboutToBeSetTarget();
        if (next != null && e.getEntity() instanceof Mob m && !m.level().isClientSide && spun(m, next)) e.setCanceled(true);
    }
}
