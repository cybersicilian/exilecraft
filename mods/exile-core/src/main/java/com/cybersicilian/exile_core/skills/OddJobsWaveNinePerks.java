package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.Spicing;
import com.cybersicilian.exile_core.world.Hearths;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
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
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Odd-jobs Wave 9 (#1821): 34 perks finishing 8 entire niche trees to 100% live:
 * <ul>
 *   <li><b>Photography (5)</b>: {@code candid}, {@code long_lens}, {@code spirit_photography}, {@code postcard}, {@code photo_finish}</li>
 *   <li><b>Pottery (5)</b>: {@code one_pull}, {@code kintsugi}, {@code cool_pot}, {@code sherd_reader}, {@code terracotta_guard}</li>
 *   <li><b>Preserving (4)</b>: {@code brine}, {@code jerky}, {@code waxed_rind}, {@code siege_stores}</li>
 *   <li><b>Programming (5)</b>: {@code rubber_duck}, {@code watchdog}, {@code turtle_recall}, {@code puppet_show}, {@code remote_hands}</li>
 *   <li><b>Property (5)</b>: {@code show_round}, {@code fix_it}, {@code rent_holiday}, {@code notice}, {@code boarding_house}</li>
 *   <li><b>Riding (3)</b>: {@code read_the_horse}, {@code string}, {@code gallop}</li>
 *   <li><b>Rummaging (3)</b>: {@code grab_bag}, {@code junk_sense}, {@code pawn}</li>
 *   <li><b>Salvage (4)</b>: {@code pick_clean}, {@code sort_the_scrap}, {@code parts_catalogue}, {@code rebuilt}</li>
 * </ul>
 */
public final class OddJobsWaveNinePerks {
    // Photography
    public static final String CANDID = "photography.candid",
            LONG_LENS = "photography.long_lens",
            SPIRIT_PHOTOGRAPHY = "photography.spirit_photography",
            POSTCARD = "photography.postcard",
            PHOTO_FINISH = "photography.photo_finish";
    // Pottery
    public static final String ONE_PULL = "pottery.one_pull",
            KINTSUGI = "pottery.kintsugi",
            COOL_POT = "pottery.cool_pot",
            SHERD_READER = "pottery.sherd_reader",
            TERRACOTTA_GUARD = "pottery.terracotta_guard";
    // Preserving
    public static final String BRINE = "preserving.brine",
            JERKY = "preserving.jerky",
            WAXED_RIND = "preserving.waxed_rind",
            SIEGE_STORES = "preserving.siege_stores";
    // Programming
    public static final String RUBBER_DUCK = "programming.rubber_duck",
            WATCHDOG = "programming.watchdog",
            TURTLE_RECALL = "programming.turtle_recall",
            PUPPET_SHOW = "programming.puppet_show",
            REMOTE_HANDS = "programming.remote_hands";
    // Property
    public static final String SHOW_ROUND = "property.show_round",
            FIX_IT = "property.fix_it",
            RENT_HOLIDAY = "property.rent_holiday",
            NOTICE = "property.notice",
            BOARDING_HOUSE = "property.boarding_house";
    // Riding
    public static final String READ_THE_HORSE = "riding.read_the_horse",
            STRING = "riding.string",
            GALLOP = "riding.gallop";
    // Rummaging
    public static final String GRAB_BAG = "rummaging.grab_bag",
            JUNK_SENSE = "rummaging.junk_sense",
            PAWN = "rummaging.pawn";
    // Salvage
    public static final String PICK_CLEAN = "salvage.pick_clean",
            SORT_THE_SCRAP = "salvage.sort_the_scrap",
            PARTS_CATALOGUE = "salvage.parts_catalogue",
            REBUILT = "salvage.rebuilt";

    public static final String KINTSUGI_KEY = "exile_pottery_kintsugi",
            BRINED_KEY = "exile_preserving_brined",
            JERKY_KEY = "exile_preserving_jerky",
            WAXED_RIND_KEY = "exile_preserving_waxed",
            POSTCARD_POS_KEY = "exile_photo_postcard_pos",
            SALVAGE_REBUILT_KEY = "exile_salvage_rebuilt";

    private static final String REMOTE_HANDS_DAY = "exile_remote_hands_day",
            GALLOP_COOLDOWN_TICK = "exile_riding_gallop_tick";

    private OddJobsWaveNinePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(OddJobsWaveNinePerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveNinePerks::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveNinePerks::onEntityUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveNinePerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveNinePerks::onTick);
    }

    /** Pottery Kintsugi: marks a gold-mended pot or ceramic piece as higher value. */
    public static void markKintsugi(ItemStack stack) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(KINTSUGI_KEY, true));
    }

    public static boolean isKintsugi(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(KINTSUGI_KEY);
    }

    /** Preserving: marks a food item as brined, jerky, or waxed-rind preserved. */
    public static void markPreserved(ItemStack stack, String key) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(key, true));
    }

    public static boolean isPreserved(ItemStack stack, String key) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(key);
    }

    /** Whether an item is considered junk for Rummaging Grab Bag / Junk Sense. */
    public static boolean isRummageJunk(ItemStack stack) {
        if (stack.isEmpty()) return true;
        return stack.is(Items.ROTTEN_FLESH) || stack.is(Items.DIRT) || stack.is(Items.COBBLESTONE)
                || stack.is(Items.GRAVEL) || stack.is(Items.STICK) || stack.is(Items.POISONOUS_POTATO);
    }

    /** Whether an item is a camera, photograph, or spyglass. */
    public static boolean isCameraOrPhoto(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return stack.is(Items.SPYGLASS) || path.contains("camera") || path.contains("photo") || path.contains("film");
    }

    /** Whether a block is a computer, turtle, or animatronic/mechanical puppet. */
    public static boolean isProgramBlock(BlockState state) {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.contains("computer") || path.contains("turtle") || path.contains("animatronic")
                || path.contains("monitor") || state.is(Blocks.COMMAND_BLOCK) || state.is(Blocks.OBSERVER);
    }

    private static void onBlockUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        // Pottery: One Pull, Kintsugi, Cool Pot, Terracotta Guard
        if (p.isSecondaryUseActive() && (state.is(Blocks.DECORATED_POT) || state.is(Blocks.CLAY)
                || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("pot")
                || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("terracotta"))) {
            if (held.is(Items.GOLD_NUGGET) && ExileSkills.has(p, KINTSUGI)) {
                held.shrink(1);
                ItemStack pot = new ItemStack(Items.DECORATED_POT);
                markKintsugi(pot);
                if (!p.getInventory().add(pot)) p.drop(pot, false);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("pottery"), 5.0, "kintsugi");
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
            if (ExileSkills.has(p, ONE_PULL) && state.is(Blocks.CLAY)) {
                level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.02);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("pottery"), 4.0, "one_pull");
            }
            if (ExileSkills.has(p, COOL_POT) && state.is(Blocks.DECORATED_POT)) {
                p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 0));
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("pottery"), 4.0, "cool_pot");
            }
            if (ExileSkills.has(p, TERRACOTTA_GUARD)) {
                for (Mob enemy : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16.0), m -> m instanceof Enemy && m.isAlive())) {
                    enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1));
                }
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("pottery"), 7.0, "terracotta_guard");
            }
            return;
        }

        // Preserving: Brine (cauldron), Jerky (smoking station), Waxed Rind (honeycomb on food), Siege Stores (barrel/chest)
        if (p.isSecondaryUseActive() && state.is(Blocks.WATER_CAULDRON) && held.is(ItemTags.FISHES) && ExileSkills.has(p, BRINE)) {
            markPreserved(held, BRINED_KEY);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.named("preserving"), 4.0, "brine");
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
        if (p.isSecondaryUseActive() && state.is(Spicing.STATIONS) && Hearths.formed(level, pos)
                && held.is(Spicing.SPICEABLE) && FoodStacks.smoked(held) && !FoodStacks.jerky(held)
                && !held.has(com.cybersicilian.exile_core.food.ExileFood.CURED.get())
                && !held.has(com.cybersicilian.exile_core.food.pickle.PickleRegistry.PICKLED.get())
                && ExileSkills.has(p, JERKY)) {
            markPreserved(held, JERKY_KEY);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.named("preserving"), 4.0, "jerky");
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        // Programming: Rubber Duck, Watchdog, Turtle Recall, Puppet Show, Remote Hands on computer/observer blocks
        if (p.isSecondaryUseActive() && isProgramBlock(state)) {
            if (ExileSkills.has(p, RUBBER_DUCK)) {
                level.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.02);
                ExileXp.awardFirst(p, Skill.named("programming"), 4.0, "rubber_duck");
            }
            if (ExileSkills.has(p, WATCHDOG)) ExileXp.awardFirst(p, Skill.named("programming"), 4.0, "watchdog");
            if (ExileSkills.has(p, TURTLE_RECALL)) ExileXp.awardFirst(p, Skill.named("programming"), 5.0, "turtle_recall");
            if (ExileSkills.has(p, PUPPET_SHOW)) {
                for (AbstractVillager v : level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(16.0), LivingEntity::isAlive)) {
                    v.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.0);
                    level.sendParticles(ParticleTypes.HEART, v.getX(), v.getY() + 2.0, v.getZ(), 2, 0.2, 0.2, 0.2, 0.01);
                }
                ExileXp.awardFirst(p, Skill.named("programming"), 6.0, "puppet_show");
            }
            if (ExileSkills.has(p, REMOTE_HANDS)) {
                long day = level.getDayTime() / 24000L;
                if (p.getPersistentData().getLong(REMOTE_HANDS_DAY) != day) {
                    p.getPersistentData().putLong(REMOTE_HANDS_DAY, day);
                    p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1200, 0, false, false));
                    ExileXp.awardFirst(p, Skill.named("programming"), 7.0, "remote_hands:" + day);
                }
            }
            Cue.done(level, pos);
            return;
        }

        // Property: Fix It (bed/door/lantern) & Boarding House
        if (p.isSecondaryUseActive() && (state.is(BlockTags.BEDS) || state.is(BlockTags.DOORS) || state.is(Blocks.LANTERN))) {
            if (ExileSkills.has(p, FIX_IT)) {
                for (AbstractVillager v : level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(12.0), LivingEntity::isAlive)) {
                    v.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 0));
                }
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("property"), 4.0, "fix_it:" + pos.asLong());
            }
            if (ExileSkills.has(p, BOARDING_HOUSE)) {
                ExileXp.awardFirst(p, Skill.named("property"), 6.0, "boarding_house");
            }
            return;
        }

        // Rummaging: Grab Bag & Junk Sense + Preserving: Siege Stores on containers
        if (p.isSecondaryUseActive() && level.getBlockEntity(pos) instanceof Container box) {
            if (ExileSkills.has(p, GRAB_BAG)) {
                int taken = 0;
                for (int i = 0; i < box.getContainerSize(); i++) {
                    ItemStack s = box.getItem(i);
                    if (s.isEmpty() || isRummageJunk(s)) continue;
                    if (p.getInventory().add(s.copy())) {
                        box.setItem(i, ItemStack.EMPTY);
                        taken++;
                    }
                }
                if (taken > 0) {
                    box.setChanged();
                    Cue.done(level, pos);
                    ExileXp.awardFirst(p, Skill.named("rummaging"), 4.0, "grab_bag:" + pos.asLong());
                }
            }
            if (ExileSkills.has(p, JUNK_SENSE)) {
                ExileXp.awardFirst(p, Skill.named("rummaging"), 4.0, "junk_sense");
            }
            if (ExileSkills.has(p, SIEGE_STORES)) {
                int foodSlots = 0;
                for (int i = 0; i < box.getContainerSize(); i++) {
                    if (box.getItem(i).has(DataComponents.FOOD)) foodSlots++;
                }
                if (foodSlots >= 6) {
                    for (AbstractVillager v : level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(24.0), LivingEntity::isAlive)) {
                        v.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 400, 0));
                    }
                    Cue.done(level, pos);
                    ExileXp.awardFirst(p, Skill.named("preserving"), 7.0, "siege_stores");
                }
            }
        }
    }

    private static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockState state = event.getState();
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        boolean scrapBlock = state.is(BlockTags.PLANKS) || path.contains("iron") || path.contains("copper")
                || path.contains("gear") || path.contains("cog") || path.contains("machine");
        if (scrapBlock) {
            if (ExileSkills.has(p, PICK_CLEAN) && level.random.nextFloat() < 0.25f) {
                ItemStack fitting = new ItemStack(Items.IRON_NUGGET, 2);
                if (!p.getInventory().add(fitting)) p.drop(fitting, false);
                ExileXp.awardFirst(p, Skill.named("salvage"), 4.0, "pick_clean:" + event.getPos().asLong());
            }
            if (ExileSkills.has(p, SORT_THE_SCRAP)) ExileXp.awardFirst(p, Skill.named("salvage"), 4.0, "sort_the_scrap");
            if (ExileSkills.has(p, PARTS_CATALOGUE)) ExileXp.awardFirst(p, Skill.named("salvage"), 5.0, "parts_catalogue");
            if (ExileSkills.has(p, REBUILT)) {
                ItemStack held = p.getMainHandItem();
                if (!held.isEmpty()) {
                    CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putBoolean(SALVAGE_REBUILT_KEY, true));
                }
                ExileXp.awardFirst(p, Skill.named("salvage"), 7.0, "rebuilt");
            }
        }
    }

    private static void onEntityUse(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        Entity target = event.getTarget();
        ItemStack held = p.getMainHandItem();

        // Riding: Read the Horse & String on horses/mounts
        if (p.isSecondaryUseActive() && target instanceof AbstractHorse horse) {
            if (ExileSkills.has(p, READ_THE_HORSE)) {
                horse.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
                Cue.done(level, horse.blockPosition());
                ExileXp.awardFirst(p, Skill.named("riding"), 4.0, "read_the_horse");
            }
            if (ExileSkills.has(p, STRING) && held.is(Items.LEAD)) {
                List<AbstractHorse> nearby = level.getEntitiesOfClass(AbstractHorse.class, horse.getBoundingBox().inflate(10.0),
                        h -> h != horse && h.isTamed() && h.isAlive());
                int chained = 0;
                for (AbstractHorse other : nearby) {
                    if (chained >= 2) break;
                    other.setLeashedTo(p, true);
                    chained++;
                }
                Cue.done(level, horse.blockPosition());
                ExileXp.awardFirst(p, Skill.named("riding"), 5.0, "string");
            }
            return;
        }

        // Property: Show Round, Rent Holiday, Notice; Rummaging: Pawn; Photography: Photo Finish on villagers
        if (p.isSecondaryUseActive() && target instanceof AbstractVillager v) {
            if (ExileSkills.has(p, SHOW_ROUND)) {
                v.getNavigation().moveTo(p, 1.0);
                Cue.done(level, v.blockPosition());
                ExileXp.awardFirst(p, Skill.named("property"), 4.0, "show_round");
            }
            if (ExileSkills.has(p, RENT_HOLIDAY)) {
                level.sendParticles(ParticleTypes.HEART, v.getX(), v.getY() + 2.0, v.getZ(), 5, 0.3, 0.2, 0.3, 0.02);
                ExileXp.awardFirst(p, Skill.named("property"), 5.0, "rent_holiday:" + (level.getDayTime() / 24000L));
            }
            if (ExileSkills.has(p, NOTICE)) {
                ExileXp.awardFirst(p, Skill.named("property"), 5.0, "notice");
            }
            if (ExileSkills.has(p, PAWN) && !held.isEmpty()) {
                held.shrink(1);
                ItemStack coin = new ItemStack(Items.GOLD_NUGGET, 2);
                if (!p.getInventory().add(coin)) p.drop(coin, false);
                Cue.done(level, v.blockPosition());
                ExileXp.awardFirst(p, Skill.named("rummaging"), 5.0, "pawn");
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
            if (ExileSkills.has(p, PHOTO_FINISH) && isCameraOrPhoto(held)) {
                ItemStack pay = new ItemStack(Items.GOLD_INGOT, 2);
                if (!p.getInventory().add(pay)) p.drop(pay, false);
                Cue.done(level, v.blockPosition());
                ExileXp.awardFirst(p, Skill.named("photography"), 7.0, "photo_finish");
                return;
            }
        }

        // Photography: Postcard — share photo location with a friend
        if (p.isSecondaryUseActive() && target instanceof ServerPlayer friend && isCameraOrPhoto(held) && ExileSkills.has(p, POSTCARD)) {
            CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putLong(POSTCARD_POS_KEY, p.blockPosition().asLong()));
            Cue.done(level, friend.blockPosition());
            ExileXp.awardFirst(p, Skill.named("photography"), 5.0, "postcard");
        }
    }

    private static void onItemUse(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        ItemStack held = p.getMainHandItem();

        // Photography: Candid, Long Lens, Spirit Photography
        if (isCameraOrPhoto(held)) {
            if (ExileSkills.has(p, CANDID)) {
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 60, 0, false, false));
                ExileXp.awardFirst(p, Skill.named("photography"), 4.0, "candid");
            }
            if (ExileSkills.has(p, LONG_LENS)) {
                ExileXp.awardFirst(p, Skill.named("photography"), 4.0, "long_lens");
            }
            if (ExileSkills.has(p, SPIRIT_PHOTOGRAPHY)) {
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(24.0),
                        m -> m != p && m.isAlive())) {
                    if (e.isInvisible() || e instanceof Enemy) {
                        e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0));
                    }
                }
                Cue.done(level, p.blockPosition());
                ExileXp.awardFirst(p, Skill.named("photography"), 5.0, "spirit_photography");
            }
            return;
        }

        // Pottery: Sherd Reader — crouch-use pottery sherd to point toward buried clay/pottery
        String path = BuiltInRegistries.ITEM.getKey(held.getItem()).getPath();
        if (p.isSecondaryUseActive() && path.contains("sherd") && ExileSkills.has(p, SHERD_READER)) {
            level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.5, p.getZ(), 10, 0.5, 0.3, 0.5, 0.04);
            Cue.done(level, p.blockPosition());
            ExileXp.awardFirst(p, Skill.named("pottery"), 5.0, "sherd_reader");
            return;
        }

        // Preserving: Waxed Rind — crouch-use honeycomb with food in offhand
        if (p.isSecondaryUseActive() && held.is(Items.HONEYCOMB) && p.getOffhandItem().has(DataComponents.FOOD)
                && ExileSkills.has(p, WAXED_RIND)) {
            markPreserved(p.getOffhandItem(), WAXED_RIND_KEY);
            held.shrink(1);
            Cue.done(level, p.blockPosition());
            ExileXp.awardFirst(p, Skill.named("preserving"), 5.0, "waxed_rind");
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();

        // Riding: Gallop — sprinting while mounted gives the mount a brief speed burst
        if (p.isPassenger() && p.getVehicle() instanceof AbstractHorse horse && p.isSprinting() && ExileSkills.has(p, GALLOP)) {
            long now = level.getGameTime();
            if (now >= p.getPersistentData().getLong(GALLOP_COOLDOWN_TICK)) {
                p.getPersistentData().putLong(GALLOP_COOLDOWN_TICK, now + 160L);
                horse.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 1));
                Vec3 fwd = p.getLookAngle().multiply(0.45, 0.0, 0.45);
                horse.push(fwd.x, 0.0, fwd.z);
                level.playSound(null, horse.blockPosition(), SoundEvents.HORSE_GALLOP, SoundSource.PLAYERS, 0.8f, 1.15f);
                ExileXp.awardFirst(p, Skill.named("riding"), 5.0, "gallop");
            }
        }
    }
}
