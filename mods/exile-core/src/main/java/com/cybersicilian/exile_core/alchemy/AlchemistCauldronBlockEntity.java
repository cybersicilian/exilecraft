package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.alchemy.AlchemyBrew;
import com.cybersicilian.exile.rules.alchemy.AlchemyCauldron;
import com.cybersicilian.exile.rules.alchemy.AlchemyFog;
import com.cybersicilian.exile.rules.alchemy.AlchemyMap;
import com.cybersicilian.exile.rules.alchemy.AlchemyRecipeCard;
import com.cybersicilian.exile.rules.alchemy.AlchemySkill;
import com.cybersicilian.exile.rules.alchemy.AlchemyStep;
import com.cybersicilian.exile.rules.alchemy.AlchemyXp;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile.rules.alchemy.AlchemySolver;
import com.cybersicilian.exile.rules.alchemy.Vec2;
import com.cybersicilian.exile.rules.alchemy.Vec3;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The Alchemist's Cauldron's state (Alchemy tab, the cauldron map): which base fills it, the steps taken (the brew
 * is rebuilt from them by the rules' replay, so saving them is saving the brew), who steers (their level and perks
 * are fixed for the brew), and bottling. The client gets only a view of the map, already fogged for the steersman.
 */
public class AlchemistCauldronBlockEntity extends BlockEntity implements KeepsState, com.cybersicilian.exile_core.cue.Tell {
    private String mapId;
    private List<AlchemyStep> savedSteps = new ArrayList<>();
    private AlchemySkill.Brewer brewer = AlchemySkill.Brewer.of(1);
    private boolean brewerLocked;
    /** Who steered or repeated this brew: the apothecary's courier bottles it for them (#2675). */
    private java.util.UUID steersman;
    private boolean fromCard;
    private int vialsLeft = -1;
    private boolean xpPaid;
    private long seed;
    private int viewerLevel = 1;
    private final Set<String> viewerElements = new LinkedHashSet<>();
    /** Brew-map patches the steersman's isolated elements clear (#1122: where each element's salt lands). */
    private final List<Vec2> viewerPatches = new ArrayList<>();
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

    public boolean hasLiquid() { return mapId != null; }

    public boolean bottling() { return vialsLeft >= 0; }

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

    public boolean fill(AlchemyTables.MapEntry entry, ServerPlayer player) {
        if (hasLiquid()) return false;
        reset();
        mapId = entry.map().id();
        waterLevels = WATER_FULL;
        seed = level == null ? 0 : level.getRandom().nextLong();
        if (player != null) see(player);   // none for the apothecary's courier (#2675)
        changed();
        return true;
    }

    public void reset() {
        mapId = null;
        savedSteps = new ArrayList<>();
        cauldron = null;
        brewerLocked = false;
        steersman = null;
        fromCard = false;
        vialsLeft = -1;
        xpPaid = false;
        waterLevels = 0;
        changed();
    }

    // --- the old cauldron's uses, on plain water ---------------------------------------------------------------

    public static final int WATER_FULL = 3;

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
        see(player);
        return cauldron();
    }

    /** The fog view follows whoever last worked the cauldron. */
    private void see(ServerPlayer player) {
        viewerLevel = ExileXp.of(player).level(Skill.ALCHEMY);
        viewerElements.clear();
        viewerElements.addAll(AlchemyEffects.data(player).elements());
        viewerPatches.clear();
        viewerPatches.addAll(com.cybersicilian.exile_core.chemistry.ChemistsChart.fogPatches(player));
    }

    private Component blocked() {
        if (!hasLiquid()) return Component.translatable("exile_core.alchemy.no_base");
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
        if (ing.rules().element() != null) {
            AlchemyEffects.data(player).elements().add(ing.rules().element());
            viewerElements.add(ing.rules().element());
        }
        changed();
        return null;
    }

    public Component stir(ServerPlayer player) {
        Component b = blocked();
        if (b != null) return b;
        AlchemyCauldron c = steer(player);
        AlchemyCauldron.StirOutcome out = c.stir();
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
        if (!bottling()) vialsLeft = AlchemyPlayers.vialsPerBrew(player);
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

    /** Repeats a recipe card by hand (see {@link #repeat}). */
    public Component repeatCard(ServerPlayer player, AlchemyComponents.Card card) {
        try {
            return repeat(player, RecipeCardItem.read(card));
        } catch (IllegalArgumentException e) {
            return Component.translatable("exile_core.alchemy.card_unreadable");
        }
    }

    /** Nothing to read on a dial: the brew map is its own gauge. */
    @Override
    public com.cybersicilian.exile_core.cue.Tell.Dial dial() { return null; }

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
        AlchemyRecipeCard rc = card.mapId().equals(mapId) ? resolved(player, card) : card;
        if (!hasLiquid()) return Component.translatable("exile_core.alchemy.no_base");
        if (!rc.mapId().equals(mapId)) return Component.translatable("exile_core.alchemy.card_wrong_base",
                Component.translatable("exile_core.alchemy.map." + rc.mapId()));
        if (!fresh()) return Component.translatable("exile_core.alchemy.card_needs_fresh");
        if (level == null || !AlchemistCauldronBlock.heated(level, worldPosition)) return Component.translatable("exile_core.alchemy.no_fire");
        AlchemyPlayers.Needs needs = AlchemyPlayers.needs(rc);
        if (needs.unknown() != null) return Component.translatable("exile_core.alchemy.card_unknown", needs.unknown());
        List<IItemHandler> shelves = Apothecary.shelves(level, worldPosition);   // the room's reagent shelves (#1184)
        if (!Apothecary.carries(player, needs, shelves)) return Component.translatable("exile_core.alchemy.card_missing");
        if (!player.getAbilities().instabuild) Apothecary.take(player, needs, shelves);
        brewer = AlchemyPlayers.brewer(player);
        brewerLocked = true;
        steersman = player.getUUID();
        see(player);
        AlchemyTables.MapEntry entry = AlchemyTables.map(mapId);
        cauldron = rc.repeat(map(entry), AlchemyEffects.CFG, brewer, AlchemyTables::ingredient);
        fromCard = true;
        changed();
        return cauldron.result().isPresent() ? null : Component.translatable("exile_core.alchemy.card_failed");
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

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // --- saving ----------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (mapId == null) return;
        tag.putString("map", mapId);
        ListTag steps = new ListTag();
        for (String s : AlchemyStep.encodeAll(cauldron != null ? cauldron.steps() : savedSteps)) steps.add(StringTag.valueOf(s));
        tag.put("steps", steps);
        CompoundTag b = new CompoundTag();
        b.putInt("level", brewer.level());
        b.putBoolean("steady", brewer.steadyPaddle());
        b.putBoolean("lore", brewer.compoundLore());
        b.putDouble("catch", brewer.catchBonus());
        b.putDouble("strength", brewer.strength());
        b.putBoolean("ward", brewer.curdleWard());
        b.putBoolean("centre", brewer.wideCentre());
        b.putBoolean("locked", brewerLocked);
        tag.put("brewer", b);
        if (steersman != null) tag.putUUID("steersman", steersman);
        tag.putBoolean("card", fromCard);
        tag.putInt("vials", vialsLeft);
        tag.putBoolean("paid", xpPaid);
        tag.putLong("seed", seed);
        tag.putInt("water", waterLevels);
        tag.putInt("viewLevel", viewerLevel);
        ListTag els = new ListTag();
        for (String e : viewerElements) els.add(StringTag.valueOf(e));
        tag.put("viewElements", els);
        tag.put("viewPatches", plan(viewerPatches));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("view")) {
            view = CauldronView.read(tag.getCompound("view"));
            return;
        }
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
                b.getBoolean("ward"), b.getBoolean("centre"));     // Curdle Ward, Dead Centre (#2421)
        brewerLocked = b.getBoolean("locked");
        steersman = tag.hasUUID("steersman") ? tag.getUUID("steersman") : null;
        fromCard = tag.getBoolean("card");
        vialsLeft = tag.contains("vials") ? tag.getInt("vials") : -1;
        xpPaid = tag.getBoolean("paid");
        seed = tag.getLong("seed");
        waterLevels = tag.contains("water") ? tag.getInt("water") : WATER_FULL;
        viewerLevel = tag.contains("viewLevel") ? tag.getInt("viewLevel") : 1;
        viewerElements.clear();
        ListTag els = tag.getList("viewElements", Tag.TAG_STRING);
        for (int i = 0; i < els.size(); i++) viewerElements.add(els.getString(i));
        viewerPatches.clear();
        int[] patches = tag.getIntArray("viewPatches");
        for (int i = 0; i + 1 < patches.length; i += 2) viewerPatches.add(new Vec2(patches[i] / 100.0, patches[i + 1] / 100.0));
        cauldron = null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put("view", buildView());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    /** The map as the steersman sees it: fogged nodes and patches are left out. */
    private CompoundTag buildView() {
        CompoundTag v = new CompoundTag();
        AlchemyCauldron c = cauldron();
        if (c == null) return v;
        AlchemyMap map = c.map();
        double patchRadius = com.cybersicilian.exile_core.chemistry.ElementChartData.patchRadius();
        v.putString("base", map.base());
        v.putString("map", map.id());
        v.putBoolean("fresh", c.isEmpty() && !bottling());
        v.putFloat("inner", (float) map.innerRadius());
        v.putFloat("outer", (float) map.outerRadius());
        v.putFloat("depth", (float) map.depth());
        v.putFloat("clear", (float) AlchemyFog.clearRadius(map, viewerLevel));
        v.putFloat("mx", (float) c.marker().x());
        v.putFloat("my", (float) c.marker().y());
        v.putFloat("mz", (float) c.marker().z());
        v.putBoolean("sludge", c.isSludge());
        v.putBoolean("bottling", bottling());
        BrewKind ready = c.result().map(AlchemyBrew::kind).orElse(null);   // the scheme's strip asks for its vessel
        v.putString("ready", ready == null ? "" : ready.id());
        v.putInt("vials", vialsLeft);
        v.putInt("heat", c.heatProgress());
        v.putInt("pumps", AlchemyEffects.CFG.heatPumps());
        boolean preview = AlchemySkill.previewsPath(viewerLevel);
        v.putBoolean("preview", preview);
        v.putFloat("stir", (float) c.brewer().stirStep(AlchemyEffects.CFG));
        if (preview) v.put("path", points(c.pendingPath()));
        List<Integer> nodes = new ArrayList<>();
        ListTag nodeIds = new ListTag();
        for (AlchemyMap.Node n : map.nodes()) {
            // Every node of the inner map is on the scheme, as in Potion Craft; fog only hides what it is, until your
            // level clears its ring, the marker comes within reach of it, or it has been brewed here. Far regions
            // stay blank until you've used their reagent.
            boolean brewed = c.brewed(n.id());
            Vec2 plan = n.pos().flat();   // fog clears by plan position; depth shows once the node is known
            boolean known = brewed || AlchemyFog.visible(map, plan, viewerLevel, viewerElements, viewerPatches, patchRadius)
                    || n.pos().distance(c.marker()) <= REVEAL_RADIUS;
            if (!known && AlchemyFog.ringOf(map, plan) == 0) continue;
            nodeIds.add(StringTag.valueOf(known ? n.id() : ""));
            nodes.add(c100(n.pos().x()));
            nodes.add(c100(n.pos().y()));
            nodes.add(known ? c100(n.pos().z()) : 0);
            nodes.add(c100(n.catchRadius() * c.brewer().catchMultiplier()));
            nodes.add(known ? n.kind().ordinal() : UNKNOWN_KIND);
            nodes.add(c.brewed(n.id()) ? 1 : n.id().equals(c.heatingNode()) ? 2 : 0);
        }
        v.put("nodes", new IntArrayTag(nodes));
        v.put("node_ids", nodeIds);
        List<Integer> curdles = new ArrayList<>();
        for (AlchemyMap.Curdle k : map.curdles()) {
            if (!AlchemyFog.visible(map, k.centre().flat(), viewerLevel, viewerElements, viewerPatches, patchRadius)) continue;
            curdles.add(c100(k.centre().x()));
            curdles.add(c100(k.centre().y()));
            curdles.add(c100(k.centre().z()));
            curdles.add(c100(k.radius()));
            curdles.add(1);   // every patch spoils every brew now (no reagent keys); the client still reads a flag
        }
        v.put("curdles", new IntArrayTag(curdles));
        List<Integer> far = new ArrayList<>();
        for (AlchemyMap.FarRegion r : map.farRegions()) {
            if (!viewerElements.contains(r.element())) continue;
            far.add((int) Math.round(r.fromBearing()));
            far.add((int) Math.round(r.toBearing()));
        }
        v.put("far", new IntArrayTag(far));
        v.putInt("effects", c.landings().size());
        v.putInt("water", plainWater() ? Math.max(1, waterLevels) : WATER_FULL);
        return v;
    }

    private static IntArrayTag points(List<Vec3> pts) {
        List<Integer> out = new ArrayList<>();
        for (Vec3 p : pts) {
            out.add(c100(p.x()));
            out.add(c100(p.y()));
            out.add(c100(p.z()));
        }
        return new IntArrayTag(out);
    }

    /** Fog patches, on the plan: x, y per patch. */
    private static IntArrayTag plan(List<Vec2> pts) {
        List<Integer> out = new ArrayList<>();
        for (Vec2 p : pts) {
            out.add(c100(p.x()));
            out.add(c100(p.y()));
        }
        return new IntArrayTag(out);
    }

    private static int c100(double v) { return (int) Math.round(v * 100); }

    /** Map units around the marker within which a fogged node shows what it is. */
    private static final double REVEAL_RADIUS = 2.5;
    /** The kind sent for a node still in fog: the scheme draws a blank, unlabelled mark. */
    public static final int UNKNOWN_KIND = 3;
}
