package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.SicknessSources;
import com.cybersicilian.exile_core.character.RescuePolicy;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.garbage.GarbageRegistry;
import com.cybersicilian.exile_core.garbage.HeapBlock;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Perks that work by themselves, out in the world (#2421):
 * <ul>
 *   <li><b>Social's Tag Team</b>: a foe a party member hit in the last two seconds takes a tenth more from you.</li>
 *   <li><b>Social's Never Alone</b>: once a day, going down with a party member within 16 blocks brings you back on a
 *       third of your health.</li>
 *   <li><b>Enchanting's Arcane Mending</b>: enchanted gear you carry mends a point every half minute.</li>
 *   <li><b>Waste Management's Hold Your Nose</b>: foul air (pollution, mining dust) doesn't build toward lung
 *       sickness.</li>
 *   <li><b>Waste Management's Litter Pick</b>: walk over a garbage heap and it goes straight into your pack.</li>
 *   <li><b>Under Pressure's Trench Legs</b>: on the floor of deep water (eight blocks of it overhead), you walk at a
 *       land pace.</li>
 * </ul>
 */
public final class SocialFieldPerks {
    public static final String TAG_TEAM = "social.tag_team", NEVER_ALONE = "social.never_alone", ARCANE_MENDING = "enchanting.arcane_mending",
            HOLD_YOUR_NOSE = "waste_management.hold_your_nose", LITTER_PICK = "waste_management.litter_pick",
            TRENCH_LEGS = "under_pressure.trench_legs";
    static final int TAG_WINDOW = 40, DAY = 24000, MEND_EVERY = 600, DEEP = 8;
    static final float TAG_SHARE = 1.1F;
    static final double NEAR = 16;
    private static final ResourceLocation TRENCH = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "trench_legs");

    private record Struck(UUID by, long at) {}

    /** Tag Team: who last struck each creature, and when. */
    private static final Map<LivingEntity, Struck> STRUCK = new WeakHashMap<>();

    private SocialFieldPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, SocialFieldPerks::onHit);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, SocialFieldPerks::onDeath);
        NeoForge.EVENT_BUS.addListener(SocialFieldPerks::onTick);
        SicknessSources.ward(Sickness.LUNG_SICKNESS, p -> ExileSkills.has(p, HOLD_YOUR_NOSE) && NicheActs.real(p));
    }

    /** Tag Team: the boost, then the record of this blow. */
    private static void onHit(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || !(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p) return;
        LivingEntity foe = e.getEntity();
        long now = p.level().getGameTime();
        Struck last = STRUCK.get(foe);
        if (last != null && !last.by().equals(p.getUUID()) && now - last.at() <= TAG_WINDOW && ExileSkills.has(p, TAG_TEAM) && NicheActs.real(p)
                && p.level().getPlayerByUUID(last.by()) instanceof ServerPlayer mate && Fellows.sameParty(p, mate)) {
            e.setAmount(e.getAmount() * TAG_SHARE);
        }
        STRUCK.put(foe, new Struck(p.getUUID(), now));
    }

    /** Never Alone. */
    private static void onDeath(LivingDeathEvent e) {
        if (!RescuePolicy.rescuable(e) || !(e.getEntity() instanceof ServerPlayer p) || !ExileSkills.has(p, NEVER_ALONE) || !NicheActs.real(p)) return;
        boolean mateNear = p.level().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(NEAR),
                o -> o != p && o.isAlive() && !o.isSpectator() && Fellows.sameParty(p, o)).stream().findAny().isPresent();
        if (!mateNear || !NicheActs.rationed(p, "never_alone", DAY)) return;
        e.setCanceled(true);
        p.setHealth(p.getMaxHealth() / 3);
        p.serverLevel().sendParticles(ParticleTypes.HEART, p.getX(), p.getY(1), p.getZ(), 8, 0.4, 0.4, 0.4, 0.1);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 0.6F);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        if (p.tickCount % 10 == 0) trench(p);
        if (p.tickCount % 5 == 0 && ExileSkills.has(p, LITTER_PICK) && NicheActs.real(p)) litter(p);
        if (p.tickCount % MEND_EVERY == 0 && ExileSkills.has(p, ARCANE_MENDING) && NicheActs.real(p)) {
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                ItemStack s = p.getInventory().getItem(i);
                if (!s.isDamaged() || !s.isEnchanted()
                        || com.cybersicilian.exile_core.gear.BrokenGear.isBroken(s)
                        || !com.cybersicilian.exile_core.gear.BrokenGear.managed(s)) continue;
                int restored = s == p.getOffhandItem() ? Math.max(1, s.getMaxDamage() / 100) : 1;
                s.setDamageValue(Math.max(0, s.getDamageValue() - restored));
            }
        }
    }

    /** Trench Legs: water slows you no more than land while you stand on the deep floor. */
    private static void trench(ServerPlayer p) {
        AttributeInstance a = p.getAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY);
        if (a == null) return;
        boolean deep = p.onGround() && p.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) && ExileSkills.has(p, TRENCH_LEGS) && NicheActs.real(p);
        if (deep) {
            BlockPos above = BlockPos.containing(p.getEyePosition());
            for (int i = 1; i < DEEP && deep; i++) deep = p.level().getFluidState(above.above(i)).is(net.minecraft.tags.FluidTags.WATER);
        }
        if (deep) a.addOrUpdateTransientModifier(new AttributeModifier(TRENCH, 1, AttributeModifier.Operation.ADD_VALUE));
        else a.removeModifier(TRENCH);
    }

    /** Litter Pick: a heap underfoot goes into the pack, when it fits. */
    private static void litter(ServerPlayer p) {
        // Use ordinary pickup so reserved drops, pickup delays and a full bag are respected.
        for (var drop:p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                p.getBoundingBox().inflate(.65,.15,.65), d -> d.isAlive() && !d.hasPickUpDelay()
                        && d.getItem().is(GarbageRegistry.GARBAGE_ITEMS) && p.hasLineOfSight(d)))
            drop.playerTouch(p);
        BlockPos at = p.blockPosition();
        BlockState s = p.level().getBlockState(at);
        if (!(s.getBlock() instanceof HeapBlock)) {
            at = at.below();
            s = p.level().getBlockState(at);
            if (!(s.getBlock() instanceof HeapBlock)) return;
        }
        if (!PerkAction.allowed(p,at) || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(p.serverLevel(),at,p)
                || !s.is(GarbageRegistry.GARBAGE_TAG)) return;
        ItemStack heap = new ItemStack(s.getBlock().asItem());
        if (heap.isEmpty() || p.getInventory().getFreeSlot()<0 && p.getInventory().getSlotWithRemainingSpace(heap)<0
                || !p.level().removeBlock(at,false)) return;
        if (!p.getInventory().add(heap)) p.drop(heap,false);
        p.level().playSound(null, at, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 0.8F);
    }
}
