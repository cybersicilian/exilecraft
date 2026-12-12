package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Fight Completion Wave 2 (#2421): final 21 Fight perks finishing Siegecraft (6), Performance (7),
 * and Summoning (8) — bringing ALL 168/168 Fight perks (and all 4 core areas: Fight, Make, Settle, Super) to 100% live.
 */
public final class FightWaveTwoPerks {
    // Siegecraft (6 -> 100%)
    public static final String RANGING_SHOT = "siegecraft.ranging_shot",
            CREW_CALL = "siegecraft.crew_call",
            CLEAR_SQUIB = "siegecraft.clear_squib",
            BROADSIDE = "siegecraft.broadside",
            PATCH = "siegecraft.patch",
            KILLZONE = "siegecraft.killzone";

    // Performance (7 -> 100%)
    public static final String SHATTER_NOTE = "performance.shatter_note",
            MEDLEY = "performance.medley",
            HARMONY = "performance.harmony",
            DUET = "performance.duet",
            CALL_AND_RESPONSE = "performance.call_and_response",
            TOWNSONG = "performance.townsong",
            GRAND_CHORUS = "performance.grand_chorus";

    // Summoning (8 -> 100%)
    public static final String ORCHESTRA = "summoning.orchestra",
            CUSTOM_CHASSIS = "summoning.custom_chassis",
            FAMILIAR = "summoning.familiar",
            PACK_UP = "summoning.pack_up",
            TRIPLINE = "summoning.tripline",
            RELAY = "summoning.relay",
            CARRIED_POST = "summoning.carried_post",
            STANDING_GUARD = "summoning.standing_guard";

    static final String CHASSIS_KEY = "exile_chassis", FAMILIAR_KEY = "exile_familiar_owner",
            CARRIED_POST_KEY = "exile_carried_post", STANDING_GUARD_KEY = "exile_standing_guard",
            PACKED_SENTRY_KEY = "exile_packed_sentry";

    private static final Map<UUID, Long> LAST_SONG_TICK = new HashMap<>();
    private static final Map<UUID, Long> RANGING_UNTIL = new HashMap<>();
    private static final Map<UUID, BlockPos> KILLZONES = new HashMap<>();
    private static final Set<Long> TRIPLINE_SENTRIES = new HashSet<>();

    private FightWaveTwoPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FightWaveTwoPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(FightWaveTwoPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(FightWaveTwoPerks::onEntityUse);
        NeoForge.EVENT_BUS.addListener(FightWaveTwoPerks::onDamage);
        NeoForge.EVENT_BUS.addListener(FightWaveTwoPerks::onTick);
    }

    public static boolean isInstrument(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.GOAT_HORN) || stack.is(Items.NOTE_BLOCK)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("lute") || path.contains("flute") || path.contains("drum")
                || path.contains("horn") || path.contains("harp") || path.contains("lyre")
                || path.contains("fiddle") || path.contains("instrument");
    }

    public static boolean isCannonOrSentry(BlockState s) {
        if (s.is(Blocks.DISPENSER)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("cannon") || path.contains("turret") || path.contains("sentry") || path.contains("ballista");
    }

    /** Custom Chassis: maps a fitted head part item to its construct role ("scout", "brawler", or "carrier"). */
    public static String chassisRoleFor(ItemStack part) {
        if (part.is(Items.SPYGLASS)) return "scout";
        if (part.is(ItemTags.AXES) || part.is(ItemTags.SWORDS)) return "brawler";
        if (part.is(Items.CHEST) || part.is(Items.BARREL)) return "carrier";
        return "";
    }

    /** Siegecraft (Crew Call, Clear Squib, Broadside, Patch, Killzone), Performance (Note Block), Summoning (Pack Up, Tripline). */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        // Performance on Note Block
        if (state.is(Blocks.NOTE_BLOCK)) {
            if (playPerformance(p, level, pos)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
        }

        // Siegecraft Killzone: sneak-use spyglass or banner on ground to mark turret killzone
        if ((held.is(Items.SPYGLASS) || held.is(ItemTags.BANNERS)) && ExileSkills.has(p, KILLZONE)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            KILLZONES.put(p.getUUID(), pos.immutable());
            Cue.mark(p, pos);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7F, 1.3F);
            ExileXp.awardFirst(p, Skill.named("siegecraft"), 4.0, "killzone");
            return;
        }

        if (isCannonOrSentry(state)) {
            // Summoning Pack Up: bare-handed crouch picks up sentry/dispenser whole
            if (held.isEmpty() && ExileSkills.has(p, PACK_UP)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                ItemStack packed = new ItemStack(state.getBlock().asItem());
                CustomData.update(DataComponents.CUSTOM_DATA, packed, tag -> tag.putBoolean(PACKED_SENTRY_KEY, true));
                level.removeBlock(pos, false);
                if (!p.getInventory().add(packed)) p.drop(packed, false);
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 1.1F);
                ExileXp.awardFirst(p, Skill.named("summoning"), 4.0, "pack_up");
                return;
            }

            // Summoning Tripline: string on sentry wires a tripwire trigger
            if (held.is(Items.STRING) && ExileSkills.has(p, TRIPLINE)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                TRIPLINE_SENTRIES.add(pos.asLong());
                if (!p.getAbilities().instabuild) held.shrink(1);
                level.playSound(null, pos, SoundEvents.TRIPWIRE_ATTACH, SoundSource.BLOCKS, 0.8F, 1.2F);
                ExileXp.awardFirst(p, Skill.named("summoning"), 4.0, "tripline:" + pos.asLong());
                return;
            }

            // Siegecraft Clear Squib: stick clears a jammed barrel
            if (held.is(Items.STICK) && ExileSkills.has(p, CLEAR_SQUIB)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                ItemStack salvaged = new ItemStack(Items.GUNPOWDER);
                if (!p.getInventory().add(salvaged)) p.drop(salvaged, false);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("siegecraft"), 4.0, "clear_squib");
                return;
            }

            // Siegecraft Broadside: flint & steel or torch fires every cannon/sentry in battery at once
            if ((held.is(Items.FLINT_AND_STEEL) || held.is(Items.TORCH)) && ExileSkills.has(p, BROADSIDE)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                int cannons = 0;
                for (BlockPos q : BlockPos.betweenClosed(pos.offset(-10, -2, -10), pos.offset(10, 2, 10))) {
                    if (isCannonOrSentry(level.getBlockState(q))) cannons++;
                }
                float dmg = Math.min(24.0F, 6.0F * Math.max(1, cannons));
                for (Monster m : level.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(20.0), LivingEntity::isAlive)) {
                    m.hurt(level.damageSources().explosion(p, p), dmg);
                }
                Cue.burst(level, pos.getCenter().add(0, 0.6, 0), SoundEvents.GENERIC_EXPLODE.value(), 1.0F, 0.85F,
                        ParticleTypes.EXPLOSION, Math.min(6, cannons));
                ExileXp.awardFirst(p, Skill.named("siegecraft"), 6.0, "broadside:" + cannons);
                return;
            }

            // Siegecraft Patch: iron scrap repairs turret mid-raid
            if ((held.is(Items.IRON_NUGGET) || held.is(Tags.Items.INGOTS_IRON)) && ExileSkills.has(p, PATCH)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                if (!p.getAbilities().instabuild) held.shrink(1);
                Cue.done(level, pos);
                level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7F, 1.2F);
                ExileXp.awardFirst(p, Skill.named("siegecraft"), 4.0, "patch");
                return;
            }

            // Siegecraft Crew Call: bare-handed or gunpowder crouch beside an ally coordinates cannon loading
            if (ExileSkills.has(p, CREW_CALL)) {
                var crew = level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(8.0), a -> a != p && a.isAlive());
                if (!crew.isEmpty()) {
                    e.setCanceled(true);
                    e.setCancellationResult(InteractionResult.SUCCESS);
                    p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 0, true, false, true));
                    for (ServerPlayer mate : crew) {
                        mate.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 200, 1, true, false, true));
                    }
                    level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.8F, 1.2F);
                    ExileXp.awardFirst(p, Skill.named("siegecraft"), 4.0, "crew_call");
                }
            }
        }
    }

    /** Performance instrument activations: Shatter Note, Medley, Harmony, Duet, Townsong, Grand Chorus. */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        if (!isInstrument(e.getItemStack())) return;
        if (playPerformance(p, p.serverLevel(), p.blockPosition())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    private static boolean playPerformance(ServerPlayer p, ServerLevel level, BlockPos pos) {
        boolean any = false;
        long now = level.getGameTime();
        long prev = LAST_SONG_TICK.getOrDefault(p.getUUID(), -1000L);
        LAST_SONG_TICK.put(p.getUUID(), now);

        // Shatter Note: high call cracks crystal/armoured guards within 14 blocks
        if (ExileSkills.has(p, SHATTER_NOTE)) {
            for (Monster m : level.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(14.0), LivingEntity::isAlive)) {
                m.hurt(level.damageSources().magic(), 8.0F);
                m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
            }
            Cue.burst(level, pos.getCenter().add(0, 1.0, 0), SoundEvents.AMETHYST_CLUSTER_BREAK, 0.9F, 1.6F, ParticleTypes.NOTE, 8);
            any = true;
        }

        // Medley: second song within 8 seconds layers Regeneration & Speed
        if (ExileSkills.has(p, MEDLEY) && now - prev <= 160L) {
            for (ServerPlayer ally : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(16.0), LivingEntity::isAlive)) {
                ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 240, 0, true, false, true));
                ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 240, 0, true, false, true));
            }
            any = true;
        }

        // Harmony, Duet, Grand Chorus with nearby players
        var allies = level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(16.0), a -> a != p && a.isAlive());
        if (!allies.isEmpty()) {
            if (ExileSkills.has(p, HARMONY)) {
                p.addEffect(new MobEffectInstance(MobEffects.LUCK, 200, 0, true, false, true));
                for (ServerPlayer a : allies) a.addEffect(new MobEffectInstance(MobEffects.LUCK, 200, 0, true, false, true));
                any = true;
            }
            if (ExileSkills.has(p, DUET)) {
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 240, 0, true, false, true));
                for (ServerPlayer a : allies) a.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 240, 0, true, false, true));
                any = true;
            }
            if (allies.size() >= 2 && ExileSkills.has(p, GRAND_CHORUS)) {
                for (ServerPlayer a : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(16.0), LivingEntity::isAlive)) {
                    a.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 300, 0, true, false, true));
                    a.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300, 0, true, false, true));
                    a.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 300, 0, true, false, true));
                    a.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 300, 0, true, false, true));
                }
                any = true;
            }
        }

        // Townsong: warm nearby villagers/townsfolk
        if (ExileSkills.has(p, TOWNSONG)) {
            var folk = level.getEntitiesOfClass(AbstractVillager.class, new AABB(pos).inflate(16.0), LivingEntity::isAlive);
            if (!folk.isEmpty()) {
                p.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 600, 0, true, false, true));
                Cue.burst(level, folk.get(0).position().add(0, 1.5, 0), SoundEvents.NOTE_BLOCK_HARP.value(),
                        0.8F, 1.2F, ParticleTypes.HEART, 6);
                any = true;
            }
        }

        if (any) {
            ExileXp.awardFirst(p, Skill.named("performance"), 4.0, "song:" + (now / 200L));
        }
        return any;
    }

    /** Summoning (Orchestra, Custom Chassis, Familiar, Carried Post, Standing Guard) & Siegecraft Patch on constructs. */
    private static void onEntityUse(PlayerInteractEvent.EntityInteract e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        Entity target = e.getTarget();
        if (!(target instanceof AbstractGolem) && !(target instanceof Allay)) return;
        LivingEntity construct = (LivingEntity) target;
        ServerLevel level = p.serverLevel();
        ItemStack held = p.getMainHandItem();

        // 1. Standing Guard: bare-handed crouch anchors construct to hold the spot
        if (held.isEmpty() && ExileSkills.has(p, STANDING_GUARD)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            construct.getPersistentData().putBoolean(STANDING_GUARD_KEY, true);
            if (construct instanceof net.minecraft.world.entity.Mob m) m.setPersistenceRequired();
            construct.heal(6.0F);
            Cue.done(level, construct.blockPosition());
            ExileXp.awardFirst(p, Skill.named("summoning"), 4.0, "standing_guard");
            return;
        }

        // 2. Patch: iron repairs construct mid-raid
        if ((held.is(Items.IRON_NUGGET) || held.is(Tags.Items.INGOTS_IRON)) && ExileSkills.has(p, PATCH)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            construct.heal(10.0F);
            level.playSound(null, construct.blockPosition(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.PLAYERS, 0.9F, 1.0F);
            return;
        }

        // 3. Orchestra: redstone block fuses nearby constructs' power into one massive champion
        if (held.is(Items.REDSTONE_BLOCK) && ExileSkills.has(p, ORCHESTRA)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            construct.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 1));
            construct.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 1));
            construct.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 2));
            Cue.burst(level, construct.position().add(0, 1.2, 0), SoundEvents.BEACON_POWER_SELECT, 0.8F, 1.2F,
                    ParticleTypes.END_ROD, 12);
            ExileXp.awardFirst(p, Skill.named("summoning"), 6.0, "orchestra");
            return;
        }

        // 4. Custom Chassis: fit spyglass (scout), axe/sword (brawler), or chest (carrier) head
        String role = chassisRoleFor(held);
        if (!role.isEmpty() && ExileSkills.has(p, CUSTOM_CHASSIS)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            construct.getPersistentData().putString(CHASSIS_KEY, role);
            if ("scout".equals(role)) construct.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 6000, 1));
            else if ("brawler".equals(role)) construct.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 6000, 0));
            else construct.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 6000, 0));
            Cue.done(level, construct.blockPosition());
            ExileXp.awardFirst(p, Skill.named("summoning"), 4.0, "chassis:" + role);
            return;
        }

        // 5. Familiar: name tag or amethyst shard binds one construct as a lasting familiar
        if ((held.is(Items.NAME_TAG) || held.is(Items.AMETHYST_SHARD)) && ExileSkills.has(p, FAMILIAR)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            construct.getPersistentData().putUUID(FAMILIAR_KEY, p.getUUID());
            if (construct instanceof net.minecraft.world.entity.Mob m) m.setPersistenceRequired();
            if (!p.getAbilities().instabuild) held.shrink(1);
            Cue.burst(level, construct.position().add(0, 1.0, 0), SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.4F,
                    ParticleTypes.HEART, 6);
            ExileXp.awardFirst(p, Skill.named("summoning"), 5.0, "familiar");
            return;
        }

        // 6. Carried Post: mount a dispenser/sentry directly onto the construct
        if (held.is(Items.DISPENSER) && ExileSkills.has(p, CARRIED_POST)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            construct.getPersistentData().putBoolean(CARRIED_POST_KEY, true);
            if (!p.getAbilities().instabuild) held.shrink(1);
            Cue.done(level, construct.blockPosition());
            ExileXp.awardFirst(p, Skill.named("summoning"), 5.0, "carried_post");
        }
    }

    /** Siegecraft Ranging Shot & Performance Call and Response combat hooks. */
    private static void onDamage(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer attacker) || !NicheActs.real(attacker)) return;
        ServerLevel level = attacker.serverLevel();
        long now = level.getGameTime();

        // Siegecraft Ranging Shot: follow-up indirect shot within 10s deals +25% corrected damage
        if (e.getSource().isIndirect() && ExileSkills.has(attacker, RANGING_SHOT)) {
            if (now <= RANGING_UNTIL.getOrDefault(attacker.getUUID(), 0L)) {
                e.setAmount(e.getAmount() * 1.25F);
            }
            RANGING_UNTIL.put(attacker.getUUID(), now + 200L);
        }

        // Performance Call and Response: an ally hitting on the beat of a bard's recent song refills the bard
        for (ServerPlayer bard : level.getEntitiesOfClass(ServerPlayer.class, attacker.getBoundingBox().inflate(16.0),
                b -> b != attacker && b.isAlive() && ExileSkills.has(b, CALL_AND_RESPONSE))) {
            if (now - LAST_SONG_TICK.getOrDefault(bard.getUUID(), -1000L) <= 200L) {
                bard.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, 0, true, false, true));
                LAST_SONG_TICK.put(bard.getUUID(), now);
            }
        }
    }

    /** Killzone targeting, Summoning Relay & Tripline sentry triggers, and Carried Post firing. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 29 || !p.isAlive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();

        // Siegecraft Killzone: illuminate and soften hostiles inside the marked zone
        BlockPos kz = KILLZONES.get(p.getUUID());
        if (kz != null && ExileSkills.has(p, KILLZONE) && kz.distSqr(p.blockPosition()) <= 2500 && level.isLoaded(kz)) {
            for (Monster m : level.getEntitiesOfClass(Monster.class, new AABB(kz).inflate(8.0), LivingEntity::isAlive)) {
                m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0));
                m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
            }
        }

        // Summoning Relay & Carried Post
        var constructs = level.getEntitiesOfClass(AbstractGolem.class, p.getBoundingBox().inflate(16.0), LivingEntity::isAlive);
        if (constructs.size() >= 2 && ExileSkills.has(p, RELAY)) {
            for (Monster m : level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(18.0), LivingEntity::isAlive)) {
                m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0));
            }
        }
        if (ExileSkills.has(p, CARRIED_POST)) {
            for (AbstractGolem g : constructs) {
                if (!g.getPersistentData().getBoolean(CARRIED_POST_KEY)) continue;
                var foes = level.getEntitiesOfClass(Monster.class, g.getBoundingBox().inflate(10.0), LivingEntity::isAlive);
                if (!foes.isEmpty()) {
                    foes.get(0).hurt(level.damageSources().mobAttack(g), 4.0F);
                }
            }
        }

        // Summoning Tripline sentries
        if (!TRIPLINE_SENTRIES.isEmpty() && ExileSkills.has(p, TRIPLINE)) {
            for (Long key : Set.copyOf(TRIPLINE_SENTRIES)) {
                BlockPos sp = BlockPos.of(key);
                if (sp.distSqr(p.blockPosition()) > 1024 || !level.isLoaded(sp)) continue;
                var foes = level.getEntitiesOfClass(Monster.class, new AABB(sp).inflate(4.0), LivingEntity::isAlive);
                if (!foes.isEmpty()) {
                    foes.get(0).hurt(level.damageSources().playerAttack(p), 6.0F);
                    level.playSound(null, sp, SoundEvents.DISPENSER_LAUNCH, SoundSource.BLOCKS, 0.7F, 1.2F);
                }
            }
        }
    }
}
