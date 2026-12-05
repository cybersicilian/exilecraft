package com.cybersicilian.exile_core.skills.superskill;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.bestiary.SketchingKitItem;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.SkillTable;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Socialite's perks (people and quarrels) and Criminal's (getting in and away). */
public final class FolkPerks {
    static final int CRIME_RUN = 120, UNSEEN_EVERY = 1200;

    /** Whether {@code skill} nests under the superskill {@code id}. */
    static boolean under(Skill skill, String id) { return SkillTable.tree().over(skill).map(s -> s.id().equals(id)).orElse(false); }

    // ---- Socialite ----------------------------------------------------------------------------------------------

    /** Catch!: what is thrown to a player goes to their hands; what they can't hold falls as thrown. */
    @SubscribeEvent
    public void onToss(ItemTossEvent e) {
        if (!SuperPerks.has(e.getPlayer(), "socialite.catch")) return;
        if (!(SketchingKitItem.sighted((ServerPlayer) e.getPlayer(), SuperPerks.COMPANY, o -> o instanceof ServerPlayer) instanceof ServerPlayer to)) return;
        ItemStack thrown = e.getEntity().getItem();
        int before = thrown.getCount();
        to.getInventory().add(thrown);
        if (thrown.getCount() < before) {
            to.level().playSound(null, to.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.2F);
        }
        if (thrown.isEmpty()) e.setCanceled(true);
        else e.getEntity().setItem(thrown);
    }

    /** Make Peace and Ceasefire. */
    @SubscribeEvent
    public void onHand(PlayerInteractEvent.EntityInteract e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !e.getItemStack().isEmpty() || !(e.getTarget() instanceof Mob mob)
                || !(mob instanceof NeutralMob) || !angry(mob) || !SuperPerks.has(e.getEntity(), "socialite.make_peace")) return;
        calm(mob);
        if (SuperPerks.has(e.getEntity(), "socialite.ceasefire")) {
            for (Mob kin : mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(SuperPerks.COMPANY),
                    m -> m.getType() == mob.getType())) calm(kin);
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static boolean angry(Mob mob) { return mob.getTarget() != null || ((NeutralMob) mob).isAngry(); }

    private static void calm(Mob mob) {
        if (mob instanceof NeutralMob n) n.stopBeingAngry();
        Truce.forget(mob);
    }

    // ---- Criminal -----------------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onNoise(VanillaGameEvent e) {
        if (quiet(e.getVanillaEvent()) && SuperPerks.has(e.getCause(), "criminal.soft_latch")) e.setCanceled(true);
    }

    private static boolean quiet(Holder<GameEvent> event) {
        return event.is(GameEvent.BLOCK_OPEN) || event.is(GameEvent.BLOCK_CLOSE)
                || event.is(GameEvent.CONTAINER_OPEN) || event.is(GameEvent.CONTAINER_CLOSE);
    }

    static void listen() {
        ExileXp.onTrained((p, skill) -> {
            if (!under(skill, "criminal")) return;
            if (SuperPerks.has(p, "criminal.cut_and_run")) SuperPerks.run(p, CRIME_RUN);
            if (p.isShiftKeyDown() && SuperPerks.has(p, "criminal.nobody_saw")
                    && NicheActs.rationed(p, "nobody_saw", UNSEEN_EVERY)) Truce.call(p, SuperPerks.COMPANY);
        });
    }
}
