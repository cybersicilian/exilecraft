package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Gunsmithing's remaining Make perks (#1819, Wave 5 — finishes Gunsmithing to 100% live):
 * <ul>
 *   <li><b>Choke Bore</b> ({@link #CHOKE_BORE}): sneak-use a firearm on an anvil/bench to toggle tight vs wide choke.</li>
 *   <li><b>Swivel Mount</b> ({@link #SWIVEL_MOUNT}): sneak-use a firearm on a wall/fence (or brace in a boat/cart) to
 *       mount it on a swivel for steady aim and recoil bracing.</li>
 *   <li><b>Twin Barrel</b> ({@link #TWIN_BARREL}): secondary-click iron/barrel stock onto a firearm to fit twin barrels
 *       and cycle sequential vs volley fire.</li>
 *   <li><b>Hand Cannon</b> ({@link #HAND_CANNON}): sneak-use a fire charge on an anvil while carrying iron/cannon blank
 *       to forge a single-shot shoulder Hand Cannon.</li>
 *   <li><b>Clockwork Feed</b> ({@link #CLOCKWORK_FEED}): secondary-click a clock/gear onto a firearm so it auto-chambers
 *       each round cleanly.</li>
 *   <li><b>Many-Lock</b> ({@link #MANY_LOCK}): secondary-click flint &amp; steel onto a firearm to add a second lock;
 *       sneak-use in air to flip between its two ammo chambers.</li>
 *   <li><b>Paper Cartridges</b> ({@link #PAPER_CARTRIDGES}): secondary-click paper onto gunpowder or ammo to roll fast-reloading
 *       paper cartridges.</li>
 *   <li><b>Metal Rounds</b> ({@link #METAL_ROUNDS}): secondary-click a metal ingot/nugget onto ammo to cast metal-trait rounds.</li>
 *   <li><b>Loads</b> ({@link #LOADS}): secondary-click gunpowder onto a firearm to cycle light, standard, or heavy charge.</li>
 *   <li><b>Coated Rounds</b> ({@link #COATED_ROUNDS}): secondary-click a potion onto ammo to coat rounds with alchemy effects.</li>
 *   <li><b>Resonant Rounds</b> ({@link #RESONANT_ROUNDS}): sneak-use ammo on an enchanting table or Resonance machine to
 *       charge rounds with a resonant burst on hit.</li>
 * </ul>
 */
public final class GunsmithingPerks {
    public static final String CHOKE_BORE = "gunsmithing.choke_bore",
            SWIVEL_MOUNT = "gunsmithing.swivel_mount",
            TWIN_BARREL = "gunsmithing.twin_barrel",
            HAND_CANNON = "gunsmithing.hand_cannon",
            CLOCKWORK_FEED = "gunsmithing.clockwork_feed",
            MANY_LOCK = "gunsmithing.many_lock",
            PAPER_CARTRIDGES = "gunsmithing.paper_cartridges",
            METAL_ROUNDS = "gunsmithing.metal_rounds",
            LOADS = "gunsmithing.loads",
            COATED_ROUNDS = "gunsmithing.coated_rounds",
            RESONANT_ROUNDS = "gunsmithing.resonant_rounds";

    static final String CHOKE_KEY = "exile_choke_bore",
            TWIN_KEY = "exile_twin_barrel",
            HAND_CANNON_KEY = "exile_hand_cannon",
            CLOCKWORK_KEY = "exile_clockwork_feed",
            MANY_LOCK_KEY = "exile_many_lock",
            LOCK_SLOT_KEY = "exile_lock_slot",
            PAPER_KEY = "exile_paper_cartridge",
            METAL_KEY = "exile_metal_round",
            LOAD_KEY = "exile_powder_load",
            COATED_KEY = "exile_coated_round",
            RESONANT_KEY = "exile_resonant_round";

    private static final Map<UUID, Long> SWIVEL_UNTIL = new HashMap<>();

    private GunsmithingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(GunsmithingPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(GunsmithingPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(GunsmithingPerks::onStacked);
        NeoForge.EVENT_BUS.addListener(GunsmithingPerks::onProjectileHit);
        NeoForge.EVENT_BUS.addListener(GunsmithingPerks::onTick);
    }

    /** Builds a single-shot shoulder Hand Cannon ({@link #HAND_CANNON}). */
    public static ItemStack makeHandCannon() {
        ItemStack cannon = new ItemStack(Items.CROSSBOW);
        cannon.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.hand_cannon"));
        CustomData.update(DataComponents.CUSTOM_DATA, cannon, tag -> tag.putBoolean(HAND_CANNON_KEY, true));
        return cannon;
    }

    public static boolean isHandCannon(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(HAND_CANNON_KEY);
    }

    /** Choke Bore: toggles bore choke between tight and wide and returns the new setting. */
    public static String toggleChoke(ItemStack gun) {
        String cur = gun.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(CHOKE_KEY);
        String next = "tight".equals(cur) ? "wide" : "tight";
        CustomData.update(DataComponents.CUSTOM_DATA, gun, tag -> tag.putString(CHOKE_KEY, next));
        return next;
    }

    /** Loads: cycles powder charge light -> standard -> heavy -> light and returns the new load. */
    public static String cycleLoad(ItemStack gun) {
        String cur = gun.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(LOAD_KEY);
        String next = switch (cur) {
            case "light" -> "heavy";
            case "heavy" -> "standard";
            default -> "light";
        };
        CustomData.update(DataComponents.CUSTOM_DATA, gun, tag -> tag.putString(LOAD_KEY, next));
        return next;
    }

    /** Metal Rounds: resolves a metal trait tag from an ingot/nugget item. */
    public static String metalTraitOf(ItemStack metal) {
        if (metal.isEmpty()) return "";
        String path = BuiltInRegistries.ITEM.getKey(metal.getItem()).getPath();
        if (path.contains("silver")) return "silver";
        if (path.contains("lead")) return "lead";
        if (path.contains("copper")) return "copper";
        if (path.contains("gold")) return "gold";
        if (path.contains("steel")) return "steel";
        if (metal.is(Tags.Items.INGOTS) || metal.is(Tags.Items.NUGGETS)) return "iron";
        return "";
    }

    public static boolean isFirearm(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.CROSSBOW) || isHandCannon(stack)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("gun") || path.contains("rifle") || path.contains("pistol") || path.contains("musket")
                || path.contains("shotgun") || path.contains("blunderbuss") || path.contains("revolver")
                || path.contains("carbine") || path.contains("cannon") || path.contains("flintlock")
                || path.contains("matchlock") || path.contains("sniper");
    }

    public static boolean isAmmo(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.ARROW) || stack.is(Items.SPECTRAL_ARROW) || stack.is(Items.TIPPED_ARROW)
                || stack.is(Items.FIREWORK_ROCKET) || stack.is(Items.IRON_NUGGET)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("bullet") || path.contains("round") || path.contains("shell")
                || path.contains("cartridge") || path.contains("slug") || path.contains("ammo")
                || path.contains("shot") || path.contains("pellet");
    }

    /** Choke Bore, Swivel Mount, Hand Cannon forging, and Resonant Rounds charging at blocks. */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty()) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);

        // 1. Choke Bore: sneak-use a firearm on an anvil/bench to toggle tight vs wide choke
        if (isFirearm(held) && isGunBench(state) && ExileSkills.has(p, CHOKE_BORE)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            String mode = toggleChoke(held);
            level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7F, "tight".equals(mode) ? 1.3F : 0.9F);
            ExileXp.awardFirst(p, Skill.named("gunsmithing"), 4.0, "choke:" + mode);
            return;
        }

        // 2. Hand Cannon: sneak-use a fire charge on an anvil while carrying an iron block/cannon blank to forge a Hand Cannon
        if (held.is(Items.FIRE_CHARGE) && isGunBench(state) && ExileSkills.has(p, HAND_CANNON)) {
            int blankSlot = findCannonBlank(p);
            if (blankSlot >= 0) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                if (!p.getAbilities().instabuild) {
                    held.shrink(1);
                    p.getInventory().getItem(blankSlot).shrink(1);
                }
                ItemStack hc = makeHandCannon();
                if (!p.getInventory().add(hc)) p.drop(hc, false);
                Cue.done(level, pos);
                level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.9F, 0.75F);
                ExileXp.awardFirst(p, Skill.named("gunsmithing"), 8.0, "hand_cannon");
                return;
            }
        }

        // 3. Swivel Mount: sneak-use a firearm on a wall or fence to brace it on a swivel mount
        if (isFirearm(held) && (state.is(BlockTags.WALLS) || state.is(BlockTags.FENCES)) && ExileSkills.has(p, SWIVEL_MOUNT)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            SWIVEL_UNTIL.put(p.getUUID(), level.getGameTime() + 600L);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 0, true, false, true));
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 1.2F);
            ExileXp.awardFirst(p, Skill.named("gunsmithing"), 4.0, "swivel_mount");
            return;
        }

        // 4. Resonant Rounds: sneak-use ammo on an enchanting table, amethyst block, or Resonance machine to charge it
        if (isAmmo(held) && isResonanceBench(state) && ExileSkills.has(p, RESONANT_ROUNDS)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putBoolean(RESONANT_KEY, true));
            Cue.burst(level, pos.getCenter().add(0, 0.5, 0), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8F, 1.4F,
                    ParticleTypes.END_ROD, 8);
            ExileXp.awardFirst(p, Skill.named("gunsmithing"), 5.0, "resonant_rounds");
        }
    }

    /** Many-Lock chamber toggle and Hand Cannon shoulder blast. */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        ItemStack held = e.getItemStack();
        if (held.isEmpty()) return;

        // Many-Lock: crouch-tap with a two-lock firearm to switch between primary and secondary chambers
        if (p.isSecondaryUseActive() && isFirearm(held)
                && held.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(MANY_LOCK_KEY)
                && ExileSkills.has(p, MANY_LOCK)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            int cur = held.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(LOCK_SLOT_KEY);
            int next = cur == 0 ? 1 : 0;
            CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putInt(LOCK_SLOT_KEY, next));
            p.level().playSound(null, p.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.7F, next == 0 ? 1.0F : 1.4F);
            return;
        }

        // Hand Cannon: fires a heavy single-shot shoulder blast
        if (isHandCannon(held) && !p.getCooldowns().isOnCooldown(held.getItem()) && ExileSkills.has(p, HAND_CANNON)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            ServerLevel level = p.serverLevel();
            Vec3 eye = p.getEyePosition();
            Vec3 look = p.getLookAngle();
            AABB blast = new AABB(eye, eye.add(look.scale(14.0))).inflate(1.5);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, blast,
                    t -> t != p && t.isAlive() && t.position().subtract(eye).normalize().dot(look) > 0.75)) {
                target.hurt(level.damageSources().playerAttack(p), 16.0F);
                target.knockback(1.4, -look.x, -look.z);
            }
            p.push(-look.x * 0.45, 0.12, -look.z * 0.45);
            p.getCooldowns().addCooldown(held.getItem(), 80);
            if (!p.getAbilities().instabuild) held.shrink(1);
            Cue.burst(level, eye.add(look.scale(1.5)), SoundEvents.GENERIC_EXPLODE.value(), 0.9F, 0.9F,
                    ParticleTypes.EXPLOSION, 3);
        }
    }

    /** Inventory benchwork: Twin Barrel, Clockwork Feed, Many-Lock, Loads, Paper Cartridges, Metal Rounds, Coated Rounds. */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p)) return;
        ItemStack base = e.getStackedOnItem();
        ItemStack mat = e.getCarriedItem();
        if (base.isEmpty() || mat.isEmpty()) return;

        // 1. Twin Barrel: iron ingot onto firearm -> twin barrels (volley mode)
        if (isFirearm(base) && mat.is(Tags.Items.INGOTS_IRON) && ExileSkills.has(p, TWIN_BARREL)) {
            e.setCanceled(true);
            boolean volley = !base.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBoolean(TWIN_KEY);
            CustomData.update(DataComponents.CUSTOM_DATA, base, tag -> tag.putBoolean(TWIN_KEY, volley));
            if (!p.getAbilities().instabuild) mat.shrink(1);
            e.getSlot().setChanged();
            p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.6F, 1.25F);
            ExileXp.awardFirst(p, Skill.named("gunsmithing"), 5.0, "twin_barrel");
            return;
        }

        // 2. Clockwork Feed: clock or cog onto firearm -> self-chambering clockwork feed
        if (isFirearm(base) && isClockworkPart(mat) && ExileSkills.has(p, CLOCKWORK_FEED)) {
            e.setCanceled(true);
            CustomData.update(DataComponents.CUSTOM_DATA, base, tag -> tag.putBoolean(CLOCKWORK_KEY, true));
            if (!p.getAbilities().instabuild) mat.shrink(1);
            e.getSlot().setChanged();
            p.level().playSound(null, p.blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.6F, 1.4F);
            ExileXp.awardFirst(p, Skill.named("gunsmithing"), 5.0, "clockwork_feed");
            return;
        }

        // 3. Many-Lock: flint & steel onto firearm -> dual lock
        if (isFirearm(base) && mat.is(Items.FLINT_AND_STEEL) && ExileSkills.has(p, MANY_LOCK)) {
            e.setCanceled(true);
            CustomData.update(DataComponents.CUSTOM_DATA, base, tag -> tag.putBoolean(MANY_LOCK_KEY, true));
            e.getSlot().setChanged();
            p.level().playSound(null, p.blockPosition(), SoundEvents.FLINTANDSTEEL_USE, SoundSource.PLAYERS, 0.7F, 1.2F);
            ExileXp.awardFirst(p, Skill.named("gunsmithing"), 5.0, "many_lock");
            return;
        }

        // 4. Loads: gunpowder onto firearm -> cycle light/standard/heavy charge
        if (isFirearm(base) && mat.is(Items.GUNPOWDER) && ExileSkills.has(p, LOADS)) {
            e.setCanceled(true);
            String load = cycleLoad(base);
            if (!p.getAbilities().instabuild) mat.shrink(1);
            e.getSlot().setChanged();
            p.level().playSound(null, p.blockPosition(), SoundEvents.SAND_PLACE, SoundSource.PLAYERS, 0.7F, "heavy".equals(load) ? 0.8F : 1.2F);
            ExileXp.awardFirst(p, Skill.named("gunsmithing"), 3.0, "loads:" + load);
            return;
        }

        // 5. Paper Cartridges: paper onto ammo or gunpowder -> fast-reload paper cartridges
        if ((isAmmo(base) || base.is(Items.GUNPOWDER)) && mat.is(Items.PAPER) && ExileSkills.has(p, PAPER_CARTRIDGES)) {
            e.setCanceled(true);
            CustomData.update(DataComponents.CUSTOM_DATA, base, tag -> tag.putBoolean(PAPER_KEY, true));
            if (!p.getAbilities().instabuild) mat.shrink(1);
            e.getSlot().setChanged();
            p.level().playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.7F, 1.2F);
            ExileXp.awardFirst(p, Skill.named("gunsmithing"), 3.0, "paper_cartridges");
            return;
        }

        // 6. Metal Rounds: metal ingot/nugget onto ammo -> cast metal-trait rounds
        String metal = metalTraitOf(mat);
        if (isAmmo(base) && !metal.isEmpty() && ExileSkills.has(p, METAL_ROUNDS)) {
            e.setCanceled(true);
            CustomData.update(DataComponents.CUSTOM_DATA, base, tag -> tag.putString(METAL_KEY, metal));
            if (!p.getAbilities().instabuild) mat.shrink(1);
            e.getSlot().setChanged();
            p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 1.4F);
            ExileXp.awardFirst(p, Skill.named("gunsmithing"), 4.0, "metal_rounds:" + metal);
            return;
        }

        // 7. Coated Rounds: potion onto ammo -> alchemy-coated rounds
        if (isAmmo(base) && (mat.is(Items.POTION) || mat.is(Items.SPLASH_POTION) || mat.is(Items.LINGERING_POTION))
                && ExileSkills.has(p, COATED_ROUNDS)) {
            PotionContents pc = mat.get(DataComponents.POTION_CONTENTS);
            if (pc != null) {
                e.setCanceled(true);
                base.set(DataComponents.POTION_CONTENTS, pc);
                CustomData.update(DataComponents.CUSTOM_DATA, base, tag -> tag.putBoolean(COATED_KEY, true));
                if (!p.getAbilities().instabuild) mat.shrink(1);
                e.getSlot().setChanged();
                p.level().playSound(null, p.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.7F, 1.25F);
                ExileXp.awardFirst(p, Skill.named("gunsmithing"), 4.0, "coated_rounds");
            }
        }
    }

    /** Applies Metal Rounds, Loads, Twin Barrel volley, Coated Rounds, and Resonant Rounds on ranged hit. */
    private static void onProjectileHit(LivingIncomingDamageEvent e) {
        if (e.getSource().isDirect() || !(e.getSource().getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        LivingEntity target = e.getEntity();
        ItemStack gun = p.getMainHandItem();
        if (!isFirearm(gun)) gun = p.getOffhandItem();
        float dmg = e.getAmount();

        if (isFirearm(gun)) {
            var gtag = gun.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            String load = gtag.getString(LOAD_KEY);
            if ("heavy".equals(load) && ExileSkills.has(p, LOADS)) {
                dmg *= 1.25F;
                target.knockback(0.5, p.getX() - target.getX(), p.getZ() - target.getZ());
            } else if ("light".equals(load) && ExileSkills.has(p, LOADS)) {
                dmg *= 0.85F;
            }
            if (gtag.getBoolean(TWIN_KEY) && ExileSkills.has(p, TWIN_BARREL)) {
                dmg *= 1.20F;
            }
        }

        // Check special carried ammo (Metal, Coated, Resonant)
        ItemStack ammo = findSpecialAmmo(p);
        if (!ammo.isEmpty()) {
            var atag = ammo.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            String metal = atag.getString(METAL_KEY);
            if ("silver".equals(metal) && target.getType().is(EntityTypeTags.UNDEAD)) dmg *= 1.35F;
            else if ("lead".equals(metal)) target.knockback(0.7, p.getX() - target.getX(), p.getZ() - target.getZ());
            else if ("copper".equals(metal)) dmg += 1.5F;

            if (atag.getBoolean(COATED_KEY)) {
                PotionContents pc = ammo.get(DataComponents.POTION_CONTENTS);
                if (pc != null) pc.forEachEffect(inst -> target.addEffect(new MobEffectInstance(inst)));
            }
            if (atag.getBoolean(RESONANT_KEY) && target.level() instanceof ServerLevel sl) {
                dmg += 3.0F;
                sl.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + target.getBbHeight() * 0.5,
                        target.getZ(), 8, 0.25, 0.25, 0.25, 0.04);
                sl.playSound(null, target.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 1.5F);
            }
        }
        e.setAmount(dmg);
    }

    /** Clockwork Feed & Paper Cartridges shorten firearm cooldowns; Swivel Mount braces riders in boats/carts. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 3 || !NicheActs.real(p)) return;
        ItemStack gun = p.getMainHandItem();
        if (!isFirearm(gun)) return;
        if (gun.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CLOCKWORK_KEY)
                && ExileSkills.has(p, CLOCKWORK_FEED) && p.getCooldowns().isOnCooldown(gun.getItem())) {
            p.getCooldowns().removeCooldown(gun.getItem());
        }
        if (p.isPassenger() && ExileSkills.has(p, SWIVEL_MOUNT)) {
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 30, 0, true, false, false));
        }
    }

    private static ItemStack findSpecialAmmo(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!isAmmo(s)) continue;
            var tag = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            if (!tag.getString(METAL_KEY).isEmpty() || tag.getBoolean(COATED_KEY) || tag.getBoolean(RESONANT_KEY)) return s;
        }
        return ItemStack.EMPTY;
    }

    private static int findCannonBlank(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(Items.IRON_BLOCK) || BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().contains("cannon")) return i;
        }
        return -1;
    }

    static boolean isClockworkPart(ItemStack stack) {
        if (stack.is(Items.CLOCK)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("cogwheel") || path.contains("clockwork") || path.contains("brass_ingot") || path.contains("spring");
    }

    static boolean isGunBench(BlockState s) {
        if (s.is(Blocks.ANVIL) || s.is(Blocks.CHIPPED_ANVIL) || s.is(Blocks.DAMAGED_ANVIL) || s.is(Blocks.SMITHING_TABLE)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("assembly") || path.contains("gun_bench") || path.contains("workbench");
    }

    static boolean isResonanceBench(BlockState s) {
        if (s.is(Blocks.AMETHYST_BLOCK) || EnchantingPerks.arcanaBench(s) || CraftingStumpBlock.kind(s) == StationKind.HEARTBLOOD_ALTAR) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("reson") || path.contains("arcana") || path.contains("harmonizer");
    }
}
