package com.cybersicilian.exile_core.skills.passive;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.SkillXpTable;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.mixin.MobEffectInstanceAccess;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.SkillPassives;
import com.cybersicilian.exile_core.skills.passive.Passive.Kind;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * The work-side passives: {@code drops} (one more of the first drop, a roll per row), {@code use_speed},
 * {@code launch}, {@code save} (a crafting-grid craft hands one ingredient back, never one the output crafts back into),
 * {@code effect_time}, and the two read from elsewhere: {@code wear} by {@code mixin/ItemStackWearMixin} and
 * {@code stamina} by {@code stamina/Stamina}. Machines and fake players earn none of it.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class PassiveWork {
    /** Effect time never shrinks below this share of its length, nor grows past this many times it. */
    static final double SHORTEST = 0.1, LONGEST = 3;

    private PassiveWork() {}

    @SubscribeEvent
    public static void onBlockDrops(BlockDropsEvent e) {
        if (!NicheActs.real(e.getBreaker()) || e.getDrops().isEmpty()) return;
        ServerPlayer p = (ServerPlayer) e.getBreaker();
        for (Passive pv : Passives.of(Kind.DROPS)) {
            if (fromBlock(pv, e.getState(), e.getDrops()) && roll(p, pv)) more(e.getLevel(), e.getDrops());
        }
    }

    /** Last, so the drops are final. A tamed animal's drops are never a yield. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMobDrops(LivingDropsEvent e) {
        LivingEntity mob = e.getEntity();
        if (e.isCanceled() || e.getDrops().isEmpty() || !NicheActs.real(e.getSource().getEntity())) return;
        if (mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return;
        ServerPlayer p = (ServerPlayer) e.getSource().getEntity();
        for (Passive pv : Passives.of(Kind.DROPS)) {
            if (pv.entities() == null || !PassiveHits.is(pv, mob)) continue;
            if (pv.except() != null && pv.except().test(BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(mob.getType()))) continue;
            if (roll(p, pv)) more(mob.level(), e.getDrops());
        }
    }

    /** Whether a drops row covers this broken block (and these drops: a whole block under silk touch adds nothing). */
    public static boolean fromBlock(Passive pv, BlockState state, List<ItemEntity> drops) {
        if (pv.entities() != null) return false;
        boolean covered = pv.trains() ? trains(pv, state) : pv.blocks() != null && pv.blocks().test(state.getBlockHolder());
        if (!covered || pv.ripe() && !SkillXpTable.fullyGrown(state)) return false;
        return !pv.noSilk() || drops.stream().noneMatch(d -> d.getItem().is(state.getBlock().asItem()));
    }

    private static boolean trains(Passive pv, BlockState state) {
        SkillXpTable.Award a = SkillXpTable.INSTANCE.forBlock(state);
        return a != null && Skill.byId(pv.stat().substring(0, pv.stat().indexOf('.'))).map(a::trains).orElse(false);
    }

    private static boolean roll(ServerPlayer p, Passive pv) { return p.getRandom().nextDouble() < Passives.bonus(p, pv, Cue.Hit.NONE); }

    /** One more of the first drop, where it lies. */
    private static void more(Level level, Collection<ItemEntity> drops) {
        ItemEntity first = drops.iterator().next();
        ItemEntity extra = new ItemEntity(level, first.getX(), first.getY(), first.getZ(), first.getItem().copyWithCount(1));
        extra.setDefaultPickUpDelay();
        drops.add(extra);
    }

    @SubscribeEvent
    public static void onUseStart(LivingEntityUseItemEvent.Start e) {
        if (!NicheActs.real(e.getEntity()) || e.getDuration() <= 1) return;
        ItemStack used = e.getItem();
        double faster = Passives.own((ServerPlayer) e.getEntity(), Kind.USE_SPEED, pv -> pv.food()
                ? used.has(DataComponents.FOOD) : pv.items() != null && pv.items().test(used.getItemHolder()), Cue.Hit.NONE);
        if (faster > 0) e.setDuration(Math.max(1, (int) Math.round(e.getDuration() * Passives.less(faster))));
    }

    @SubscribeEvent
    public static void onLaunch(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || e.loadedFromDisk() || !(e.getEntity() instanceof Projectile shot)) return;
        if (!NicheActs.real(shot.getOwner())) return;
        launch((ServerPlayer)shot.getOwner(),shot);
    }

    /** Also used for firearm rounds that do not subclass Projectile. */
    public static void launch(ServerPlayer shooter, net.minecraft.world.entity.Entity shot) {
        double faster = Passives.own(shooter, Kind.LAUNCH, pv -> PassiveHits.is(pv, shot), Cue.Hit.NONE);
        if (faster > 0) shot.setDeltaMovement(shot.getDeltaMovement().scale(1 + faster));
    }

    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent e) {
        if (!NicheActs.real(e.getEntity())) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        ItemStack out = e.getCrafting();
        if (com.cybersicilian.exile_core.skills.HatTricks.spareGrid(p,out,e.getInventory())) return;
        for (Passive pv : Passives.of(Kind.SAVE)) {
            if (pv.items() == null || !pv.items().test(out.getItemHolder()) || ExileSkills.bonus(p, pv.stat()) <= 0) continue;
            // Snapshot only when a matching passive can refund an ingredient.
            var grid = e.getInventory();
            List<ItemStack> used = new ArrayList<>(grid.getContainerSize());
            for (int i = 0; i < grid.getContainerSize(); i++) {
                ItemStack ingredient = grid.getItem(i);
                if (!ingredient.isEmpty()) used.add(ingredient.copy());
            }
            if (!SkillPassives.craftsBack(p.level(), out, used)) SkillPassives.spareOne(p, used, pv.stat());
            return;
        }
    }

    @SubscribeEvent
    public static void onEffect(MobEffectEvent.Added e) {
        MobEffectInstance fx = e.getEffectInstance();
        if (!NicheActs.real(e.getEntity()) || fx == null || fx.isInfiniteDuration() || fx.getDuration() <= 1) return;
        double change = 0;
        for (Passive pv : Passives.of(Kind.EFFECT_TIME)) {
            boolean fits = pv.harmful() ? fx.getEffect().value().getCategory() == MobEffectCategory.HARMFUL
                    : pv.effects() != null && pv.effects().test(fx.getEffect());
            if (fits) change += pv.per() * Passives.bonus((ServerPlayer) e.getEntity(), pv, Cue.Hit.NONE);
        }
        if (change == 0) return;
        double scale = Math.clamp(1 + change, SHORTEST, LONGEST);
        ((MobEffectInstanceAccess) fx).exile$setDuration(Math.max(1, (int) Math.round(fx.getDuration() * scale)));
    }

    /** What a use costs an item after the user's wear passives: each point is skipped with their chance. */
    public static int wear(LivingEntity user, ItemStack stack, int amount) {
        if (amount <= 0 || !NicheActs.real(user)) return amount;
        ServerPlayer p = (ServerPlayer) user;
        double skip = Math.min(Passives.MOST, Passives.own(p, Kind.WEAR,
                pv -> pv.items() != null && pv.items().test(stack.getItemHolder()), Cue.Hit.NONE)
                + com.cybersicilian.exile_core.skills.Overachiever.spareWear(p, stack));   // Muscle Memory (#2421)
        int kept = amount;
        if (skip > 0) for (int i = 0; i < amount; i++) if (p.getRandom().nextDouble() < skip) kept--;
        return kept;
    }

    /** The share of a stamina cost the player pays: their own rows and the best ally's aura. */
    public static float staminaCost(ServerPlayer p) {
        return (float) (Passives.less(Passives.own(p, Kind.STAMINA, pv -> !pv.regen(), Cue.Hit.NONE))
                * Passives.less(Passives.aura(p, Kind.STAMINA, pv -> !pv.regen())));
    }

    /** How much faster than usual stamina comes back for the player. */
    public static float staminaRegen(ServerPlayer p) {
        return (float) (1 + Passives.own(p, Kind.STAMINA, Passive::regen, Cue.Hit.NONE));
    }
}
