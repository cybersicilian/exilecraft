package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.compat.guns.NtglPerks;
import com.cybersicilian.exile_core.compat.guns.Firearms;
import com.cybersicilian.exile_core.event.CombatEvents;
import java.util.function.Predicate;
import java.util.function.Consumer;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Gun fittings live on the assembled weapon. Consumable treatments move to the round when it leaves. */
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

    public static final String CHOKE_KEY = "exile_choke_bore",
            TWIN_KEY = "exile_twin_barrel",
            HAND_CANNON_KEY = "exile_hand_cannon",
            CLOCKWORK_KEY = "exile_clockwork_feed",
            MANY_LOCK_KEY = "exile_many_lock",
            PAPER_KEY = "exile_paper_cartridge",
            METAL_KEY = "exile_metal_round",
            LOAD_KEY = "exile_powder_load",
            COATED_KEY = "exile_coated_round",
            RESONANT_KEY = "exile_resonant_round";

    public static final String WIND = "exile_wind";
    private static Predicate<ItemStack> roughLock = s -> false;
    private static Consumer<ItemStack> extraWear = s -> {};

    public static void lockCheck(Predicate<ItemStack> rough, Consumer<ItemStack> wear) {
        roughLock = rough;
        extraWear = wear;
    }

    public static void wear(ItemStack gun) { extraWear.accept(gun); }

    public static boolean checked(ItemStack gun) { return marked(gun,"tested"); }

    static boolean supported(ItemStack gun) {
        return Firearms.supported(gun);
    }

    static boolean inspect(PerkAction c) {
        var gun = c.h;
        var info = new java.util.StringJoiner(" · ");
        if (gun.isDamageableItem()) info.add(Math.max(0,gun.getMaxDamage()-gun.getDamageValue())+" wear left");
        if (marked(gun,"jam")) info.add("Fouled");
        if (marked(gun,"half")) info.add("Half cock");
        if (checked(gun)) info.add("Tested");
        if (FieldShots.primed(gun)) info.add("Primed");
        var settings = tag(gun);
        if (settings.getBoolean(CLOCKWORK_KEY)) info.add(settings.getInt(WIND)+" turns");
        if (settings.contains(TWIN_KEY)) info.add(settings.getBoolean(TWIN_KEY) ? "Volley" : "Single");
        if (settings.getBoolean(MANY_LOCK_KEY)) info.add("Many Lock");
        if (settings.getBoolean(AlongsidePerks.SAFETY)) info.add("Safety Catch");
        if (settings.contains(CHOKE_KEY)) info.add(settings.getString(CHOKE_KEY));
        if (settings.contains(LOAD_KEY)) info.add(settings.getString(LOAD_KEY));
        if (settings.contains(METAL_KEY)) info.add(settings.getString(METAL_KEY));
        if (settings.contains(COATED_KEY)) info.add("Coated");
        if (settings.contains(RESONANT_KEY)) info.add(settings.getString(RESONANT_KEY));
        info.add(Firearms.contents(c.p,gun));
        return c.say(info.toString());
    }

    static boolean dryFire(PerkAction c) {
        var gun = c.h;
        boolean worn = gun.isDamageableItem() && gun.getDamageValue() >= gun.getMaxDamage();
        boolean wet = Firearms.wetRisk(c.p,gun);
        boolean rough = roughLock.test(gun);
        boolean dirty = marked(gun,"jam");
        if (!worn && rough) mark(gun,"tested","1");
        sound(c.p,SoundEvents.DISPENSER_FAIL,worn || wet || dirty ? .5f : 1.6f);
        if (worn) return c.say("Worn through · mend the barrel");
        return c.say((rough ? "Rough lock set for one shot" : "Lock sound")
                + (wet ? " · Wet misfire risk" : "") + (dirty ? " · Fouled" : ""));
    }

    private GunsmithingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(GunsmithingPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(GunsmithingPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(GunsmithingPerks::onStacked);
        GunsmithShots.init();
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

    /** Loads: cycles powder charge light -> heavy -> standard -> light and returns the new load. */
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

    /** Metal Rounds: resolves a supported metal from an ingot. */
    public static String metalTraitOf(ItemStack metal) {
        if (!metal.is(Tags.Items.INGOTS)) return "";
        String path = BuiltInRegistries.ITEM.getKey(metal.getItem()).getPath();
        for (String id : java.util.List.of("iron","copper","steel","gold","lead","silver"))
            if (path.equals(id+"_ingot") || path.equals("ingot_"+id)) return id;
        return "";
    }

    public static boolean isFirearm(ItemStack stack) {
        return stack.is(Items.CROSSBOW) || CombatEvents.isGun(stack) || FieldShots.ntgl() && NtglPerks.weapon(stack);
    }

    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        if (!HandCosts.stock(held)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);

        // 1. Choke Bore: sneak-use a firearm on an anvil/bench to toggle tight vs wide choke
        if (!allowed(p,pos) || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(level,pos,p)) return;
        if (supported(held) && (name(held).equals("shotgun") || name(held).equals("blunderbuss")) && isGunBench(state) && ExileSkills.has(p, CHOKE_BORE)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            String mode = toggleChoke(held);
            p.displayClientMessage(Component.literal("Choke · "+mode),true);
            level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7F, "tight".equals(mode) ? 1.3F : 0.9F);
            ExileXp.awardFirst(p, Skill.named("gunsmithing"), 4.0, "choke:" + mode);
            return;
        }

        // 2. Hand Cannon: sneak-use a fire charge on an anvil while carrying an iron block/cannon blank to forge a Hand Cannon
        if (held.is(Items.FIRE_CHARGE) && !held.has(DataComponents.CUSTOM_DATA)
                && (isGunBench(state) || HandStations.side(state, e.getFace(), StationKind.ENGINEERING_BENCH))) {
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

    }

    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand()!=InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p) || !isHandCannon(e.getItemStack())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        GunsmithShots.fireCannon(p,e.getItemStack());
    }

    private static int findCannonBlank(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().items.size(); i++) {
            ItemStack s = p.getInventory().items.get(i);
            if (HandCosts.stock(s) && !s.has(DataComponents.BLOCK_ENTITY_DATA) && !s.has(DataComponents.CONTAINER)
                    && (s.is(Items.IRON_BLOCK) || name(s).equals("cannon_blank"))) return i;
        }
        return -1;
    }

    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p)) return;
        var gun = e.getStackedOnItem();
        var mat = e.getCarriedItem();
        if (!HandCosts.stock(mat) || !HandCosts.stock(gun) || !supported(gun) || gun.getCount() != 1
                || com.cybersicilian.exile_core.gear.BrokenGear.isBroken(gun)) return;
        var settings = tag(gun);
        String key;
        if ((mat.is(Tags.Items.INGOTS_IRON) || name(mat).equals("gun_barrel"))
                && !settings.contains(TWIN_KEY) && Firearms.canTwin(p,gun)) {
            key = TWIN_KEY;
        } else if (isClockworkPart(mat) && !settings.contains(CLOCKWORK_KEY)) {
            key = CLOCKWORK_KEY;
        } else if (mat.is(Items.FLINT_AND_STEEL) && !com.cybersicilian.exile_core.gear.BrokenGear.isBroken(mat)
                && !settings.contains(MANY_LOCK_KEY) && Firearms.multiple(p,gun)) {
            key = MANY_LOCK_KEY;
        } else if (mat.is(Items.GUNPOWDER) && !marked(mat,"corned")) {
            var load = cycleLoad(gun);
            p.displayClientMessage(Component.literal("Load · "+load),true);
            key = LOAD_KEY;
        } else return;
        e.setCanceled(true);
        if (!LOAD_KEY.equals(key)) CustomData.update(DataComponents.CUSTOM_DATA,gun,t -> {
            t.putBoolean(key,true);
            if (key.equals(CLOCKWORK_KEY)) t.putInt(WIND, turns(0, has(p, CLOCKWORK_FEED)));
        });
        if (LOAD_KEY.equals(key)) HandCosts.reagent(p, mat, LOADS);
        else mat.consume(1, p);
        e.getSlot().setChanged();
        if (!LOAD_KEY.equals(key)) ExileXp.awardFirst(p,Skill.GUNSMITHING,6,"fit:"+key+":"+name(gun));
        sound(p,SoundEvents.ANVIL_USE,1.1f);
    }

    /** Anyone can wind the spring fully. A practiced hand gets there in one turn. */
    static int turns(int current, boolean practiced) {
        return practiced ? 3 : Math.clamp((long) current + 1, 1, 3);
    }

    static void actions() {
        add("gunsmithing.swivel_mount", "a long gun and a wall, fence, boat or cart", "Brace the gun on the support. Stay within three blocks or ride the same vehicle for steadier shots. Repeat to release.",
                GunsmithShots::canBrace,GunsmithShots::brace);
        recipe("gunsmithing.twin_barrel", "a repeating gun and an iron ingot or spare barrel", "Right-click the gun with the fitting in your pack. Switch between singles and pairs. A pair spends two rounds.",
                c -> supported(c.h) && tag(c.h).contains(TWIN_KEY), c -> {
                    boolean paired = !tag(c.h).getBoolean(TWIN_KEY);
                    CustomData.update(DataComponents.CUSTOM_DATA,c.h,t -> t.putBoolean(TWIN_KEY,paired));
                    return c.say(paired ? "Volley" : "Single");
                });
        recipe("gunsmithing.clockwork_feed", "a gun fitted with a clock and matching ammunition", "Right-click the gun with a clock in your pack. Each turn stores one top-up, up to three. With practice one turn fills the spring.",
                c -> supported(c.h) && tag(c.h).getBoolean(CLOCKWORK_KEY) && tag(c.h).getInt(WIND) < 3, c -> {
                    int turns = turns(tag(c.h).getInt(WIND), has(c.p, CLOCKWORK_FEED));
                    CustomData.update(DataComponents.CUSTOM_DATA, c.h, t -> t.putInt(WIND, turns));
                    return c.say("Wound · " + turns);
                });
        recipe("gunsmithing.many_lock", "a two-ammo gun, flint and steel and a different round off hand", "Right-click the gun with flint and steel in your pack. With at most one round loaded, exchange it for the other type in your off hand.",
                c -> supported(c.h) && tag(c.h).getBoolean(MANY_LOCK_KEY) && Firearms.canSwap(c.p,c.h,c.o),
                c -> Firearms.swap(c.p,c.h,c.o));
        recipe("gunsmithing.paper_cartridges", "a gun, a matching round off hand and paper in your pack", "Spend one paper to chamber the round immediately. A wrapped cartridge needs no extra paper.",
                c -> supported(c.h) && Firearms.canWrap(c.p,c.h,c.o), c -> Firearms.wrap(c.p,c.h,c.o));
        recipe("gunsmithing.metal_rounds", "a loaded gun and an iron, copper, gold, silver, lead or steel ingot", "Tip the next shot with the off-hand ingot. Iron slows, copper adds damage, gold reveals, silver hurts undead, lead pushes and steel weakens.",
                GunsmithShots::canTip,GunsmithShots::tip);
        recipe("gunsmithing.coated_rounds", "a loaded gun and a potion off hand", "Dose your next projectile with one potion. The first enemy hit receives its effects. You keep the empty bottle.",
                GunsmithShots::canCoat,GunsmithShots::coat);
        recipe("gunsmithing.resonant_rounds", "a loaded gun, a crystal chip off hand and a resonance bench", "At an amethyst block or arcane bench, bind the chip to the next projectile. Its first hit releases the school’s shard spell.",
                GunsmithShots::canTune,GunsmithShots::tune);
    }

    static boolean isClockworkPart(ItemStack stack) {
        if (stack.is(Items.CLOCK)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("cogwheel") || path.contains("clockwork") || path.contains("brass_ingot") || path.contains("spring");
    }

    static boolean isGunBench(BlockState s) {
        if (HandStations.anvil(s) || s.is(Blocks.SMITHING_TABLE)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("assembly") || path.contains("gun_bench") || path.contains("workbench");
    }

    static boolean isResonanceBench(BlockState s) {
        if (s.is(Blocks.AMETHYST_BLOCK) || EnchantingPerks.arcanaBench(s) || CraftingStumpBlock.kind(s) == StationKind.HEARTBLOOD_ALTAR) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("reson") || path.contains("arcana") || path.contains("harmonizer");
    }
}
