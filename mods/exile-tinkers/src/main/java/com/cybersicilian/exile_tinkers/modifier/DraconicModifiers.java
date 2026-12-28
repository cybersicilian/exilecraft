package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.character.RescuePolicy;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * Draconic Evolution's three surviving gear verbs rebuilt as Tinkers modifiers (#3245,
 * docs/progression/design-calls-endgame-1211.md § 2):
 * <ul>
 *   <li><b>Shielded</b> ({@code exile_tinkers:shielded}): charge-fed shield pool that soaks incoming hits until
 *       drained, then recharges from carried FE capacitors or a Linked Energy Core.</li>
 *   <li><b>Undying</b> ({@code exile_tinkers:undying}): rechargeable last stand that spends FE to prevent death,
 *       with a minimum recharge cooldown scaled by tier (Wyvern 5m, Draconic 3m, Chaotic 90s).</li>
 *   <li><b>Linked</b> ({@code exile_tinkers:linked}): binds gear to a Draconic Energy Core / pylon / crystal (or FE
 *       store) so Shielded, Undying, and carried FE items draw charge over the link instead of carrying it.</li>
 * </ul>
 */
public final class DraconicModifiers {
    public static final ModifierId SHIELDED = new ModifierId(ExileTinkers.id("shielded"));
    public static final ModifierId UNDYING = new ModifierId(ExileTinkers.id("undying"));
    public static final ModifierId LINKED = new ModifierId(ExileTinkers.id("linked"));

    public static final String TAG_SHIELD = "exile_tinkers:draconic_shield";
    public static final String TAG_UNDYING_READY = "exile_tinkers:draconic_undying_ready";
    public static final String TAG_LINK_DIM = "exile_tinkers:draconic_link_dim";
    public static final String TAG_LINK_POS = "exile_tinkers:draconic_link_pos";

    public static final int FE_PER_SHIELD_POINT = 1_000;
    public static final int UNDYING_FE_COST = 250_000;
    public static final int LINK_TOPUP_PER_SEC = 20_000;

    private DraconicModifiers() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(DraconicModifiers::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(DraconicModifiers::onDeath);
        NeoForge.EVENT_BUS.addListener(DraconicModifiers::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(DraconicModifiers::onRightClickBlock);
    }

    /** Sum of modifier levels across all four worn armor slots. */
    public static int armorLevelSum(LivingEntity entity, ModifierId modifier) {
        int sum = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!slot.isArmor()) continue;
            ItemStack stack = entity.getItemBySlot(slot);
            if (!stack.isEmpty()) sum += ModifierUtil.getModifierLevel(stack, modifier);
        }
        return sum;
    }

    /** Highest modifier level across armor and held items. */
    public static int maxGearLevel(LivingEntity entity, ModifierId modifier) {
        int best = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!stack.isEmpty()) best = Math.max(best, ModifierUtil.getModifierLevel(stack, modifier));
        }
        return best;
    }

    /** Maximum shield points for a total Shielded armor level (capped at 80). */
    public static float maxShield(int totalLevel) {
        if (totalLevel <= 0) return 0.0F;
        return Math.min(80.0F, 12.0F + 8.0F * totalLevel);
    }

    /** Shield points recharged per second when FE is available. */
    public static float rechargePerSecond(int totalLevel) {
        if (totalLevel <= 0) return 0.0F;
        return Math.min(8.0F, 0.5F + 0.5F * totalLevel);
    }

    /** Minimum recharge cooldown in ticks for Undying by highest tier (1=Wyvern, 2=Draconic, 3=Chaotic). */
    public static long undyingCooldownTicks(int maxLevel) {
        if (maxLevel >= 3) return 1_800L;
        if (maxLevel == 2) return 3_600L;
        return 6_000L;
    }

    /** Link range in blocks for Linked by highest tier (3 = unlimited & cross-dimensional). */
    public static double linkRange(int maxLevel) {
        if (maxLevel >= 3) return Double.POSITIVE_INFINITY;
        if (maxLevel == 2) return 512.0;
        return 128.0;
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getAmount() <= 0.0F) return;
        int level = armorLevelSum(player, SHIELDED);
        if (level <= 0) return;

        CompoundTag data = player.getPersistentData();
        float shield = data.getFloat(TAG_SHIELD);
        if (shield <= 0.0F) return;

        float absorbed = Math.min(shield, event.getAmount());
        float remaining = shield - absorbed;
        data.putFloat(TAG_SHIELD, remaining);
        event.setAmount(event.getAmount() - absorbed);

        ServerLevel sl = player.serverLevel();
        if (remaining <= 0.001F) {
            sl.playSound(null, player.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8F, 1.3F);
        } else {
            sl.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.5F, 1.4F);
        }
        if (event.getAmount() <= 0.001F) {
            event.setCanceled(true);
        }
    }

    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!RescuePolicy.available(event, player)) return;
        int level = maxGearLevel(player, UNDYING);
        if (level <= 0) return;

        ServerLevel sl = player.serverLevel();
        long now = sl.getGameTime();
        CompoundTag data = player.getPersistentData();
        long readyAt = data.getLong(TAG_UNDYING_READY);
        if (now < readyAt) return;

        if (!drawEnergy(player, UNDYING_FE_COST)) return;

        RescuePolicy.save(event, player, Math.min(player.getMaxHealth(), Math.max(4.0F, 4.0F * level)), RescuePolicy.Source.DRACONIC);
        player.removeAllEffects();
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 1));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1));
        data.putLong(TAG_UNDYING_READY, now + undyingCooldownTicks(level));

        sl.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
        sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.0, player.getZ(),
                24, 0.5, 0.7, 0.5, 0.15);
    }

    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.tickCount % 20 != 0) return;

        int shieldLvl = armorLevelSum(player, SHIELDED);
        if (shieldLvl > 0) {
            float cap = maxShield(shieldLvl);
            CompoundTag data = player.getPersistentData();
            float cur = Math.min(cap, Math.max(0.0F, data.getFloat(TAG_SHIELD)));
            if (cur < cap) {
                float gain = Math.min(cap - cur, rechargePerSecond(shieldLvl));
                int needFe = Math.max(1, Math.round(gain * FE_PER_SHIELD_POINT));
                if (drawEnergy(player, needFe)) {
                    data.putFloat(TAG_SHIELD, cur + gain);
                }
            }
        }

        int linkLvl = maxGearLevel(player, LINKED);
        if (linkLvl > 0) {
            topUpCarriedEnergy(player, linkLvl);
        }
    }

    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!player.isSecondaryUseActive()) return;
        int linkLvl = maxGearLevel(player, LINKED);
        if (linkLvl <= 0) return;

        BlockPos pos = event.getPos();
        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
        boolean draconicStore = blockId != null && "draconicevolution".equals(blockId.getNamespace())
                && (blockId.getPath().contains("energy") || blockId.getPath().contains("pylon") || blockId.getPath().contains("crystal"));
        IEnergyStorage store = energyAt(level, pos);
        if (store == null && !draconicStore) return;

        CompoundTag data = player.getPersistentData();
        data.putString(TAG_LINK_DIM, level.dimension().location().toString());
        data.putLong(TAG_LINK_POS, pos.asLong());
        Cue.done(level, pos);
        event.setCanceled(true);
    }

    /**
     * Draws {@code amount} FE: prefers a bound Linked Energy Core / store if the player wears Linked gear in range,
     * then falls back to carried FE capacitors in inventory. Atomic: pulls nothing if total available is short.
     */
    public static boolean drawEnergy(ServerPlayer player, int amount) {
        if (amount <= 0) return true;
        int linkLvl = maxGearLevel(player, LINKED);
        if (linkLvl > 0) {
            IEnergyStorage linked = linkedStorage(player, linkLvl);
            if (linked != null && linked.extractEnergy(amount, true) >= amount) {
                linked.extractEnergy(amount, false);
                return true;
            }
        }
        // Check total available across carried FE items before extracting
        int available = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            IEnergyStorage cap = stack.getCapability(Capabilities.EnergyStorage.ITEM);
            if (cap != null && cap.canExtract()) {
                available += cap.extractEnergy(amount - available, true);
                if (available >= amount) break;
            }
        }
        if (available < amount) return false;
        int remaining = amount;
        for (int i = 0; i < player.getInventory().getContainerSize() && remaining > 0; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            IEnergyStorage cap = stack.getCapability(Capabilities.EnergyStorage.ITEM);
            if (cap != null && cap.canExtract()) {
                remaining -= cap.extractEnergy(remaining, false);
            }
        }
        return true;
    }

    /** Linked gear tops up carried FE items directly from the bound Energy Core. */
    private static void topUpCarriedEnergy(ServerPlayer player, int linkLvl) {
        IEnergyStorage source = linkedStorage(player, linkLvl);
        if (source == null || !source.canExtract()) return;
        int budget = LINK_TOPUP_PER_SEC * linkLvl;
        for (int i = 0; i < player.getInventory().getContainerSize() && budget > 0; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            IEnergyStorage dst = stack.getCapability(Capabilities.EnergyStorage.ITEM);
            if (dst == null || !dst.canReceive()) continue;
            int want = dst.receiveEnergy(budget, true);
            if (want <= 0) continue;
            int pulled = source.extractEnergy(want, false);
            if (pulled > 0) {
                dst.receiveEnergy(pulled, false);
                budget -= pulled;
            }
        }
    }

    private static IEnergyStorage linkedStorage(ServerPlayer player, int linkLvl) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(TAG_LINK_DIM) || !data.contains(TAG_LINK_POS)) return null;
        MinecraftServer server = player.getServer();
        if (server == null) return null;
        ResourceLocation dimId = ResourceLocation.tryParse(data.getString(TAG_LINK_DIM));
        if (dimId == null) return null;
        ServerLevel target = server.getLevel(ResourceKey.create(Registries.DIMENSION, dimId));
        if (target == null) return null;

        double range = linkRange(linkLvl);
        BlockPos pos = BlockPos.of(data.getLong(TAG_LINK_POS));
        if (Double.isFinite(range)) {
            if (target != player.serverLevel()) return null;
            if (pos.distSqr(player.blockPosition()) > range * range) return null;
        }
        if (!target.isLoaded(pos)) return null;
        return energyAt(target, pos);
    }

    private static IEnergyStorage energyAt(ServerLevel level, BlockPos pos) {
        IEnergyStorage s = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        if (s != null) return s;
        for (Direction d : Direction.values()) {
            s = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, d);
            if (s != null) return s;
        }
        return null;
    }
}
