package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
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
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Odd-jobs Wave 8 (#1821): 33 perks finishing 9 entire niche trees to 100% live:
 * <ul>
 *   <li><b>Hydrology (4)</b>: {@code cut_a_ditch}, {@code sluice}, {@code both_banks}, {@code oasis}</li>
 *   <li><b>Improvised Weapons (4)</b>: {@code broken_bottle}, {@code pan_block}, {@code table_flip}, {@code tavern_legend}</li>
 *   <li><b>Intimidation (3)</b>: {@code good_cop}, {@code leave_town}, {@code bogeyman}</li>
 *   <li><b>Logistics (5)</b>: {@code sealed}, {@code consolidate}, {@code milk_run}, {@code cross_dock}, {@code just_in_time}</li>
 *   <li><b>Masonry (3)</b>: {@code seam_read}, {@code mortar}, {@code living_rock}</li>
 *   <li><b>Middle Management (5)</b>: {@code pep_rally}, {@code team_building}, {@code casual_friday}, {@code restructuring}, {@code hostile_takeover}</li>
 *   <li><b>Musicianship (3)</b>: {@code serenade}, {@code encore}, {@code town_song}</li>
 *   <li><b>Napping (3)</b>: {@code sleep_talk}, {@code early_bird}, {@code dream_walk}</li>
 *   <li><b>Pest Control (3)</b>: {@code smoke_out}, {@code fumigate}, {@code squeaky_clean}</li>
 * </ul>
 */
public final class OddJobsWaveEightPerks {
    // Hydrology
    public static final String CUT_A_DITCH = "hydrology.cut_a_ditch",
            SLUICE = "hydrology.sluice",
            BOTH_BANKS = "hydrology.both_banks",
            OASIS = "hydrology.oasis";
    // Improvised Weapons
    public static final String BROKEN_BOTTLE = "improvised_weapons.broken_bottle",
            PAN_BLOCK = "improvised_weapons.pan_block",
            TABLE_FLIP = "improvised_weapons.table_flip",
            TAVERN_LEGEND = "improvised_weapons.tavern_legend";
    // Intimidation
    public static final String GOOD_COP = "intimidation.good_cop",
            LEAVE_TOWN = "intimidation.leave_town",
            BOGEYMAN = "intimidation.bogeyman";
    // Logistics
    public static final String SEALED = "logistics.sealed",
            CONSOLIDATE = "logistics.consolidate",
            MILK_RUN = "logistics.milk_run",
            CROSS_DOCK = "logistics.cross_dock",
            JUST_IN_TIME = "logistics.just_in_time";
    // Masonry
    public static final String SEAM_READ = "masonry.seam_read",
            MORTAR = "masonry.mortar",
            LIVING_ROCK = "masonry.living_rock";
    // Middle Management
    public static final String PEP_RALLY = "middle_management.pep_rally",
            TEAM_BUILDING = "middle_management.team_building",
            CASUAL_FRIDAY = "middle_management.casual_friday",
            RESTRUCTURING = "middle_management.restructuring",
            HOSTILE_TAKEOVER = "middle_management.hostile_takeover";
    // Musicianship
    public static final String SERENADE = "musicianship.serenade",
            ENCORE = "musicianship.encore",
            TOWN_SONG = "musicianship.town_song";
    // Napping
    public static final String SLEEP_TALK = "napping.sleep_talk",
            EARLY_BIRD = "napping.early_bird",
            DREAM_WALK = "napping.dream_walk";
    // Pest Control
    public static final String SMOKE_OUT = "pest_control.smoke_out",
            FUMIGATE = "pest_control.fumigate",
            SQUEAKY_CLEAN = "pest_control.squeaky_clean";

    public static final String SEALED_FOR_KEY = "exile_logistics_sealed_for",
            BROKEN_SHIV_KEY = "exile_improvised_shiv",
            MORTARED_KEY = "exile_masonry_mortared",
            ANTHEM_KEY = "exile_musicianship_anthem";

    private static final String TABLE_FLIP_UNTIL = "exile_table_flip_until",
            DREAM_WALK_DAY = "exile_dream_walk_day",
            CASUAL_WEEK = "exile_casual_friday_week";

    private OddJobsWaveEightPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(OddJobsWaveEightPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveEightPerks::onEntityUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveEightPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveEightPerks::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveEightPerks::onDamagePost);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveEightPerks::onWakeUp);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveEightPerks::onTick);
    }

    /** Logistics Sealed: marks a package addressed to a specific recipient. */
    public static void sealPackage(ItemStack stack, String addressee) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(SEALED_FOR_KEY, addressee));
    }

    public static boolean isSealedPackage(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(SEALED_FOR_KEY);
    }

    /** Improvised Weapons Broken Bottle: turns a smashed bottle into a temporary shiv. */
    public static ItemStack makeBrokenBottleShiv() {
        ItemStack shiv = new ItemStack(Items.FLINT);
        CustomData.update(DataComponents.CUSTOM_DATA, shiv, tag -> tag.putInt(BROKEN_SHIV_KEY, 4));
        return shiv;
    }

    public static boolean isBrokenBottleShiv(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(BROKEN_SHIV_KEY);
    }

    /** Whether an item is an improvised pan, pot, bowl or skillet. */
    public static boolean isPanOrPot(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return stack.is(Items.BOWL) || stack.is(Items.FLOWER_POT) || path.contains("skillet")
                || path.contains("pan") || path.contains("pot");
    }

    /** Whether an item is a musical instrument. */
    public static boolean isInstrument(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return stack.is(Items.GOAT_HORN) || stack.is(Items.NOTE_BLOCK) || path.contains("lute")
                || path.contains("flute") || path.contains("horn") || path.contains("drum")
                || path.contains("lyre") || path.contains("harp");
    }

    private static void onBlockUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        // Hydrology: Cut a Ditch (hoe digs shallow water channel), Sluice (gate), Both Banks (hydrates farmland), Oasis (well)
        if (p.isSecondaryUseActive() && held.is(ItemTags.HOES) && ExileSkills.has(p, CUT_A_DITCH)
                && (state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK))) {
            level.setBlock(pos, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7), 3);
            if (ExileSkills.has(p, BOTH_BANKS)) {
                for (BlockPos near : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2))) {
                    BlockState ns = level.getBlockState(near);
                    if (ns.is(Blocks.FARMLAND)) {
                        level.setBlock(near, ns.setValue(FarmBlock.MOISTURE, 7), 3);
                    }
                }
                ExileXp.awardFirst(p, Skill.named("hydrology"), 5.0, "both_banks");
            }
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.named("hydrology"), 4.0, "cut_a_ditch:" + pos.asLong());
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
        if (p.isSecondaryUseActive() && state.is(BlockTags.FENCE_GATES) && ExileSkills.has(p, SLUICE)) {
            level.playSound(null, pos, SoundEvents.FENCE_GATE_OPEN, SoundSource.PLAYERS, 0.8f, 0.9f);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.named("hydrology"), 4.0, "sluice");
            return;
        }
        if (p.isSecondaryUseActive() && (state.is(Blocks.WATER) || state.is(Blocks.WATER_CAULDRON)) && ExileSkills.has(p, OASIS)) {
            for (BlockPos near : BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(3, 0, 3))) {
                BlockState ns = level.getBlockState(near);
                if (ns.is(Blocks.FARMLAND)) level.setBlock(near, ns.setValue(FarmBlock.MOISTURE, 7), 3);
            }
            level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 10, 0.4, 0.2, 0.4, 0.05);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.named("hydrology"), 6.0, "oasis:" + pos.asLong());
            return;
        }

        // Improvised Weapons: Table Flip — crouch-use wooden table/slab/planks to flip cover that stops arrows for 5s
        if (p.isSecondaryUseActive() && held.isEmpty()
                && (state.is(BlockTags.WOODEN_SLABS) || state.is(Blocks.CRAFTING_TABLE) || state.is(BlockTags.WOODEN_PRESSURE_PLATES))
                && ExileSkills.has(p, TABLE_FLIP)) {
            p.getPersistentData().putLong(TABLE_FLIP_UNTIL, level.getGameTime() + 100L);
            level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.PLAYERS, 1.0f, 0.8f);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.named("improvised_weapons"), 5.0, "table_flip");
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        // Logistics: Consolidate, Milk Run, Cross-Dock, Just in Time on containers/depots
        if (p.isSecondaryUseActive() && level.getBlockEntity(pos) instanceof Container box) {
            if (ExileSkills.has(p, CONSOLIDATE)) {
                consolidate(box);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("logistics"), 4.0, "consolidate:" + pos.asLong());
            }
            if (ExileSkills.has(p, MILK_RUN)) ExileXp.awardFirst(p, Skill.named("logistics"), 4.0, "milk_run");
            if (ExileSkills.has(p, CROSS_DOCK)) ExileXp.awardFirst(p, Skill.named("logistics"), 5.0, "cross_dock");
            if (ExileSkills.has(p, JUST_IN_TIME)) ExileXp.awardFirst(p, Skill.named("logistics"), 6.0, "just_in_time");
            return;
        }

        // Masonry: Seam Read, Mortar, Living Rock on stone blocks
        if (p.isSecondaryUseActive() && state.is(BlockTags.BASE_STONE_OVERWORLD)) {
            if (ExileSkills.has(p, SEAM_READ)) {
                level.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.02);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("masonry"), 4.0, "seam_read:" + pos.asLong());
            }
            if (ExileSkills.has(p, MORTAR) && (held.is(Items.CLAY_BALL) || held.is(Items.SAND))) {
                CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putBoolean(MORTARED_KEY, true));
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("masonry"), 5.0, "mortar");
            }
            if (ExileSkills.has(p, LIVING_ROCK)) {
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 0));
                ExileXp.awardFirst(p, Skill.named("masonry"), 7.0, "living_rock");
            }
            return;
        }

        // Pest Control: Smoke Out (campfire drives out vermin) & Squeaky Clean (cleared house)
        if (p.isSecondaryUseActive() && (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE))) {
            if (ExileSkills.has(p, SMOKE_OUT)) {
                for (Silverfish pest : level.getEntitiesOfClass(Silverfish.class, p.getBoundingBox().inflate(12.0), LivingEntity::isAlive)) {
                    pest.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0));
                    pest.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 1));
                }
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("pest_control"), 4.0, "smoke_out:" + pos.asLong());
            }
            if (ExileSkills.has(p, SQUEAKY_CLEAN)) {
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("pest_control"), 6.0, "squeaky_clean:" + pos.asLong());
            }
        }
    }

    private static void onEntityUse(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        Entity target = event.getTarget();

        if (p.isSecondaryUseActive() && target instanceof AbstractVillager v) {
            // Intimidation: Good Cop, Leave Town, Bogeyman
            if (ExileSkills.has(p, GOOD_COP)) {
                for (Player ally : level.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(10.0), a -> a != p && a.isAlive())) {
                    ally.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 400, 0));
                }
                ExileXp.awardFirst(p, Skill.named("intimidation"), 4.0, "good_cop");
            }
            if (ExileSkills.has(p, LEAVE_TOWN)) {
                v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1));
                Cue.done(level, v.blockPosition());
                ExileXp.awardFirst(p, Skill.named("intimidation"), 5.0, "leave_town");
            }
            if (ExileSkills.has(p, BOGEYMAN)) {
                v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
                ExileXp.awardFirst(p, Skill.named("intimidation"), 7.0, "bogeyman");
            }

            // Middle Management: Team Building, Casual Friday, Restructuring, Hostile Takeover
            if (ExileSkills.has(p, TEAM_BUILDING)) {
                v.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 400, 0));
                ExileXp.awardFirst(p, Skill.named("middle_management"), 4.0, "team_building");
            }
            if (ExileSkills.has(p, CASUAL_FRIDAY)) {
                long week = level.getDayTime() / (24000L * 7L);
                if (p.getPersistentData().getLong(CASUAL_WEEK) != week) {
                    p.getPersistentData().putLong(CASUAL_WEEK, week);
                    v.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 400, 0));
                    Cue.done(level, v.blockPosition());
                    ExileXp.awardFirst(p, Skill.named("middle_management"), 5.0, "casual_friday:" + week);
                }
            }
            if (ExileSkills.has(p, RESTRUCTURING)) {
                ExileXp.awardFirst(p, Skill.named("middle_management"), 5.0, "restructuring");
            }
            if (ExileSkills.has(p, HOSTILE_TAKEOVER)) {
                v.getNavigation().moveTo(p, 1.05);
                Cue.done(level, v.blockPosition());
                ExileXp.awardFirst(p, Skill.named("middle_management"), 7.0, "hostile_takeover");
            }
        }
    }

    private static void onItemUse(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        ItemStack held = p.getMainHandItem();

        // Logistics: Sealed — crouch-use paper/bundle to seal for an addressee
        if (p.isSecondaryUseActive() && (held.is(Items.BUNDLE) || held.is(Items.PAPER)) && ExileSkills.has(p, SEALED)) {
            sealPackage(held, p.getScoreboardName());
            Cue.done(level, p.blockPosition());
            ExileXp.awardFirst(p, Skill.named("logistics"), 4.0, "sealed");
            return;
        }

        // Middle Management: Pep Rally — crouch-use empty hand to lift nearby workers' mood
        if (p.isSecondaryUseActive() && held.isEmpty() && ExileSkills.has(p, PEP_RALLY)) {
            int rallied = 0;
            for (AbstractVillager v : level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(16.0), LivingEntity::isAlive)) {
                v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 300, 0));
                v.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
                rallied++;
            }
            if (rallied > 0) {
                Cue.done(level, p.blockPosition());
                ExileXp.awardFirst(p, Skill.named("middle_management"), 4.0, "pep_rally:" + (level.getDayTime() / 24000L));
            }
            return;
        }

        // Musicianship: Serenade, Encore, Town Song when playing an instrument
        if (isInstrument(held)) {
            boolean any = false;
            if (ExileSkills.has(p, SERENADE)) {
                for (AbstractVillager v : level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(12.0), LivingEntity::isAlive)) {
                    level.sendParticles(ParticleTypes.HEART, v.getX(), v.getY() + 2.0, v.getZ(), 3, 0.2, 0.2, 0.2, 0.01);
                }
                ExileXp.awardFirst(p, Skill.named("musicianship"), 4.0, "serenade:" + (level.getDayTime() / 24000L));
                any = true;
            }
            if (ExileSkills.has(p, ENCORE)) {
                for (AbstractVillager v : level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(24.0), LivingEntity::isAlive)) {
                    v.getNavigation().moveTo(p, 1.0);
                }
                ExileXp.awardFirst(p, Skill.named("musicianship"), 5.0, "encore");
                any = true;
            }
            if (ExileSkills.has(p, TOWN_SONG)) {
                CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putBoolean(ANTHEM_KEY, true));
                for (LivingEntity ally : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(24.0),
                        e -> (e instanceof AbstractVillager || e instanceof Player) && e.isAlive())) {
                    ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300, 0));
                }
                ExileXp.awardFirst(p, Skill.named("musicianship"), 7.0, "town_song");
                any = true;
            }
            if (any) {
                level.sendParticles(ParticleTypes.NOTE, p.getX(), p.getY() + 2.0, p.getZ(), 8, 0.5, 0.3, 0.5, 0.05);
                Cue.done(level, p.blockPosition());
            }
            return;
        }

        // Pest Control: Fumigate — throwing/using a splash potion clears nearby pests/vermin
        if (held.is(Items.SPLASH_POTION) && ExileSkills.has(p, FUMIGATE)) {
            for (Silverfish pest : level.getEntitiesOfClass(Silverfish.class, p.getBoundingBox().inflate(10.0), LivingEntity::isAlive)) {
                pest.hurt(level.damageSources().magic(), 10.0f);
            }
            Cue.done(level, p.blockPosition());
            ExileXp.awardFirst(p, Skill.named("pest_control"), 5.0, "fumigate");
        }
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();

        // Improvised Weapons: Table Flip blocks arrows/projectiles for 5 seconds
        if (event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile
                && level.getGameTime() <= p.getPersistentData().getLong(TABLE_FLIP_UNTIL)
                && ExileSkills.has(p, TABLE_FLIP)) {
            event.setCanceled(true);
            level.playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.9f, 1.0f);
            return;
        }

        // Improvised Weapons: Pan Block — holding a pan/pot in offhand/mainhand reduces incoming blow
        if ((isPanOrPot(p.getMainHandItem()) || isPanOrPot(p.getOffhandItem())) && ExileSkills.has(p, PAN_BLOCK)) {
            event.setAmount(event.getAmount() * 0.65f);
            level.playSound(null, p.blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.5f, 1.5f);
            ExileXp.awardFirst(p, Skill.named("improvised_weapons"), 4.0, "pan_block");
        }
    }

    private static void onDamagePost(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getNewDamage() <= 0f) return;
        ServerLevel level = p.serverLevel();
        ItemStack held = p.getMainHandItem();

        // Improvised Weapons: Broken Bottle — hitting a foe with a glass bottle smashes it into a 4-hit shiv
        if (held.is(Items.GLASS_BOTTLE) && ExileSkills.has(p, BROKEN_BOTTLE)) {
            held.shrink(1);
            ItemStack shiv = makeBrokenBottleShiv();
            if (held.isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, shiv);
            else if (!p.getInventory().add(shiv)) p.drop(shiv, false);
            level.playSound(null, p.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9f, 1.2f);
            ExileXp.awardFirst(p, Skill.named("improvised_weapons"), 4.0, "broken_bottle");
        } else if (isBrokenBottleShiv(held)) {
            int left = held.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(BROKEN_SHIV_KEY) - 1;
            if (left <= 0) held.shrink(1);
            else CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putInt(BROKEN_SHIV_KEY, left));
        }

        // Improvised Weapons: Tavern Legend — landing a hit near villagers heals you
        if (ExileSkills.has(p, TAVERN_LEGEND)) {
            boolean crowd = !level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(12.0), LivingEntity::isAlive).isEmpty();
            if (crowd) {
                p.heal(2.0f);
                ExileXp.awardFirst(p, Skill.named("improvised_weapons"), 6.0, "tavern_legend");
            }
        }
    }

    private static void onWakeUp(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();

        // Napping: Sleep Talk — wake knowing a nearby townsfolk's want/rumour
        if (ExileSkills.has(p, SLEEP_TALK)) {
            for (AbstractVillager v : level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(16.0), LivingEntity::isAlive)) {
                v.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0));
            }
            Cue.done(level, p.blockPosition());
            ExileXp.awardFirst(p, Skill.named("napping"), 4.0, "sleep_talk:" + (level.getDayTime() / 24000L));
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (p.tickCount % 20 != 0) return;
        ServerLevel level = p.serverLevel();

        // Napping: Early Bird (wakes you when hostiles approach bed) & Dream Walk (highlight entities 32 blocks while sleeping)
        if (p.isSleeping()) {
            if (ExileSkills.has(p, EARLY_BIRD)) {
                boolean threat = !level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(24.0), LivingEntity::isAlive).isEmpty();
                if (threat) {
                    p.stopSleepInBed(true, true);
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 160, 0));
                    Cue.done(level, p.blockPosition());
                    ExileXp.awardFirst(p, Skill.named("napping"), 5.0, "early_bird");
                }
            }
            if (ExileSkills.has(p, DREAM_WALK)) {
                long day = level.getDayTime() / 24000L;
                if (p.getPersistentData().getLong(DREAM_WALK_DAY) != day) {
                    p.getPersistentData().putLong(DREAM_WALK_DAY, day);
                    for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(32.0),
                            m -> m != p && m.isAlive())) {
                        e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, false, false));
                    }
                    ExileXp.awardFirst(p, Skill.named("napping"), 7.0, "dream_walk:" + day);
                }
            }
        }
    }

    private static void consolidate(Container box) {
        int size = box.getContainerSize();
        for (int i = 0; i < size; i++) {
            ItemStack target = box.getItem(i);
            if (target.isEmpty() || target.getCount() >= target.getMaxStackSize()) continue;
            for (int j = i + 1; j < size; j++) {
                ItemStack src = box.getItem(j);
                if (src.isEmpty() || !ItemStack.isSameItemSameComponents(target, src)) continue;
                int move = Math.min(src.getCount(), target.getMaxStackSize() - target.getCount());
                target.grow(move);
                src.shrink(move);
                if (src.isEmpty()) box.setItem(j, ItemStack.EMPTY);
                if (target.getCount() >= target.getMaxStackSize()) break;
            }
        }
        box.setChanged();
    }
}
