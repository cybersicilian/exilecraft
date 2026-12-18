package com.cybersicilian.exile_tinkers.artefact.verb;

import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.vessel.VesselItem;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.ModifierManager;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.tools.entity.ThrownTool;

/**
 * The Artefacts' born traits (#2585, #2586, #2587, {@code docs/progression/artefacts.json} "born"): each Artefact of Acts 0-10 is born
 * with one modifier, its verb, listed in its tool definition's traits by {@code tools/progression/artefacts.py --emit}.
 * A melee verb is a Tinkers hit hook ({@link HitVerb}); every other one is a marker modifier whose verb the act's class
 * does from game events, for the Artefact in either hand, or for what it launched: a projectile is stamped with the
 * verbs of the tool that launched it when it enters the world ({@link #stamped}).
 */
public final class ArtefactVerbs {
    /** Every born verb, in catalogue order, and how it is made. */
    private static final Map<ModifierId, Supplier<Modifier>> VERBS = new LinkedHashMap<>();
    /** Where a projectile keeps the verbs of the tool that launched it. */
    static final String STAMP = "exile_tinkers:artefact_verbs";
    /** The foes some verbs single out (data: {@code tags/entity_type/artefact/...}). */
    static final TagKey<EntityType<?>> CLOCKWORK = TagKey.create(Registries.ENTITY_TYPE, ExileTinkers.id("artefact/clockwork_foes"));
    static final TagKey<EntityType<?>> CRYSTAL = TagKey.create(Registries.ENTITY_TYPE, ExileTinkers.id("artefact/crystal_foes"));
    /** A stun, as Knockabout's: rooted and too weak to strike hard. */
    static final int STUN_SLOW = 9, STUN_WEAK = 2;

    private ArtefactVerbs() {}

    /** A verb done by events: a marker modifier with no hooks. */
    static ModifierId marker(String name) {
        return verb(name, NoLevelsModifier::new);
    }

    /** A verb with its own modifier (a melee hit hook). */
    static ModifierId verb(String name, Supplier<Modifier> made) {
        ModifierId id = new ModifierId(ExileTinkers.id(name));
        VERBS.put(id, made);
        return id;
    }

    /** Every born verb's id, in catalogue order. */
    public static List<ModifierId> ids() {
        load();
        return new ArrayList<>(VERBS.keySet());
    }

    private static void load() {
        Act0Verbs.load();
        Act1Verbs.load();
        Act2Verbs.load();
        Act3Verbs.load();
        Act4Verbs.load();
        Act5Verbs.load();
        Act6Verbs.load();
        Act7Verbs.load();
        Act8Verbs.load();
        Act9Verbs.load();
        Act10Verbs.load();
        SpoilRingVerbs.load();
        SpoilMeleeVerbs.load();   // the boss spoils' melee arms (#3594)
    }

    /** Registers every born verb with Tinkers (mod bus). */
    public static void registerModifiers(ModifierManager.ModifierRegistrationEvent event) {
        load();
        VERBS.forEach((id, made) -> event.registerStatic(id, made.get()));
    }

    /** Wires the verbs' game events (game bus). */
    public static void register() {
        load();
        NeoForge.EVENT_BUS.addListener(ArtefactVerbs::onJoin);
        Act0Verbs.register();
        Act1Verbs.register();
        Act2Verbs.register();
        Act3Verbs.register();
        Act4Verbs.register();
        Act5Verbs.register();
        Act6Verbs.register();
        Act7Verbs.register();
        Act8Verbs.register();
        Act9Verbs.register();
        Act10Verbs.register();
        SpoilMeleeVerbs.register();
        SpoilRingVerbs.register();
        TempBlocks.register();
        Brought.register();
    }

    /** Whether {@code stack} carries {@code verb}. */
    static boolean has(ItemStack stack, ModifierId verb) {
        return !stack.isEmpty() && ModifierUtil.getModifierLevel(stack, verb) > 0;
    }

    /** The stack in either of {@code who}'s hands that carries {@code verb}, main hand first, or empty. */
    static ItemStack held(LivingEntity who, ModifierId verb) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = who.getItemInHand(hand);
            if (has(s, verb)) return s;
        }
        return ItemStack.EMPTY;
    }

    /** Whether {@code who} is using (drawing, playing, winding) an item that carries {@code verb}. */
    static boolean using(LivingEntity who, ModifierId verb) {
        return who.isUsingItem() && has(who.getUseItem(), verb);
    }

    /** The tool that launched {@code pr}: a thrown tool itself, an arrow's weapon, or what its owner holds. */
    static ItemStack launcher(Projectile pr) {
        if (pr instanceof ThrownTool thrown) return thrown.getDisplayTool();
        if (pr instanceof AbstractArrow arrow && arrow.getWeaponItem() != null && !arrow.getWeaponItem().isEmpty()) {
            return arrow.getWeaponItem();
        }
        if (!(pr.getOwner() instanceof LivingEntity owner)) return ItemStack.EMPTY;
        if (DeckRuntime.casting() == owner) {
            for (InteractionHand hand : InteractionHand.values()) {
                if (owner.getItemInHand(hand).getItem() instanceof VesselItem) return owner.getItemInHand(hand);
            }
        }
        return owner.isUsingItem() ? owner.getUseItem() : owner.getMainHandItem();
    }

    /** A projectile entering the world takes the verbs of the tool that launched it. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof Projectile pr)) return;
        ItemStack from = launcher(pr);
        if (from.isEmpty()) return;
        ListTag stamp = new ListTag();
        for (ModifierId id : VERBS.keySet()) {
            if (has(from, id)) stamp.add(StringTag.valueOf(id.toString()));
        }
        if (!stamp.isEmpty()) pr.getPersistentData().put(STAMP, stamp);
    }

    /** Whether {@code e} is a projectile launched by a tool that carries {@code verb}. */
    static boolean stamped(Entity e, ModifierId verb) {
        if (e == null || !e.getPersistentData().contains(STAMP)) return false;
        ListTag stamp = e.getPersistentData().getList(STAMP, Tag.TAG_STRING);
        for (int i = 0; i < stamp.size(); i++) {
            if (stamp.getString(i).equals(verb.toString())) return true;
        }
        return false;
    }

    /**
     * Whether {@code src} is a spell of {@code p}'s from a vessel that carries {@code verb}: its bolt was stamped, or an
     * instant spell's hit (the caster is the direct cause, not a blade) while the vessel is in hand.
     */
    static boolean spellHit(DamageSource src, Player p, ModifierId verb) {
        if (src.getEntity() != p) return false;
        if (stamped(src.getDirectEntity(), verb)) return true;
        return src.getDirectEntity() == p && !src.is(DamageTypes.PLAYER_ATTACK)
                && held(p, verb).getItem() instanceof VesselItem;
    }

    /** Roots a foe and weakens its blows for {@code ticks}. */
    static void stun(LivingEntity foe, LivingEntity by, int ticks) {
        foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, STUN_SLOW), by);
        foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, STUN_WEAK), by);
    }

    /** Whether {@code e} is a foe of {@code to}: alive, not {@code to}, not allied, not {@code to}'s own nor brought in by them. */
    static boolean foe(Entity e, LivingEntity to) {
        return e instanceof LivingEntity l && l != to && l.isAlive() && !l.isAlliedTo(to)
                && !(l instanceof OwnableEntity own && own.getOwner() == to) && !(l instanceof Player && to instanceof Player)
                && !(l instanceof Mob m && Brought.owner(m) == to);
    }

    /** Whether {@code e} is a hostile mob. */
    static boolean hostile(Entity e) {
        return e instanceof Enemy && e instanceof Mob m && m.isAlive();
    }

    /** Every mob {@code owner} owns within {@code range} (constructs, tamed beasts), not sitting. */
    static List<Mob> summons(LivingEntity owner, double range) {
        return owner.level().getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(range),
                m -> m.isAlive() && m instanceof OwnableEntity own && own.getOwner() == owner
                        && !(m instanceof TamableAnimal t && t.isOrderedToSit()));
    }

    /** Whether {@code e} is a mob some living thing owns. */
    static LivingEntity ownerOf(Entity e) {
        return e instanceof OwnableEntity own ? own.getOwner() : null;
    }

    /** The foe {@code p} faces within {@code range}: the one nearest the line of sight, within about 10 degrees. */
    static LivingEntity faced(Player p, double range) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        AABB box = p.getBoundingBox().expandTowards(look.scale(range)).inflate(2);
        LivingEntity best = null;
        double bestCos = 0.985;
        for (LivingEntity l : p.level().getEntitiesOfClass(LivingEntity.class, box, l -> foe(l, p))) {
            Vec3 to = l.getBoundingBox().getCenter().subtract(eye);
            if (to.length() > range) continue;
            double cos = to.normalize().dot(look);
            if (cos > bestCos && p.hasLineOfSight(l)) {
                bestCos = cos;
                best = l;
            }
        }
        return best;
    }
}
