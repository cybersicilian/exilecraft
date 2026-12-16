package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.world.weather.Sky;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Super &amp; Fight Completion Wave 1 (#2421): 19 perks finishing ALL 5 remaining Super perks (Super 52/52 = 100%)
 * and 6 Fight trees to 100% live (Archery, Throwing, Warding, Gunnery, Sentinel, Channeling).
 */
public final class SuperAndFightWaveOnePerks {
    // Super (5 -> 100% of Super live)
    public static final String OFF_THE_BENCH = "artisan.off_the_bench",
            OFFCUTS = "artisan.offcuts",
            LEFT_TO_SET = "artisan.left_to_set",
            TAILINGS = "industrialist.tailings",
            FINE_PRINT = "magic.fine_print";

    // Fight Wave 1 (14 -> finishes Archery, Throwing, Warding, Gunnery, Sentinel, Channeling)
    public static final String TRIPWIRE = "archery.tripwire",
            STORM_OF_BLADES = "throwing.storm_of_blades",
            TRIAGE = "warding.triage",
            WINDAGE = "gunnery.windage",
            SPIN_UP = "gunnery.spin_up",
            SHIELD_UP = "sentinel.shield_up",
            HEAVY_FRAME = "sentinel.heavy_frame",
            IRON_GRIP = "sentinel.iron_grip",
            OVERTONE = "channeling.overtone",
            SPELL_FUSION = "channeling.spell_fusion",
            BEAM = "channeling.beam",
            PLATED_CASTING = "channeling.plated_casting",
            STORM_WITHIN = "channeling.storm_within",
            PALM = "channeling.palm";

    static final String PALMED_KEY = "exile_palmed_charge", FINE_PRINT_KEY = "exile_fine_print_read";
    private static final Map<UUID, Long> LAST_OFFCUT = new HashMap<>();
    private static final Map<UUID, Long> SPIN_UP_UNTIL = new HashMap<>();
    private static final Map<UUID, Integer> SPIN_UP_STACKS = new HashMap<>();
    private static final Map<Long, Long> LEFT_PIECES = new HashMap<>();
    private static final Set<Long> RIGGED_TRIPWIRES = new HashSet<>();

    private SuperAndFightWaveOnePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(SuperAndFightWaveOnePerks::onCraft);
        NeoForge.EVENT_BUS.addListener(SuperAndFightWaveOnePerks::onDrops);
        NeoForge.EVENT_BUS.addListener(SuperAndFightWaveOnePerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(SuperAndFightWaveOnePerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(SuperAndFightWaveOnePerks::onDamage);
        NeoForge.EVENT_BUS.addListener(SuperAndFightWaveOnePerks::onTick);
    }

    /** Magic Fine Print: reads and stamps a brew, scroll, or enchanted item's hidden catch. */
    public static boolean readFinePrint(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.ENCHANTED_BOOK)
                || stack.isEnchanted() || ArcanaCraftPerks.isScroll(stack)) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(FINE_PRINT_KEY, true));
            return true;
        }
        return false;
    }

    public static boolean isFinePrintRead(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(FINE_PRINT_KEY);
    }

    public static boolean isFocusTool(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.BLAZE_ROD) || stack.is(Items.BREEZE_ROD) || stack.is(Items.AMETHYST_SHARD)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("wand") || path.contains("staff") || path.contains("spell_book") || path.contains("focus");
    }

    public static boolean isHeavyWeapon(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(ItemTags.AXES)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("hammer") || path.contains("sledge") || path.contains("cleaver") || path.contains("broad");
    }

    /** Artisan Off the Bench (watching townsperson bids coin) & Offcuts (crafting leaves usable scrap). */
    private static void onCraft(PlayerEvent.ItemCraftedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        ItemStack crafted = e.getCrafting();
        if (crafted.isEmpty()) return;

        if (ExileSkills.has(p, OFF_THE_BENCH)) {
            var watchers = level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(12.0), LivingEntity::isAlive);
            if (!watchers.isEmpty()) {
                ItemStack bid = new ItemStack(Items.GOLD_NUGGET, 2);
                if (!p.getInventory().add(bid)) p.drop(bid, false);
                Cue.burst(level, watchers.get(0).position().add(0, 1.5, 0), SoundEvents.EXPERIENCE_ORB_PICKUP,
                        0.6F, 1.3F, ParticleTypes.HAPPY_VILLAGER, 4);
            }
        }

        if (ExileSkills.has(p, OFFCUTS)) {
            long now = level.getGameTime();
            if (now - LAST_OFFCUT.getOrDefault(p.getUUID(), 0L) >= 60L) {
                LAST_OFFCUT.put(p.getUUID(), now);
                ItemStack scrap = crafted.isDamageableItem() ? new ItemStack(Items.IRON_NUGGET) : new ItemStack(Items.STICK);
                if (!p.getInventory().add(scrap)) p.drop(scrap, false);
            }
        }
    }

    /** Industrialist Tailings: mining ore, stone, or felling logs leaves trace mineral dust. */
    private static void onDrops(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, TAILINGS)) return;
        BlockState s = e.getState();
        if (!s.is(Tags.Blocks.ORES) && !s.is(BlockTags.LOGS) && !s.is(BlockTags.BASE_STONE_OVERWORLD)) return;
        ServerLevel level = e.getLevel();
        if (level.random.nextFloat() < 0.20F) {
            BlockPos pos = e.getPos();
            ItemStack dust = s.is(BlockTags.LOGS) ? new ItemStack(Items.BONE_MEAL) : new ItemStack(Items.IRON_NUGGET);
            e.getDrops().add(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, dust));
        }
    }

    /** Artisan Left to Set and Archery Tripwire block interactions. */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        // 1. Left to Set: leave a damaged/half-done item at a crafting table or anvil; revisit after 200 ticks to finish it
        if ((state.is(Blocks.CRAFTING_TABLE) || state.is(Blocks.ANVIL)) && ExileSkills.has(p, LEFT_TO_SET)) {
            long key = pos.asLong();
            long now = level.getGameTime();
            Long setAt = LEFT_PIECES.get(key);
            if (setAt == null && held.isDamageableItem() && held.isDamaged()) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                LEFT_PIECES.put(key, now);
                held.setDamageValue(Math.max(0, held.getDamageValue() - held.getMaxDamage() / 4));
                Cue.done(level, pos);
                return;
            } else if (setAt != null && now - setAt >= 200L && held.isDamageableItem()) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                LEFT_PIECES.remove(key);
                held.setDamageValue(0);
                Cue.done(level, pos);
                return;
            }
        }

        // 2. Archery Tripwire: sneak-use string on a tripwire hook to arm a live snare trap
        if (held.is(Items.STRING) && state.is(Blocks.TRIPWIRE_HOOK) && ExileSkills.has(p, TRIPWIRE)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            RIGGED_TRIPWIRES.add(pos.asLong());
            if (!p.getAbilities().instabuild) held.shrink(1);
            level.playSound(null, pos, SoundEvents.TRIPWIRE_ATTACH, SoundSource.BLOCKS, 0.8F, 1.2F);
            ExileXp.awardFirst(p, Skill.ARCHERY, 4.0, "tripwire:" + pos.asLong());
        }
    }

    /** Fine Print, Storm of Blades, Channeling Beam, and Channeling Palm item interactions. */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ItemStack held = e.getItemStack();
        ServerLevel level = p.serverLevel();

        // 1. Magic Fine Print: read brew/scroll/enchanted item's catch
        if (ExileSkills.has(p, FINE_PRINT) && !isFinePrintRead(held) && readFinePrint(held)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            Cue.burst(level, p.getEyePosition(), SoundEvents.BOOK_PAGE_TURN, 0.7F, 1.3F, ParticleTypes.ENCHANT, 6);
            return;
        }

        // 2. Throwing Storm of Blades: fan volley hitting every hostile in a 10-block cone ahead
        if ((held.is(HuntingPerks.KNIVES) || held.is(ItemTags.SWORDS))
                && !p.getCooldowns().isOnCooldown(held.getItem()) && ExileSkills.has(p, STORM_OF_BLADES)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            Vec3 eye = p.getEyePosition();
            Vec3 look = p.getLookAngle();
            int hit = 0;
            for (Monster m : level.getEntitiesOfClass(Monster.class, new AABB(eye, eye.add(look.scale(10.0))).inflate(3.0),
                    t -> t.isAlive() && t.position().subtract(eye).normalize().dot(look) > 0.5)) {
                m.hurt(level.damageSources().playerAttack(p), 8.0F);
                hit++;
            }
            p.getCooldowns().addCooldown(held.getItem(), 200);
            Cue.burst(level, eye.add(look.scale(1.5)), SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, 1.3F, ParticleTypes.SWEEP_ATTACK, Math.max(2, hit));
            return;
        }

        // 3. Channeling Beam & Palm on focus tools
        if (isFocusTool(held)) {
            if (ExileSkills.has(p, BEAM) && !p.getCooldowns().isOnCooldown(held.getItem())) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                Vec3 eye = p.getEyePosition();
                Vec3 look = p.getLookAngle();
                for (Monster m : level.getEntitiesOfClass(Monster.class, new AABB(eye, eye.add(look.scale(18.0))).inflate(1.2),
                        t -> t.isAlive() && t.position().subtract(eye).normalize().dot(look) > 0.9)) {
                    m.hurt(level.damageSources().magic(), 9.0F);
                }
                p.getCooldowns().addCooldown(held.getItem(), 80);
                Cue.burst(level, eye.add(look.scale(3.0)), SoundEvents.BEACON_ACTIVATE, 0.7F, 1.5F, ParticleTypes.END_ROD, 12);
                return;
            }
            if (ExileSkills.has(p, PALM)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putBoolean(PALMED_KEY, true));
                level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 1.5F);
            }
        }
    }

    /** Combat hooks: Shield Up, Iron Grip, Windage, Spin-Up, Overtone, Spell Fusion, Storm Within, and Palm. */
    private static void onDamage(LivingIncomingDamageEvent e) {
        // Defender: Sentinel Shield Up
        if (e.getEntity() instanceof ServerPlayer defender && NicheActs.real(defender) && ExileSkills.has(defender, SHIELD_UP)) {
            boolean hasShield = defender.getOffhandItem().getItem() instanceof ShieldItem
                    || defender.getMainHandItem().getItem() instanceof ShieldItem;
            if (hasShield && (defender.isSprinting() || !defender.onGround())) {
                e.setAmount(e.getAmount() * 0.70F);
                defender.level().playSound(null, defender.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.7F, 1.15F);
            }
        }

        if (!(e.getSource().getEntity() instanceof ServerPlayer attacker) || !NicheActs.real(attacker)) return;
        LivingEntity target = e.getEntity();
        float dmg = e.getAmount();
        ItemStack main = attacker.getMainHandItem();
        ItemStack off = attacker.getOffhandItem();

        // Sentinel Iron Grip: two-handed weapon + shield
        if (e.getSource().isDirect() && isHeavyWeapon(main) && off.getItem() instanceof ShieldItem
                && ExileSkills.has(attacker, IRON_GRIP)) {
            dmg *= 1.15F;
        }

        // Gunnery Windage & Spin-Up
        if (!e.getSource().isDirect()) {
            if (ExileSkills.has(attacker, WINDAGE) && (Sky.rainingNear(attacker.level(), attacker.blockPosition()) || attacker.getY() > 90)) {
                dmg *= 1.15F;
            }
            if (ExileSkills.has(attacker, SPIN_UP)) {
                long now = attacker.level().getGameTime();
                int stacks = now <= SPIN_UP_UNTIL.getOrDefault(attacker.getUUID(), 0L)
                        ? Math.min(5, SPIN_UP_STACKS.getOrDefault(attacker.getUUID(), 0) + 1) : 1;
                SPIN_UP_STACKS.put(attacker.getUUID(), stacks);
                SPIN_UP_UNTIL.put(attacker.getUUID(), now + 100L);
                dmg *= 1.0F + 0.05F * stacks;
            }
        }

        // Channeling Overtone, Spell Fusion, Storm Within, Palm
        boolean magicHit = e.getSource().is(DamageTypes.MAGIC) || e.getSource().is(DamageTypes.INDIRECT_MAGIC) || isFocusTool(main);
        if (magicHit) {
            if (ExileSkills.has(attacker, OVERTONE)) {
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 0));
            }
            if (ExileSkills.has(attacker, SPELL_FUSION) && (isFocusTool(off) || ArcanaCraftPerks.isCrystal(off))) {
                dmg *= 1.30F;
            }
            if (ExileSkills.has(attacker, STORM_WITHIN) && (attacker.isSprinting() || !attacker.onGround())) {
                dmg += 4.0F;
                if (target.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + 1.0, target.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
                }
            }
            if (ExileSkills.has(attacker, PALM) && main.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(PALMED_KEY)) {
                dmg *= 1.50F;
                CustomData.update(DataComponents.CUSTOM_DATA, main, tag -> tag.remove(PALMED_KEY));
            }
        }
        e.setAmount(dmg);
    }

    /** Warding Triage, Sentinel Heavy Frame, Channeling Plated Casting, and Archery Tripwire trigger. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 17 || !p.isAlive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();

        if (ExileSkills.has(p, TRIAGE)) {
            for (ServerPlayer ally : level.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(24.0),
                    a -> a != p && a.isAlive() && a.getHealth() < a.getMaxHealth())) {
                ally.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, true, false, false));
            }
        }

        int armorPieces = 0;
        for (ItemStack slot : p.getArmorSlots()) if (!slot.isEmpty()) armorPieces++;
        if (armorPieces >= 3 && p.isSprinting() && ExileSkills.has(p, HEAVY_FRAME)) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 0, true, false, false));
        }
        if (armorPieces >= 3 && isFocusTool(p.getMainHandItem()) && ExileSkills.has(p, PLATED_CASTING)) {
            if (p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 60, 0, true, false, false));
        }

        // Tripwire snare activation
        if (!RIGGED_TRIPWIRES.isEmpty() && ExileSkills.has(p, TRIPWIRE)) {
            BlockPos here = p.blockPosition();
            for (Long key : Set.copyOf(RIGGED_TRIPWIRES)) {
                BlockPos tp = BlockPos.of(key);
                if (tp.distSqr(here) > 1024 || !level.isLoaded(tp)) continue;
                var foes = level.getEntitiesOfClass(Monster.class, new AABB(tp).inflate(2.5), LivingEntity::isAlive);
                if (!foes.isEmpty()) {
                    RIGGED_TRIPWIRES.remove(key);
                    for (Monster m : foes) {
                        m.hurt(level.damageSources().playerAttack(p), 8.0F);
                        m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2));
                    }
                    level.playSound(null, tp, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.BLOCKS, 0.9F, 1.0F);
                }
            }
        }
    }
}
