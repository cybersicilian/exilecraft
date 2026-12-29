package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.LimbState;
import com.cybersicilian.exile.rules.implant.Appendages;
import com.cybersicilian.exile.rules.implant.ImplantConfig;
import com.cybersicilian.exile.rules.implant.ImplantLoadout;
import com.cybersicilian.exile.rules.implant.ImplantLoadout.Fit;
import com.cybersicilian.exile.rules.implant.ImplantSpec;
import com.cybersicilian.exile.rules.implant.ImplantSpec.Modifier;
import com.cybersicilian.exile.rules.Accessories;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The implant system's door for other systems (design bible: Body, movement and implants): install, remove, fit the
 * frame, and turn what is installed into attribute modifiers. CelesTech's fork and the Oritech augment adapter call
 * these or just ship {@link ImplantTable} data. Each modifier is transient and scaled by its part's health (a hurt
 * limb weakens its implant); {@link #apply} runs once a second and after every change.
 */
public final class Implants {
    private Implants() {}

    public static ImplantData data(Player player) { return player.getData(ImplantInit.IMPLANTS); }

    public static Appendages appendages(Player p) {
        return p.hasData(ImplantInit.APPENDAGES.get()) ? p.getData(ImplantInit.APPENDAGES.get()) : Appendages.NONE;
    }

    public static boolean operate(ServerPlayer p, Appendages.Change change, java.util.function.BooleanSupplier charge) {
        var next=change.perform(appendages(p),charge);
        if (next.isEmpty()) return false;
        p.setData(ImplantInit.APPENDAGES.get(),next.get());
        return true;
    }

    public static LimbState limbs(Player p) {
        return p.hasData(ImplantInit.LIMBS.get()) ? p.getData(ImplantInit.LIMBS.get()) : LimbState.WHOLE;
    }

    public static boolean hasLegs(Player p) {
        var species = Characters.species(p);
        return species == null || !species.effects().verbs().contains("bare_feet");
    }

    /** A separate paid change of anatomy. Never convert a socketed implant into an item. */
    public static boolean operate(ServerPlayer p, LimbState.Change change, java.util.function.BooleanSupplier charge) {
        var next = change.perform(limbs(p),hasLegs(p),charge);
        if (next.isEmpty()) return false;
        p.setData(ImplantInit.LIMBS.get(),next.get());
        apply(p);
        return true;
    }

    /** How many known implants the player has installed, CelesTech's too (Cybernetics' dawn credit). */
    public static int count(Player player) {
        int n = CelestechImplants.count(player) + (int) limbs(player).poweredCount();
        for (BodyPart part : BodyPart.values()) {
            for (String item : data(player).loadout.at(part)) if (ImplantTable.INSTANCE.spec(item) != null) n++;
        }
        return n;
    }

    /** Players whose implants did something since the last second, waiting for their Cybernetics credit. */
    private static final Set<UUID> USED = ConcurrentHashMap.newKeySet();
    /** Ticks between Cybernetics credits for implant uses: an implant that works every tick still pays twice a minute. */
    static final long USE_GAP = 600;

    /**
     * An implant of the player's was used (#3017): CelesTech's spent body energy on an effect ({@code ImplantUseMixin}),
     * or any other implant source's active part. Only marks it: the credit is paid on the next second
     * ({@link #settleUses}), so a use inside an XP award (the learning implant) never awards XP inside it.
     */
    public static void used(Player player) {
        if (player instanceof ServerPlayer p) USED.add(p.getUUID());
    }

    /** Pays a marked use: Cybernetics, at most once per {@link #USE_GAP}. Run once a second ({@link ImplantEvents}). */
    public static void settleUses(ServerPlayer player) {
        if (USED.remove(player.getUUID()) && NicheActs.rationed(player, "implant_use", USE_GAP)) {
            NicheActs.credit(player, NicheActs.IMPLANT_USE, null, 0);
        }
    }

    /** Whether an implant sits in the player's head: Core's head slots or CelesTech's cortex and nerves. */
    public static boolean inHead(Player player) {
        return !data(player).loadout.at(BodyPart.HEAD).isEmpty() || CelestechImplants.inHead(player);
    }

    /** The id of the modifier for modifier {@code index} of the implant in slot {@code slot} of {@code part}. */
    public static ResourceLocation modifierId(BodyPart part, int slot, int index) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "implant/" + part.id() + "/" + slot + "/" + index);
    }

    /** Puts the implant in the next free slot of {@code part}; applies it at once on success. */
    public static Fit install(ServerPlayer player, BodyPart part, ImplantSpec spec) {
        if (limbs(player).at(part)==LimbState.Kind.MISSING) return Fit.WRONG_PART;
        Fit fit = data(player).loadout.install(part, spec, ImplantSettings.rules());
        if (fit == Fit.OK) apply(player);
        return fit;
    }

    /** Where using {@code spec} puts it (see {@link ImplantLoadout#placement}), or empty when nothing has room. */
    public static Optional<BodyPart> placement(ServerPlayer player, ImplantSpec spec) {
        return data(player).loadout.placement(spec, ImplantSettings.rules(),limbs(player));
    }

    /** Takes the implant out of slot {@code slot} (0-based) of {@code part}; returns its item, or empty if none. */
    public static ItemStack remove(ServerPlayer player, BodyPart part, int slot) {
        Optional<String> id = data(player).loadout.remove(part, slot);
        apply(player);
        return id.map(s -> new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(s)))).orElse(ItemStack.EMPTY);
    }

    /**
     * Fits the implant frame (Act 9): one more socket in every CelesTech zone, up to its three
     * ({@link CelestechImplants#sockets(int)}, #3389), one more slot in every Core adapter part, and
     * {@link Accessories#FRAME_POOL} more accessory pool slots (#2968). False if it is already fitted.
     */
    public static boolean fitFrame(ServerPlayer player) {
        boolean fitted = data(player).loadout.fitFrame();
        if (fitted) {
            apply(player);
            framePool(player);
            player.syncData(ImplantInit.IMPLANTS);   // the chair screen draws the frame's socket (#3389)
        }
        return fitted;
    }

    /**
     * The frame's accessory pool slots (#2968): there while the frame is fitted, gone without it. The slots are a
     * transient Curios modifier, so this runs after login and respawn and once a second, as {@link #apply} does; the
     * frame itself is saved with the player and survives death like the implants.
     */
    public static void framePool(ServerPlayer player) {
        AccessoryPool.grow(player, "implant_frame", data(player).loadout.frame() ? Accessories.FRAME_POOL : 0);
    }

    /** Health share of a part, 1 when part health does not exist (no First Aid). */
    public static double healthFraction(BodyHealth body, BodyPart part) { return body == null ? 1.0 : body.fraction(part); }

    public static void apply(ServerPlayer player) { apply(player, ExileBody.health(player)); }

    /** Writes every installed implant's modifiers, scaled by the part's health in {@code body} (null: full health). */
    public static void apply(ServerPlayer player, BodyHealth body) {
        ImplantData d = data(player);
        var limbs = limbs(player);
        if (limbs.bits()==0 && d.loadout.isEmpty() && d.applied.isEmpty()) return;
        ImplantConfig cfg = ImplantSettings.rules();
        var tissue = cfg;
        double floor = ExileSkills.bonus(player, "cybernetics.implant_strength_floor");
        if (floor > 0) cfg = new ImplantConfig(cfg.strengthFloor() + floor, cfg.baseSlots(), cfg.frameSlots());
        Map<ResourceLocation, Wanted> wanted = new HashMap<>();
        boolean hardened = CyberneticsPerks.isHardenedShielded(player);
        for (BodyPart part : BodyPart.values()) {
            double strength = hardened ? 1.0 : cfg.strength(healthFraction(body, part));
            // Living tissue responds to injury, never to implant hardening or Cybernetics perks.
            double output = limbs.at(part).living() ? tissue.strength(healthFraction(body,part)) : strength;
            for (var effect : limbs.effects(part,output)) {
                var attribute = switch (effect.stat()) {
                    case ATTACK_SPEED -> Attributes.ATTACK_SPEED;
                    case MINING_SPEED -> Attributes.BLOCK_BREAK_SPEED;
                    case MOVEMENT_SPEED -> Attributes.MOVEMENT_SPEED;
                    case DAMAGE -> Attributes.ATTACK_DAMAGE;
                    case SAFE_FALL -> Attributes.SAFE_FALL_DISTANCE;
                    case REACH -> Attributes.BLOCK_INTERACTION_RANGE;
                    case ARMOR -> Attributes.ARMOR;
                    case KNOCKBACK -> Attributes.ATTACK_KNOCKBACK;
                    case JUMP -> Attributes.JUMP_STRENGTH;
                    case WATER -> Attributes.WATER_MOVEMENT_EFFICIENCY;
                    case SNEAK -> Attributes.SNEAKING_SPEED;
                    case GRAVITY -> Attributes.GRAVITY;
                    case BRACE -> Attributes.KNOCKBACK_RESISTANCE;
                    case OXYGEN -> Attributes.OXYGEN_BONUS;
                    case DREDGE -> Attributes.SUBMERGED_MINING_SPEED;
                    case STEP -> Attributes.STEP_HEIGHT;
                    case TERRAIN -> Attributes.MOVEMENT_EFFICIENCY;
                    case SWEEP -> Attributes.SWEEPING_DAMAGE_RATIO;
                };
                var op = switch (effect.stat()) {
                    case MOVEMENT_SPEED, ATTACK_SPEED, MINING_SPEED, JUMP, GRAVITY -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
                    default -> AttributeModifier.Operation.ADD_VALUE;
                };
                var id = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,
                        "limb/" + part.id() + "/" + effect.stat().name().toLowerCase(java.util.Locale.ROOT));
                wanted.put(id,new Wanted(attribute,new AttributeModifier(id,effect.amount(),op)));
            }
            if (limbs.at(part) == LimbState.Kind.MISSING) continue;
            int slot = 0;
            for (String item : d.loadout.at(part)) {
                ImplantSpec spec = ImplantTable.INSTANCE.spec(item);
                if (spec != null && !com.cybersicilian.exile_core.skills.FieldMedicine.asleep(player,part,slot)) collect(wanted, part, slot, spec, strength);
                slot++;
            }
        }
        // Drop what is no longer wanted first (a slot may now hold a different implant on another attribute).
        d.applied.entrySet().removeIf(e -> {
            Wanted w = wanted.get(e.getKey());
            if (w != null && w.attribute().equals(e.getValue())) return false;
            AttributeInstance inst = player.getAttribute(e.getValue());
            if (inst != null) inst.removeModifier(e.getKey());
            return true;
        });
        wanted.forEach((id, w) -> {
            AttributeInstance inst = player.getAttribute(w.attribute());
            if (inst == null) return;
            d.applied.put(id, w.attribute());
            AttributeModifier old = inst.getModifier(id);
            if (old == null || Math.abs(old.amount() - w.modifier().amount()) >= 1e-9 || old.operation() != w.modifier().operation()) {
                inst.addOrUpdateTransientModifier(w.modifier());
            }
        });
    }

    private record Wanted(Holder<Attribute> attribute, AttributeModifier modifier) {}

    private static void collect(Map<ResourceLocation, Wanted> wanted, BodyPart part, int slot, ImplantSpec spec, double strength) {
        int index = 0;
        for (Modifier m : spec.modifiersFor(part)) {
            ResourceLocation id = modifierId(part, slot, index++);
            BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.parse(m.attribute())).ifPresent(attribute -> wanted.put(id,
                    new Wanted(attribute, new AttributeModifier(id, m.amount() * strength, AttributeModifier.Operation.valueOf(m.op().name())))));
        }
    }
}
