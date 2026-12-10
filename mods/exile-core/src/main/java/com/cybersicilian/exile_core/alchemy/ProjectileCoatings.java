package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Coatings ride the shot. A coated bow, crossbow, gun or thrown trident, or a
 * coated stack of arrows, gives one charge of its oil to each shot it fires: the shot carries that charge (in its
 * persistent data, so it survives a save) and its hit applies the oil exactly as a coated blade does
 * ({@link AlchemyEffects#coatingHit}, then {@link OilVerbs#hit}), spending the charge. The oil goes with the shot, so a
 * miss spends it too.
 * <ul>
 *   <li>Arrows: a coated arrow item's oil leaves the arrow that carries it (a picked-up arrow comes back clean) and one
 *       charge comes off the ammo stack it was drawn from; otherwise the launcher held in either hand gives one.</li>
 *   <li>A thrown weapon (a trident) spends the charge from itself and keeps the rest.</li>
 *   <li>Rounds that are not vanilla projectiles (NTGL's, Create: Gunsmithing's runtime) are read by a {@link #reader}
 *       the gun compat registers; Iron's Arms' bullets are vanilla projectiles.</li>
 *   <li>Poisoner (Throwing, #2929): a Poisoner's coating on a blade that already carries a different one goes on as its
 *       second coating ({@link AlchemyRegistry#COATING_SECOND}). A throw carries a charge of each and its hit applies
 *       both; a melee blow bites with the first only. When the first runs dry the second takes its place.</li>
 * </ul>
 */
public final class ProjectileCoatings {
    static final String KEY = "exile_coating", KEY_SECOND = "exile_coating_second";
    public static final String POISONER = "throwing.poisoner";
    /** Iron's Arms' guns, by its own tag; Create: Gunsmithing's are {@code exile_core:weapons/guns}. */
    static final TagKey<Item> GUNS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "weapons/guns")),
            IRONS_GUNS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("irons_artifice", "guns"));

    /** A shot's shooter, and the stack it was fired from if the shot knows it (a copy will do: it is matched by item). */
    public record Shot(LivingEntity shooter, @Nullable ItemStack weapon) {}

    private static final List<Function<Entity, Shot>> READERS = new CopyOnWriteArrayList<>();

    private ProjectileCoatings() {}

    static void init() {
        reader(e -> e instanceof Projectile p && p.getOwner() instanceof LivingEntity owner ? new Shot(owner, p.getWeaponItem()) : null);
        NeoForge.EVENT_BUS.addListener(ProjectileCoatings::onJoin);
        NeoForge.EVENT_BUS.addListener(ProjectileCoatings::onDamage);
    }

    /** Tells a modded round's shooter and gun; returns null for an entity it doesn't know. */
    public static void reader(Function<Entity, Shot> r) { READERS.add(r); }

    /** A launcher a coating may go on and fire from: bows, crossbows and the pack's guns. */
    public static boolean launcher(ItemStack s) {
        return s.getItem() instanceof ProjectileWeaponItem || s.is(GUNS) || s.is(IRONS_GUNS);
    }

    /** The coating a shot carries, or null. */
    @Nullable
    public static AlchemyComponents.Coating carried(@Nullable Entity shot) { return read(shot, KEY); }

    /** The second coating a Poisoner's thrown blade carries, or null. */
    @Nullable
    public static AlchemyComponents.Coating carriedSecond(@Nullable Entity shot) { return read(shot, KEY_SECOND); }

    @Nullable
    private static AlchemyComponents.Coating read(@Nullable Entity shot, String key) {
        if (shot == null || !shot.getPersistentData().contains(key)) return null;
        return AlchemyComponents.Coating.CODEC.parse(NbtOps.INSTANCE, shot.getPersistentData().get(key)).result().orElse(null);
    }

    static void put(Entity shot, @Nullable AlchemyComponents.Coating c) { put(shot, KEY, c); }

    private static void put(Entity shot, String key, @Nullable AlchemyComponents.Coating c) {
        if (c == null || c.hits() <= 0) {
            shot.getPersistentData().remove(key);
            return;
        }
        Tag t = AlchemyComponents.Coating.CODEC.encodeStart(NbtOps.INSTANCE, c).result().orElse(null);
        if (t != null) shot.getPersistentData().put(key, t);
    }

    /**
     * Rubs a coating on {@code weapon}. A Poisoner's coating on a blade (not ammo, not a launcher) that already carries
     * a different one goes on as its second, replacing any second it had; otherwise it is the weapon's one coating.
     */
    static void coat(Player p, ItemStack weapon, AlchemyComponents.Coating c) {
        AlchemyComponents.Coating first = weapon.get(AlchemyRegistry.COATING.get());
        boolean blade = !weapon.is(ItemTags.ARROWS) && !launcher(weapon);
        if (first != null && !first.effect().equals(c.effect()) && blade
                && p instanceof ServerPlayer sp && ExileSkills.has(sp, POISONER)) {
            weapon.set(AlchemyRegistry.COATING_SECOND.get(), c);
            return;
        }
        weapon.set(AlchemyRegistry.COATING.get(), c);
        AlchemyComponents.Coating second = weapon.get(AlchemyRegistry.COATING_SECOND.get());
        if (second != null && second.effect().equals(c.effect())) weapon.remove(AlchemyRegistry.COATING_SECOND.get());
    }

    /** The coating that bites in {@code source}: the weapon's on a melee blow, the shot's on a ranged one. */
    @Nullable
    static AlchemyComponents.Coating biting(DamageSource source) {
        if (!(source.getEntity() instanceof LivingEntity attacker)) return carried(source.getDirectEntity());
        return source.getDirectEntity() == attacker ? attacker.getMainHandItem().get(AlchemyRegistry.COATING.get())
                : carried(source.getDirectEntity());
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || e.getEntity() instanceof LivingEntity
                || e.getEntity().getPersistentData().contains(KEY)) return;
        Entity shot = e.getEntity();
        for (Function<Entity, Shot> r : READERS) {
            Shot s = r.apply(shot);
            if (s == null) continue;
            put(shot, KEY_SECOND, takeSecond(shot));   // before the first, which would promote the second if it ran dry
            put(shot, take(shot, s));
            return;
        }
    }

    /** One charge off whatever coated the shot, as the shot's own one-charge coating; null if nothing did. */
    @Nullable
    static AlchemyComponents.Coating take(Entity shot, Shot s) {
        if (shot instanceof AbstractArrow a) {
            ItemStack pickup = a.getPickupItemStackOrigin();
            AlchemyComponents.Coating c = pickup.get(AlchemyRegistry.COATING.get());
            if (c != null) {
                if (!pickup.is(ItemTags.ARROWS)) return one(spend(pickup));   // a thrown trident
                pickup.remove(AlchemyRegistry.COATING.get());
                if (s.shooter() instanceof Player p) {
                    ItemStack ammo = p.getProjectile(s.weapon() != null && !s.weapon().isEmpty() ? s.weapon() : p.getMainHandItem());
                    AlchemyComponents.Coating left = ammo.get(AlchemyRegistry.COATING.get());
                    if (left != null && left.effect().equals(c.effect())) spend(ammo);
                }
                return one(c);
            }
        }
        boolean known = s.weapon() != null && !s.weapon().isEmpty();
        if (!known && (shot instanceof ThrowableItemProjectile || shot instanceof AbstractHurtingProjectile)) return null;   // thrown items, spells
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = s.shooter().getItemInHand(hand);
            if (!held.has(AlchemyRegistry.COATING.get())) continue;
            if (known ? held.is(s.weapon().getItem()) : launcher(held)) return one(spend(held));
        }
        return null;
    }

    /** A thrown blade's second coating: one charge off it for the shot, or null (ammo and launchers carry none). */
    @Nullable
    private static AlchemyComponents.Coating takeSecond(Entity shot) {
        if (!(shot instanceof AbstractArrow a)) return null;
        ItemStack pickup = a.getPickupItemStackOrigin();
        if (pickup.is(ItemTags.ARROWS) || !pickup.has(AlchemyRegistry.COATING_SECOND.get())) return null;
        return one(spend(pickup, AlchemyRegistry.COATING_SECOND.get()));
    }

    /** Takes one charge off a coated stack; returns the coating as it was. A spent first coating gives way to the second. */
    static AlchemyComponents.Coating spend(ItemStack s) {
        AlchemyComponents.Coating c = spend(s, AlchemyRegistry.COATING.get());
        AlchemyComponents.Coating second = s.get(AlchemyRegistry.COATING_SECOND.get());
        if (c != null && !s.has(AlchemyRegistry.COATING.get()) && second != null) {
            s.set(AlchemyRegistry.COATING.get(), second);
            s.remove(AlchemyRegistry.COATING_SECOND.get());
        }
        return c;
    }

    @Nullable
    private static AlchemyComponents.Coating spend(ItemStack s, DataComponentType<AlchemyComponents.Coating> slot) {
        AlchemyComponents.Coating c = s.get(slot);
        if (c == null) return null;
        if (c.hits() <= 1) s.remove(slot);
        else s.set(slot, new AlchemyComponents.Coating(c.effect(), c.grade(), c.hits() - 1, c.maxHits()));
        return c;
    }

    private static AlchemyComponents.Coating one(@Nullable AlchemyComponents.Coating c) {
        return c == null ? null : new AlchemyComponents.Coating(c.effect(), c.grade(), 1, c.maxHits());
    }

    /**
     * A coated shot's hit: the oil smears on and does its work, as a coated blade's does, and the charge is spent. A
     * Poisoner's blade carries two, and both bite.
     */
    private static void onDamage(LivingDamageEvent.Post e) {
        LivingEntity victim = e.getEntity();
        Entity shot = e.getSource().getDirectEntity();
        if (victim.level().isClientSide() || shot == null || shot == e.getSource().getEntity()) return;
        bite(e, victim, shot, KEY);
        bite(e, victim, shot, KEY_SECOND);
    }

    private static void bite(LivingDamageEvent.Post e, LivingEntity victim, Entity shot, String key) {
        AlchemyComponents.Coating c = read(shot, key);
        if (c == null) return;
        AlchemyEffects.coatingHit(victim, c);
        if (e.getSource().getEntity() instanceof LivingEntity shooter) OilVerbs.hit(shooter, victim, c);
        put(shot, key, new AlchemyComponents.Coating(c.effect(), c.grade(), c.hits() - 1, c.maxHits()));
    }
}
