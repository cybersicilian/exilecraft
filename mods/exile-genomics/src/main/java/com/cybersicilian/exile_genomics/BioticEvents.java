package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.genome.BioticLine;
import com.cybersicilian.exile.rules.genome.BioticLine.Fleece;
import com.cybersicilian.exile.rules.genome.BioticLine.Rib;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

final class BioticEvents {
    private BioticEvents() {}

    static void init() {
        var bus = NeoForge.EVENT_BUS;
        // Core checks permissions and awards the ordinary shearing action before the drops are marked.
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, BioticEvents::shear);
        bus.addListener(BioticEvents::thrust);
        bus.addListener(BioticEvents::brace);
    }

    /** A breeder's shearing marks the normal wool drops with the donor's genome. */
    private static void shear(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof Sheep sheep) || !(e.getEntity() instanceof ServerPlayer player)
                || !e.getItemStack().is(Tags.Items.TOOLS_SHEAR) || !BreedersLoupe.carried(player)) return;
        ServerLevel level = player.serverLevel();
        BlockPos pos = sheep.blockPosition();
        if (e.isCanceled() || !player.mayBuild() || !level.mayInteract(player, pos) || !sheep.isShearable(player, e.getItemStack(), level, pos)) return;
        var genome = LivestockGenetics.genome(level, sheep);
        if (genome.isEmpty()) return;
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
        var drops = sheep.onSheared(player, e.getItemStack(), level, pos);
        for (ItemStack drop : drops) {
            if (drop.is(ItemTags.WOOL)) drop.set(ExileGenomics.GENOME.get(), genome.get());
            sheep.spawnShearedDrop(level, pos, drop);
        }
        sheep.gameEvent(GameEvent.SHEAR, player);
        e.getItemStack().hurtAndBreak(1, player, Player.getSlotForHand(e.getHand()));
        player.displayClientMessage(BioticGrowth.text("sample"), true);
    }

    /** An actual melee hit spends the bend. Collision-aware movement cannot pull through a wall. */
    private static void thrust(LivingDamageEvent.Post e) {
        if (!(e.getSource().getDirectEntity() instanceof ServerPlayer player) || !player.isShiftKeyDown()
                || e.getNewDamage() <= 0 || !player.onGround()) return;
        ItemStack spear = player.getMainHandItem();
        BioticLine line = spear.get(ExileGenomics.BIOTIC.get());
        if (line == null || spear.getDamageValue() >= spear.getMaxDamage()) return;
        var target = e.getEntity();
        if (!target.isAlive() || target.isPassenger() || target.isVehicle()) return;
        if (line.rib() == Rib.STIFF) {
            Vec3 motion = target.getDeltaMovement();
            if (motion.dot(player.position().subtract(target.position())) > 0) {
                target.setDeltaMovement(0, motion.y, 0);
                target.hurtMarked = true;
            }
            return;
        }
        boolean pull = line.fleece() == Fleece.CLASP;
        if (pull && (target instanceof Player || target.getBbWidth() > 1.0f || target.getBbHeight() > 2.2f)) return;
        Vec3 toward = player.position().subtract(target.position()).multiply(1, 0, 1).normalize();
        var moved = pull ? target : player;
        Vec3 step = toward.scale(0.8);
        if (step.lengthSqr() == 0 || !player.level().noCollision(moved, moved.getBoundingBox().expandTowards(step))) return;
        moved.move(net.minecraft.world.entity.MoverType.SELF, step);
        moved.hurtMarked = true;
    }

    /** The coat catches a shove from the direction the wearer is facing while planted. */
    private static void brace(LivingKnockBackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || !player.isShiftKeyDown() || !player.onGround()) return;
        ItemStack coat = player.getItemBySlot(EquipmentSlot.CHEST);
        BioticLine line = coat.get(ExileGenomics.BIOTIC.get());
        if (line == null || coat.getDamageValue() >= coat.getMaxDamage()) return;
        Vec3 from = new Vec3(e.getRatioX(), 0, e.getRatioZ()).normalize();
        if (player.getLookAngle().multiply(1, 0, 1).normalize().dot(from) < 0.5) return;
        if (line.fleece() == Fleece.SLIP) {
            e.setStrength(e.getStrength() * 0.5f);
            return;
        }
        e.setCanceled(true);
        coat.hurtAndBreak(1, player, EquipmentSlot.CHEST);
    }

}
