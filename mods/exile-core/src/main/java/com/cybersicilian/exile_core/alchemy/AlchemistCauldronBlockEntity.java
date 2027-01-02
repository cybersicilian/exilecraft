package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.alchemy.AlchemyBrew;
import com.cybersicilian.exile.rules.alchemy.AlchemyCauldron;
import com.cybersicilian.exile.rules.alchemy.AlchemyMap;
import com.cybersicilian.exile.rules.alchemy.AlchemyRecipeCard;
import com.cybersicilian.exile.rules.alchemy.AlchemySkill;
import com.cybersicilian.exile.rules.alchemy.AlchemyStep;
import com.cybersicilian.exile.rules.alchemy.AlchemyXp;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile.rules.alchemy.AlchemySolver;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The Alchemist's Cauldron's state (Alchemy tab, the cauldron map): which base fills it, the steps taken (the brew
 * is rebuilt from them by the rules' replay, so saving them is saving the brew), who steers (their level and perks
 * are fixed for the brew), and bottling. Each player near it gets their own view of the map, fogged by their own
 * Alchemy level and elements ({@link CauldronFog}, #2931); nothing is broadcast to everyone.
 */
public class AlchemistCauldronBlockEntity extends BlockEntity implements KeepsState, com.cybersicilian.exile_core.cue.Tell,
        com.cybersicilian.exile_core.part.Moves {
    /** The pot's one move (#1842): it tips out and rights itself, once, when its rim is taken. */
    public static final int TIP = 0;
    private final com.cybersicilian.exile_core.part.PartState parts = new com.cybersicilian.exile_core.part.PartState(1);
    private String mapId;
    private boolean lava;
    private List<AlchemyStep> savedSteps = new ArrayList<>();
    private AlchemySkill.Brewer brewer = AlchemySkill.Brewer.of(1);
    private boolean brewerLocked;
    /** Who steered or repeated this brew: the apothecary's courier bottles it for them (#2675). */
    private java.util.UUID steersman;
    private boolean fromCard;
    private boolean dregsDrawn;
    private int vialsLeft = -1;
    private boolean xpPaid;
    private long seed;
    private long lastDropTick;
    /** Thirds of plain water left for the vanilla uses (bottles, washing); a full fill is three. */
    private int waterLevels;
    private AlchemyCauldron cauldron;
    /** Client only: what the renderer draws. */
    private CauldronView view = CauldronView.EMPTY;

    public AlchemistCauldronBlockEntity(BlockPos pos, BlockState state) {
        super(AlchemyRegistry.CAULDRON_BE.get(), pos, state);
    }

    public CauldronView view() { return view; }

    @Override
    public com.cybersicilian.exile_core.part.PartState parts() { return parts; }

    @Override
    public boolean triggerEvent(int part, int value) { return parts.event(this, part, value) || super.triggerEvent(part, value); }

    /** Tips the pot out: everything in it is gone, and those near see it go over and come back. */
    public void tip() {
        reset();
        parts.pulse(this, TIP);
    }

    public boolean hasLiquid() { return lava || mapId != null; }

    public boolean hasLava() { return lava; }

    /** A lava drip fills an empty vessel in one drop, as in vanilla. */
    public boolean fillLava() {
        if (hasLiquid()) return false;
        lava = true;
        changed();
        return true;
    }

    public boolean bottling() { return vialsLeft >= 0; }

    /** Doses still to bottle once bottling has begun, else -1. */
    int vialsLeft() { return vialsLeft; }

    public String mapId() { return mapId; }

    /** The rules' cauldron, rebuilt from the saved steps on first use. Null without liquid or without its map. */
    public AlchemyCauldron cauldron() {
        if (mapId == null) return null;
        if (cauldron == null) {
            AlchemyTables.MapEntry entry = AlchemyTables.map(mapId);
            if (entry == null) return null;
            cauldron = AlchemyCauldron.replay(map(entry), AlchemyEffects.CFG, brewer, savedSteps, AlchemyTables::ingredient);
        }
        return cauldron;
    }

    /** The base's map as this vessel reaches it: a clay cauldron only reaches the middle. */
    private AlchemyMap map(AlchemyTables.MapEntry entry) {
        return AlchemistCauldronBlock.vessel(getBlockState()).map(entry.map());
    }

    // --- actions (server) ------------------------------------------------------------------------------------

    /** {@code player} is unused since each viewer's fog is their own (#2931); kept for the callers' shape. */
    public boolean fill(AlchemyTables.MapEntry entry, ServerPlayer player) { return fill(entry); }

    boolean fill(AlchemyTables.MapEntry entry) {
        if (hasLiquid()) return false;
        reset();
        mapId = entry.map().id();
        waterLevels = WATER_FULL;
        seed = level == null ? 0 : level.getRandom().nextLong();
        changed();
        return true;
    }

    private String skimmed = "";
    private CompoundTag chalk = new CompoundTag();
    public CompoundTag chalk() { return chalk; }

    public boolean chart(boolean taste) {
        var c = cauldron();
        if (c == null || c.isSludge()) return false;
        var pos = c.marker();
        if (taste) {
            var node = c.map().nodes().stream().min(java.util.Comparator.comparingDouble(n -> n.pos().distance(c.marker())));
            if (node.isEmpty()) return false;
            pos = node.get().pos();
        }
        String key = taste ? "taste" : "mark";
        chalk.putFloat(key+"X", (float)pos.x());
        chalk.putFloat(key+"Y", (float)pos.y());
        chalk.putString(key+"Map",c.map().base());
        changed();
        return true;
    }

    public boolean skim() {
        if (bottling() || !skimmed.isEmpty() || cauldron() == null) return false;
        var result = cauldron().result().orElse(null);
        if (result == null || result.sludge() || result.effects().size() < 2) return false;
        skimmed = result.effects().stream().min(java.util.Comparator.comparingInt(AlchemyBrew.Effect::grade)
                .thenComparingDouble(AlchemyBrew.Effect::accuracy)).orElseThrow().id();
        changed();
        return true;
    }

    public void reset() {
        skimmed = "";
        chalk.remove("tasteMap");
        mapId = null;
        lava = false;
        savedSteps = new ArrayList<>();
        cauldron = null;
        brewerLocked = false;
        steersman = null;
        fromCard = false;
        dregsDrawn = false;
        vialsLeft = -1;
        xpPaid = false;
        waterLevels = 0;
        changed();
    }

    // --- the old cauldron's uses, on plain water ---------------------------------------------------------------

    public static final int WATER_FULL = 3;

    /** A filled iron bath is reusable just like a water cauldron. Clay and active brews are excluded. */
    public static boolean isWaterBath(net.minecraft.world.level.Level level, BlockPos pos) {
        return level.getBlockState(pos).is(AlchemyRegistry.CAULDRON.get())
                && level.getBlockEntity(pos) instanceof AlchemistCauldronBlockEntity bath
                && bath.waterLevels() > 0 && bath.plainWater();
    }

    /** Water with nothing added yet: it still serves as a cauldron of water (bottles, buckets, washing). */
    public boolean plainWater() {
        if (!"water".equals(mapId) || bottling()) return false;
        AlchemyCauldron c = cauldron();
        return c != null && c.isEmpty();
    }

    public int waterLevels() { return waterLevels; }

    /** Takes a third of the plain water; the last third empties the cauldron. */
    public void drawWater() {
        waterLevels--;
        if (waterLevels <= 0) reset();
        else changed();
    }

    /** Fills plain water back to the brim (a water bucket); false when it is already full. */
    public boolean topUp() {
        if (!plainWater() || waterLevels >= WATER_FULL) return false;
        waterLevels = WATER_FULL;
        changed();
        return true;
    }

    /** Pours a bottle of water in: fills an empty cauldron a third, or tops plain water up. False when full or brewing. */
    public boolean pourWater(AlchemyTables.MapEntry water, ServerPlayer player) {
        if (!hasLiquid()) {
            fill(water, player);
            waterLevels = 1;
            changed();
            return true;
        }
        if (!plainWater() || waterLevels >= WATER_FULL) return false;
        waterLevels++;
        changed();
        return true;
    }

    /** Fixes the steersman's level and perks for this brew at its first step, so replays stay exact. */
    private AlchemyCauldron steer(ServerPlayer player) {
        if (!brewerLocked) {
            brewer = AlchemyPlayers.brewer(player);
            brewerLocked = true;
            steersman = player.getUUID();
            cauldron = null;
        }
        return cauldron();
    }

    private Component blocked() {
        if (!hasLiquid() || lava) return Component.translatable("exile_core.alchemy.no_base");
        if (bottling()) return Component.translatable("exile_core.alchemy.bottling");
        if (cauldron() != null && cauldron().isSludge()) return Component.translatable("exile_core.alchemy.sludged");
        return null;
    }

    public Component addIngredient(ServerPlayer player, AlchemyTables.Ingredient ing, float grind) {
        Component b = blocked();
        if (b != null) return b;
        AlchemyCauldron c = steer(player);
        if (c == null) return Component.translatable("exile_core.alchemy.no_base");
        c.add(ing.rules(), grind);
        if (ing.rules().element() != null) AlchemyEffects.data(player).elements().add(ing.rules().element());
        changed();
        return null;
    }

    /** Adds a distilled essence ({@code alchemy.essences}, #1819): straight-line displacement with no side drift. */
    public Component addEssence(ServerPlayer player, AlchemyTables.Ingredient ing) {
        Component b = blocked();
        if (b != null) return b;
        AlchemyCauldron c = steer(player);
        if (c == null) return Component.translatable("exile_core.alchemy.no_base");
        c.addEssence(ing.rules());
        if (ing.rules().element() != null) AlchemyEffects.data(player).elements().add(ing.rules().element());
        changed();
        return null;
    }

    public Component stir(ServerPlayer player) {
        Component b = blocked();
        if (b != null) return b;
        AlchemyCauldron c = steer(player);
        AlchemyCauldron.StirOutcome out = c.stir();
        if (out == AlchemyCauldron.StirOutcome.MOVED || out == AlchemyCauldron.StirOutcome.SLUDGE)
            Beats.beat(player, WorkBeat.STIR, "apothecary");
        changed();
        return switch (out) {
            case NO_PATH -> Component.translatable("exile_core.alchemy.no_path");
            case AT_EDGE -> Component.translatable("exile_core.alchemy.at_edge");
            case SLUDGE -> Component.translatable("exile_core.alchemy.curdled");
            case MOVED -> null;
        };
    }

    /** Reverse-stirs along the queued path ({@code alchemy.counter_stir}, #1819). */
    public Component counterStir(ServerPlayer player) {
        Component b = blocked();
        if (b != null) return b;
        AlchemyCauldron c = steer(player);
        AlchemyCauldron.StirOutcome out = c.counterStir();
        if (out == AlchemyCauldron.StirOutcome.MOVED || out == AlchemyCauldron.StirOutcome.SLUDGE)
            Beats.beat(player, WorkBeat.STIR, "apothecary");
        changed();
        return switch (out) {
            case NO_PATH -> Component.translatable("exile_core.alchemy.no_path");
            case AT_EDGE -> Component.translatable("exile_core.alchemy.at_edge");
            case SLUDGE -> Component.translatable("exile_core.alchemy.curdled");
            case MOVED -> null;
        };
    }

    public Component ladle(ServerPlayer player) {
        Component b = blocked();
        if (b != null) return b;
        AlchemyCauldron.StirOutcome out = steer(player).ladle();
        if (out == AlchemyCauldron.StirOutcome.MOVED || out == AlchemyCauldron.StirOutcome.SLUDGE)
            Beats.beat(player, WorkBeat.POUR, "apothecary");
        changed();
        return out == AlchemyCauldron.StirOutcome.SLUDGE ? Component.translatable("exile_core.alchemy.curdled") : null;
    }

    public Component salt(ServerPlayer player, AlchemyTables.Salt salt) {
        Component b = blocked();
        if (b != null) return b;
        AlchemyCauldron.StirOutcome out = steer(player).salt(salt.id(), salt.degrees());
        changed();
        return out == AlchemyCauldron.StirOutcome.SLUDGE ? Component.translatable("exile_core.alchemy.curdled") : null;
    }

    public Component heat(ServerPlayer player) {
        Component b = blocked();
        if (b != null) return b;
        if (level == null || !AlchemistCauldronBlock.heated(level, worldPosition)) return Component.translatable("exile_core.alchemy.no_fire");
        AlchemyCauldron.HeatResult r = steer(player).heat();
        if (r.outcome() == AlchemyCauldron.HeatOutcome.HEATING || r.outcome() == AlchemyCauldron.HeatOutcome.BREWED)
            Beats.beat(player, WorkBeat.PUMP, "apothecary");
        changed();
        return switch (r.outcome()) {
            case NOTHING -> Component.translatable("exile_core.alchemy.heat_nothing");
            case HEATING -> Component.translatable("exile_core.alchemy.heating",
                    Component.translatable("exile_core.alchemy.effect." + r.nodeId()), r.progress(), AlchemyEffects.CFG.heatPumps());
            case BREWED -> r.blended().isEmpty()
                    ? Component.translatable("exile_core.alchemy.brewed", Component.translatable("exile_core.alchemy.effect." + r.nodeId()))
                    : Component.translatable("exile_core.alchemy.brewed_blend", Component.translatable("exile_core.alchemy.effect." + r.nodeId()),
                            blendNames(r.blended()));
            case FULL -> Component.translatable("exile_core.alchemy.full");
            case SLUDGE -> Component.translatable("exile_core.alchemy.sludged");
        };
    }

    /** The blended effects' names, joined for the bellows' message. */
    private static Component blendNames(List<String> ids) {
        net.minecraft.network.chat.MutableComponent out = Component.empty();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) out.append(", ");
            out.append(Component.translatable("exile_core.alchemy.effect." + ids.get(i)));
        }
        return out;
    }

    /** What container this brew bottles into, or null when nothing is brewed. */
    public BrewKind brewKind() {
        AlchemyCauldron c = cauldron();
        if (c == null) return null;
        return c.result().map(AlchemyBrew::kind).orElse(null);
    }

    /**
     * Fills one vial (or flask body). The first vial pays the brew's Alchemy XP and writes its nodes into the
     * Ledger; the last empties the cauldron.
     */
    public ItemStack bottle(ServerPlayer player) {
        AlchemyCauldron c = cauldron();
        if (c == null) return ItemStack.EMPTY;
        Optional<AlchemyBrew> result = c.result();
        if (result.isEmpty()) return ItemStack.EMPTY;
        AlchemyBrew brew = result.get();
        if (!skimmed.isEmpty()) {
            var kept = brew.effects().stream().filter(e -> !e.id().equals(skimmed)).toList();
            if (kept.isEmpty()) return ItemStack.EMPTY;
            brew = new AlchemyBrew(brew.mapId(), brew.kind(), kept, brew.sludge(), brew.masterwork(), brew.lasting());
        }
        if (!bottling()) {   // a formed great cauldron's vat bottles three batches (#2302)
            vialsLeft = AlchemyPlayers.vialsPerBrew(player) * (level == null ? 1 : GreatCauldron.batch(level, worldPosition));
        }
        if (!xpPaid) {
            AlchemyXp.Source src = fromCard ? AlchemyXp.Source.RECIPE_CARD : AlchemyXp.Source.HAND;
            Set<String> ledger = AlchemyEffects.data(player).ledger();
            double xp = AlchemyXp.brew(brew, c.map(), ledger, src, AlchemyEffects.CFG);
            ExileXp.award(player, Skill.ALCHEMY, xp);
            if (!brew.sludge()) for (AlchemyBrew.Effect e : brew.effects()) {
                if (ledger.add(e.id())) ExileHints.fire(player, "exile_core:brew", e.id());   // an effect never brewed before
            }
            RememberedBrews.brewed(player, c);   // #1220: never steered twice
            xpPaid = true;
        }
        int charges = brew.kind() == BrewKind.FLASK ? AlchemyPlayers.flaskCharges(player, baseCharges(brew)) : 0;
        // the apothecary's tier caps the potency bottled (#2134)
        AlchemyBrew held = level == null ? brew : ApothecaryTier.capped(brew, ApothecaryTier.cap(level, worldPosition, player));
        ItemStack out = vessel(held, c.map().id(), charges, seed + vialsLeft);
        if (!out.isEmpty() && !brew.sludge() && level != null && GreatCauldron.machineOf(level, worldPosition).isPresent())
            com.cybersicilian.exile_core.progress.OperatorCredit.award(player, "exile_core:great_cauldron");
        vialsLeft--;
        if (vialsLeft <= 0) reset();
        else changed();
        return out;
    }

    /** A flask's charges before the brewer's perks: its first effect's, else 3. */
    static int baseCharges(AlchemyBrew brew) {
        AlchemyTables.EffectSpec spec = AlchemyTables.effect(brew.effects().get(0).id());
        return spec == null ? 3 : spec.charges();
    }

    /**
     * One filled vessel of {@code brew} from a pot of base {@code mapId}: a vial, a coating vial, or a flask holding
     * {@code charges}. The cauldron's bottling and the basin's ({@link BasinBrews}) both fill through here.
     */
    static ItemStack vessel(AlchemyBrew brew, String mapId, int charges, long seed) {
        List<AlchemyComponents.BrewEffect> effects = new ArrayList<>();
        for (AlchemyBrew.Effect e : brew.effects()) effects.add(new AlchemyComponents.BrewEffect(e.id(), e.grade(), (float) e.accuracy()));
        AlchemyComponents.Brew data = new AlchemyComponents.Brew(brew.kind().id(), mapId, effects, brew.sludge(),
                brew.masterwork(), List.of(), charges, charges, seed, (float) brew.lasting());
        ItemStack out = new ItemStack(switch (brew.kind()) {
            case FLASK -> AlchemyRegistry.FLASK.get();
            case DRAUGHT -> AlchemyRegistry.DRAUGHT.get();
            case COATING -> AlchemyRegistry.COATING_VIAL.get();
        });
        out.set(AlchemyRegistry.BREW.get(), data);
        return out;
    }

    /** Writes a recipe card of the current brew, or empty when there is none to write (nothing brewed, or sludge). */
    public ItemStack writeCard() {
        AlchemyCauldron c = cauldron();
        if (c == null) return ItemStack.EMPTY;
        return AlchemyRecipeCard.of(c).map(RecipeCardItem::stack).orElse(ItemStack.EMPTY);
    }

    /** One starter per hand-steered batch. A repeat may never fund another repeat. */
    ItemStack drawDregs() {
        if (dregsDrawn || fromCard || bottling()) return ItemStack.EMPTY;
        ItemStack card = writeCard();
        if (!card.has(AlchemyRegistry.CARD.get())) return ItemStack.EMPTY;
        dregsDrawn = true;
        changed();
        return card;
    }

    /** Repeats a recipe card by hand (see {@link #repeat}). */
    public Component repeatCard(ServerPlayer player, AlchemyComponents.Card card) {
        return repeatCard(player, card, false);
    }

    Component repeatCard(ServerPlayer player, AlchemyComponents.Card card, boolean starter) {
        try {
            return repeat(player, RecipeCardItem.read(card), starter);
        } catch (IllegalArgumentException e) {
            return Component.translatable("exile_core.alchemy.card_unreadable");
        }
    }

    /**
     * The brew map is its own gauge, so a hot pot shows no dial. A cold one with something in it shows the heat dial at
     * zero with a campfire in its face (#2677): fire is otherwise only checked when the bellows are pumped.
     */
    @Override
    public com.cybersicilian.exile_core.cue.Tell.Dial dial() {
        if (level == null || !hasLiquid() || bottling() || AlchemistCauldronBlock.heated(level, worldPosition)) return null;
        return com.cybersicilian.exile_core.cue.Tell.Dial.of(com.cybersicilian.exile_core.cue.Cue.Gauge.HEAT, 0,
                new ItemStack(net.minecraft.world.item.Items.CAMPFIRE));
    }

    /**
     * What to do next, read while a player looks (docs/diegetic-tells.md, layers 2 and 3): fill it with water, add an
     * ingredient, stir with the paddle, bottle it. A cauldron is no station, so it says so itself.
     */
    @Override
    public com.cybersicilian.exile_core.work.Step next() {
        if (!hasLiquid()) return com.cybersicilian.exile_core.work.Step.Load.of("water",
                s -> s.is(net.minecraft.world.item.Items.WATER_BUCKET), new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET));
        if (bottling()) return new com.cybersicilian.exile_core.work.Step.Take(new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE));
        if (fresh()) return com.cybersicilian.exile_core.work.Step.Load.of("ingredient", s -> !s.isEmpty());
        AlchemyCauldron c = cauldron();
        if (c != null && !c.isSludge() && c.catching().isPresent())   // on an effect not yet brewed: pump the bellows (#2627)
            return new com.cybersicilian.exile_core.work.Step.Stroke("bellows", s -> s.is(AlchemyRegistry.BELLOWS.get()),
                    List.of(new ItemStack(AlchemyRegistry.BELLOWS.get())));
        return new com.cybersicilian.exile_core.work.Step.Stroke(s -> s.is(AlchemyRegistry.PADDLE.get()),
                List.of(new ItemStack(AlchemyRegistry.PADDLE.get())));
    }

    /** Whether nothing has gone in yet: a recipe can be followed here. */
    public boolean fresh() {
        AlchemyCauldron c = cauldron();
        return c != null && c.isEmpty() && !bottling();
    }

    /** Who steered or repeated the brew; the apothecary's courier bottles for them (#2675). Null before a step. */
    public java.util.UUID steersman() { return steersman; }

    /** Repeated from a card or memory, so finished as it stands. */
    public boolean fromCard() { return fromCard; }

    /** The courier's bucket (#2675): an empty pot filled to the brim with water; false when it holds something. */
    public boolean fillWater() {
        AlchemyTables.MapEntry water = AlchemyTables.map("water");
        return water != null && fill(water, null);
    }

    /** A fan's pump of the bellows (#2675): {@link #heat} on a brew someone steers, over a fire; null when it can't. */
    public AlchemyCauldron.HeatResult pump() {
        if (!brewerLocked || blocked() != null || level == null || !AlchemistCauldronBlock.heated(level, worldPosition)) return null;
        if (cauldron() == null) return null;
        AlchemyCauldron.HeatResult r = cauldron().heat();
        changed();
        return r;
    }

    /**
     * Repeats a recipe by hand, from a card or from the player's memory (#1220): takes its ingredients and salts from
     * the inventory, then from the apothecary's shelves ({@link Apothecary}, #1184), and replays its steps. Null when
     * it brewed; otherwise why not. A card that no longer makes what it says is re-solved first ({@link #resolved}).
     */
    public Component repeat(ServerPlayer player, AlchemyRecipeCard card) {
        return repeat(player, card, false);
    }

    private Component repeat(ServerPlayer player, AlchemyRecipeCard card, boolean starter) {
        AlchemyRecipeCard rc = card.mapId().equals(mapId) ? resolved(player, card) : card;
        if (!hasLiquid() || lava) return Component.translatable("exile_core.alchemy.no_base");
        if (!rc.mapId().equals(mapId)) return Component.translatable("exile_core.alchemy.card_wrong_base",
                Component.translatable("exile_core.alchemy.map." + rc.mapId()));
        if (!fresh()) return Component.translatable("exile_core.alchemy.card_needs_fresh");
        if (level == null || !AlchemistCauldronBlock.heated(level, worldPosition)) return Component.translatable("exile_core.alchemy.no_fire");
        AlchemyPlayers.Needs needs = AlchemyPlayers.needs(rc, starter);
        if (needs.unknown() != null) return Component.translatable("exile_core.alchemy.card_unknown", needs.unknown());
        AlchemyCauldron trial = trial(player, rc);
        if (trial == null) return Component.translatable("exile_core.alchemy.card_failed");
        List<IItemHandler> shelves = Apothecary.shelves(level, worldPosition);   // the room's reagent shelves (#1184)
        if (!Apothecary.carries(player, needs, shelves)) return Component.translatable("exile_core.alchemy.card_missing");
        if (!player.getAbilities().instabuild) Apothecary.take(player, needs, shelves);
        brewer = trial.brewer();
        brewerLocked = true;
        steersman = player.getUUID();
        cauldron = trial;
        fromCard = true;
        changed();
        return null;
    }

    private AlchemyCauldron trial(ServerPlayer player, AlchemyRecipeCard card) {
        AlchemyTables.MapEntry entry = AlchemyTables.map(mapId);
        if (entry == null || !card.mapId().equals(mapId)) return null;
        var result = card.repeat(map(entry), AlchemyEffects.CFG, AlchemyPlayers.brewer(player), AlchemyTables::ingredient);
        return card.matches(result) ? result : null;
    }

    boolean canRepeat(ServerPlayer player, AlchemyRecipeCard card) {
        return level != null && fresh() && AlchemistCauldronBlock.heated(level, worldPosition)
                && trial(player, card) != null;
    }

    /**
     * The recipe to follow here: the card itself if it still makes what it says on this pot, else the card re-solved
     * (#1219, design call 7: paths changed when reagents began to move the brew up or down, and a discovery is never
     * lost). The re-solved card may ask for other herbs, so it is what the inventory is checked against.
     */
    public AlchemyRecipeCard resolved(ServerPlayer player, AlchemyRecipeCard rc) {
        AlchemyTables.MapEntry entry = AlchemyTables.map(rc.mapId());
        if (entry == null) return rc;
        return AlchemySolver.resolve(rc, map(entry), AlchemyEffects.CFG, AlchemyPlayers.brewer(player), AlchemyTables.ingredientRules());
    }

    /** A dropped item counts once every half second, so a dropped stack goes in one at a time. */
    boolean takeDrop(long now) {
        if (now - lastDropTick < 10) return false;
        lastDropTick = now;
        return true;
    }

    /** Saves, and sends each nearby player their own view (never one view to all: #2931). */
    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) CauldronFog.sync(this);
    }

    // --- saving ----------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("chalk",chalk.copy());
        tag.putString("skimmed",skimmed);
        if (lava) { tag.putBoolean("lava", true); return; }
        if (mapId == null) return;
        tag.putString("map", mapId);
        ListTag steps = new ListTag();
        for (String s : AlchemyStep.encodeAll(cauldron != null ? cauldron.steps() : savedSteps)) steps.add(StringTag.valueOf(s));
        tag.put("steps", steps);
        CompoundTag b = new CompoundTag();
        b.putInt("level", brewer.level());
        b.putBoolean("steady", brewer.steadyPaddle());
        b.putBoolean("lore", brewer.compoundLore());
        b.putInt("limit", brewer.recordedLimit());
        b.putDouble("catch", brewer.catchBonus());
        b.putDouble("strength", brewer.strength());
        b.putBoolean("ward", brewer.curdleWard());
        b.putBoolean("centre", brewer.wideCentre());
        b.putBoolean("locked", brewerLocked);
        tag.put("brewer", b);
        if (steersman != null) tag.putUUID("steersman", steersman);
        tag.putBoolean("card", fromCard);
        tag.putBoolean("dregs", dregsDrawn);
        tag.putInt("vials", vialsLeft);
        tag.putBoolean("paid", xpPaid);
        tag.putLong("seed", seed);
        tag.putInt("water", waterLevels);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        chalk = tag.getCompound("chalk").copy();
        skimmed = tag.getString("skimmed");
        if (tag.contains("view")) {
            view = CauldronView.read(tag.getCompound("view"));
            return;
        }
        lava = tag.getBoolean("lava");
        mapId = tag.contains("map") ? tag.getString("map") : null;
        savedSteps = new ArrayList<>();
        ListTag steps = tag.getList("steps", Tag.TAG_STRING);
        List<String> enc = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) enc.add(steps.getString(i));
        try {
            savedSteps = AlchemyStep.decodeAll(enc);
        } catch (IllegalArgumentException e) {
            savedSteps = new ArrayList<>();
        }
        CompoundTag b = tag.getCompound("brewer");
        brewer = new AlchemySkill.Brewer(Math.max(1, b.getInt("level")), b.getBoolean("steady"), b.getBoolean("lore"),
                b.getDouble("catch"), b.getDouble("strength"),   // absent before #744: 0, no bonus
                b.getBoolean("ward"), b.getBoolean("centre"),
                b.contains("limit") ? b.getInt("limit") : !savedSteps.isEmpty() && !b.getBoolean("lore")
                        ? AlchemyEffects.CFG.maxEffects() : 0);   // preserve the exact legacy brew in progress
        brewerLocked = b.getBoolean("locked");
        steersman = tag.hasUUID("steersman") ? tag.getUUID("steersman") : null;
        fromCard = tag.getBoolean("card");
        dregsDrawn = tag.getBoolean("dregs");
        vialsLeft = tag.contains("vials") ? tag.getInt("vials") : -1;
        xpPaid = tag.getBoolean("paid");
        seed = tag.getLong("seed");
        waterLevels = tag.contains("water") ? tag.getInt("water") : WATER_FULL;   // old saves' view* keys are ignored (#2931)
        cauldron = null;
    }

    /** The chunk's own copy, sent before any player is known: a stranger's view; each player's own follows. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return CauldronFog.wrap(this, CauldronFog.Viewer.STRANGER);
    }

    /** None: a block update must not broadcast one player's view to all ({@link CauldronFog#sync} sends each their own). */
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return null; }
}
