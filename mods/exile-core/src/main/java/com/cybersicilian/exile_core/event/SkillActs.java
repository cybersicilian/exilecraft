package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ActXpTable;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Shearable;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.InstrumentItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import com.cybersicilian.exile_core.hunt.HuntTrophies;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * The acts that train the skills of the 30-skill layout's new jobs (#548), named here and paid from data
 * ({@code exile/act_xp/exile_core.json}, {@link ActXpTable}), so a niche skill can ride the same acts by adding a row
 * or a {@code "skill"} list. Every hook is an event the game already fires; none adds per-tick work. The subject is
 * the entity type involved, so a row for {@code minecraft:wolf} can pay a hunt differently from the act's row.
 *
 * <ul>
 *   <li>{@code exile_core:hunt}: killing a wild animal (Hunting).</li>
 *   <li>{@code exile_core:breed}, {@code exile_core:shear}: breeding animals, shearing (Husbandry).</li>
 *   <li>{@code exile_core:mend}: giving another player or your own pet a helpful effect (Warding); level is the
 *       effect's amplifier.</li>
 *   <li>{@code exile_core:horn}: sounding a horn (Performance); level is the hostiles within 16 blocks, up to 4.</li>
 *   <li>{@code exile_core:charge}: a charge you lit going off (Siegecraft).</li>
 *   <li>{@code exile_core:enchant}: enchanting at a table (Enchanting); level is the levels spent. Fired from
 *       {@code mixin.EnchantActMixin}.</li>
 *   <li>{@code exile_core:milk}: milking a cow or goat with a bucket, at most every 10 s (Husbandry, #915).</li>
 *   <li>{@code exile_core:mount_trophy}: mounting a hunt trophy, the first of each species (Hunting, #915).</li>
 *   <li>{@code exile_core:minion_kill}: a hostile killed by a minion you own, any mob in {@code #exile_core:minions}
 *       (a clay soldier, a construct) that is an {@link OwnableEntity} (Summoning). A wolf or a cat is no minion.</li>
 * </ul>
 */
public final class SkillActs {
    public static final ResourceLocation HUNT = act("hunt"), BREED = act("breed"), SHEAR = act("shear"),
            MEND = act("mend"), HORN = act("horn"), CHARGE = act("charge"), ENCHANT = act("enchant"),
            MINION_KILL = act("minion_kill"), MILK = act("milk"), MOUNT_TROPHY = act("mount_trophy");
    /** Milking pays at most this often (ticks): a cow gives milk without end. */
    static final long MILK_GAP = 200;
    public static final TagKey<EntityType<?>> MINIONS = TagKey.create(Registries.ENTITY_TYPE, act("minions"));
    static final double HORN_RANGE = 16;
    static final int HORN_MAX_FOES = 4;

    private static ResourceLocation act(String name) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name); }

    private static boolean real(Entity e) { return e instanceof ServerPlayer p && !(p instanceof FakePlayer); }

    private static ResourceLocation type(Entity e) { return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()); }

    /** Last, so a death another mod cancels (a totem, a revive) is no kill. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onKill(LivingDeathEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof Animal animal) || !real(e.getSource().getEntity())) return;
        if (animal instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return;   // a pet is no game
        ActXpTable.award((ServerPlayer) e.getSource().getEntity(), HUNT, type(animal), 0);
    }

    /**
     * A hostile your minion killed pays you, wherever you are; the subject is the minion's type. The level gap applies
     * as for a weapon's hit (#99): a foe far below your Summoning pays little.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onMinionKill(LivingDeathEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof Enemy)) return;
        Entity killer = e.getSource().getEntity();
        ServerPlayer owner = minionOwner(killer);
        if (owner != null) ActXpTable.award(owner, MINION_KILL, type(killer), 0, s -> com.cybersicilian.exile.rules.SkillRules
                .levelGapFactor(MobLevels.of(e.getEntity(), owner, s), com.cybersicilian.exile_core.data.ExileXp.of(owner).level(s)));
    }

    /**
     * The player who owns {@code e} when it is a minion ({@code #exile_core:minions}, an {@link OwnableEntity}): a
     * clay soldier or a construct. Null for anything else, a wolf or a cat included, and for a fake player's.
     */
    @Nullable
    public static ServerPlayer minionOwner(@Nullable Entity e) {
        if (e == null || !e.getType().is(MINIONS) || !(e instanceof OwnableEntity minion)) return null;
        return minion.getOwner() instanceof ServerPlayer owner && real(owner) ? owner : null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreed(BabyEntitySpawnEvent e) {
        if (e.isCanceled() || e.getChild() == null || !real(e.getCausedByPlayer())) return;
        ActXpTable.award((ServerPlayer) e.getCausedByPlayer(), BREED, type(e.getChild()), 0);
    }

    /** Shears on a woolly animal that is ready: checked before the shear happens, paid for the shear. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onShear(PlayerInteractEvent.EntityInteract e) {
        if (e.isCanceled() || e.getLevel().isClientSide() || !real(e.getEntity())) return;
        if (!e.getItemStack().is(Items.SHEARS) || !(e.getTarget() instanceof Shearable s) || !s.readyForShearing()) return;
        ActXpTable.award((ServerPlayer) e.getEntity(), SHEAR, type(e.getTarget()), 0);
    }

    /** A bucket on a grown cow or goat: checked before the milking happens, paid for it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onMilk(PlayerInteractEvent.EntityInteract e) {
        if (e.isCanceled() || e.getLevel().isClientSide() || !real(e.getEntity()) || !e.getItemStack().is(Items.BUCKET)) return;
        if (!(e.getTarget() instanceof Cow || e.getTarget() instanceof Goat) || ((Animal) e.getTarget()).isBaby()) return;
        // Livestock milks these itself, only when fed, and pays through milked(): at the same priority it may run after us.
        if (e.getItemStack().is(com.cybersicilian.exile_core.food.husbandry.Livestock.PAILS)
                && e.getTarget().getType().is(com.cybersicilian.exile_core.food.husbandry.Livestock.MILKED)) return;
        milked(e.getEntity(), (Animal) e.getTarget());
    }

    /**
     * Pays a milking. Husbandry's own milking ({@code food.husbandry.Livestock}, #2357) cancels the interact and milks
     * the animal itself, so {@link #onMilk} never sees it: Livestock calls this once the pail is filled.
     */
    public static void milked(Player player, Animal animal) {
        if (!real(player) || animal.isBaby()) return;
        if (NicheActs.rationed(player, "milk", MILK_GAP)) ActXpTable.award((ServerPlayer) player, MILK, type(animal), 0);
    }

    /** A hunt trophy (head or banner) set up as a block: the first of each species pays. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onMount(BlockEvent.EntityPlaceEvent e) {
        if (e.isCanceled() || !real(e.getEntity()) || !(e.getLevel() instanceof Level level)) return;
        HuntTrophies.mountedAt(level, e.getPos()).ifPresent(species -> {
            if (NicheMakes.firstTime(e.getEntity(), "trophies", species.toString())) ActXpTable.award((ServerPlayer) e.getEntity(), MOUNT_TROPHY, species, 0);
        });
    }

    /** A helpful effect you gave someone else: a splash or lingering potion, a spell, a beacon you don't stand in. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onEffect(MobEffectEvent.Added e) {
        Entity from = e.getEffectSource();
        if (!real(from) || from == e.getEntity()) return;
        if (e.getEffectInstance().getEffect().value().getCategory() != MobEffectCategory.BENEFICIAL) return;
        boolean ally = e.getEntity() instanceof Player
                || e.getEntity() instanceof OwnableEntity pet && from.getUUID().equals(pet.getOwnerUUID());
        if (ally) ActXpTable.award((ServerPlayer) from, MEND, type(e.getEntity()), e.getEffectInstance().getAmplifier());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHorn(PlayerInteractEvent.RightClickItem e) {
        if (e.isCanceled() || e.getLevel().isClientSide() || !real(e.getEntity())) return;
        ItemStack held = e.getItemStack();
        if (!(held.getItem() instanceof InstrumentItem) || e.getEntity().getCooldowns().isOnCooldown(held.getItem())) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        int foes = p.level().getEntitiesOfClass(Entity.class, p.getBoundingBox().inflate(HORN_RANGE),
                x -> x instanceof Enemy && x.isAlive()).size();
        ActXpTable.award(p, HORN, BuiltInRegistries.ITEM.getKey(held.getItem()), Math.min(HORN_MAX_FOES, foes));
    }

    /** A charge you lit (TNT, a thrown charge, a bomb rabbit you strapped) going off. */
    @SubscribeEvent
    public void onExplosion(ExplosionEvent.Start e) {
        if (e.getLevel().isClientSide()) return;
        Entity charge = e.getExplosion().getDirectSourceEntity();
        if (!(charge instanceof PrimedTnt || charge instanceof com.cybersicilian.exile_core.explosive.ThrownCharge
                || charge instanceof com.cybersicilian.exile_core.explosive.BombRabbit)) return;
        Entity owner = e.getExplosion().getIndirectSourceEntity();
        if (real(owner)) ActXpTable.award((ServerPlayer) owner, CHARGE, type(charge), 0);
    }

    /** Called by the enchanting mixin when a player enchants at a table, for {@code levels} levels. */
    public static void enchanted(Player player, ItemStack item, int levels) {
        if (!real(player)) return;
        ActXpTable.award((ServerPlayer) player, ENCHANT, BuiltInRegistries.ITEM.getKey(item.getItem()), Math.max(0, levels));
    }
}
