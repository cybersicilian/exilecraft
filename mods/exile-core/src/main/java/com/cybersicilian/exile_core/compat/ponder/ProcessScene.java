package com.cybersicilian.exile_core.compat.ponder;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Verb;
import com.cybersicilian.exile_core.hints.ScenePose;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.element.InputElementBuilder;
import net.createmod.ponder.api.scene.PonderStoryBoard;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * One diegetic process told as a Ponder scene (#2544): its beat N is the process card's step N, and says that step's
 * line ({@code exile_core.ponder.<id>.text_<N>}, copied from the card by tools/diegetics/gen_ponder.py). A scene with
 * no card of its own (a formed frame, a room: {@code title} set) says each beat's {@code say} line instead, and a beat
 * with none is shown without words: the build speaks for itself. Read from
 * assets/exile_core/ponder/scenes.json, whose header gives the format. A cell belongs to the first entry that shows
 * it, and a ground cell a beat shows is held back from the ground; gen_ponder.py builds the schematic by the same rule.
 */
record ProcessScene(String id, String process, String family, @Nullable String requires, @Nullable String title,
                    List<ResourceLocation> components, int plate, int ground, List<Beat> beats) implements PonderStoryBoard {
    private static final int TEXT_TICKS = 70, HAND_TICKS = 40;

    /** Some cells in one block state: one {@code at}, or the box {@code from}..{@code to}. */
    record Cells(String state, List<BlockPos> at) {}

    /** One step of the card: what appears, changes and goes, where the eye goes and what the hand does. */
    record Beat(List<Cells> show, List<BlockPos> dig, List<Cells> set, List<Integer> hide, List<Spawn> entity,
                List<Spawn> drop, BlockPos focus, @Nullable String item, boolean left, boolean sneak, boolean smoke,
                @Nullable WhyMark why, @Nullable String say, @Nullable String tell,
                @Nullable SceneReadings.Reading reading, List<SceneCues.Play> cues) {}

    /**
     * A thing the step needs that is no block (#2636): a creature ({@code entity}, by entity type id) or an item lying
     * on the ground ({@code drop}, by item id), stood on the cell {@code at}. Hiding the beat takes it away too.
     */
    record Spawn(String id, BlockPos at) {}

    /**
     * A why-mark the step can meet ({@code cue/Why}), shown once where it would knock: the brass mark, and in red its
     * two-word name and the scene's line ({@code say}, copied to the lang by gen_ponder.py).
     */
    record WhyMark(String mark, BlockPos at, String say) {}

    @Override
    public void program(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(id, title != null ? title : I18n.get("exile_core.process." + process));
        scene.configureBasePlate(0, 0, plate);
        scene.showBasePlate();
        Map<BlockPos, Integer> claims = claims();
        if (ground > 1) {
            Selection rest = util.select().fromTo(0, 1, 0, plate - 1, ground - 1, plate - 1);
            for (BlockPos p : claims.keySet()) if (p.getY() < ground) rest = rest.substract(util.select().position(p));
            scene.world().showSection(rest, Direction.DOWN);
        }
        scene.idle(10);
        Map<Integer, List<ElementLink<EntityElement>>> spawned = new LinkedHashMap<>();
        Map<Integer, Verb> told = SceneTells.verbs(this, claims);
        for (int i = 0; i < beats.size(); i++) play(scene, util, claims, spawned, i + 1, beats.get(i), told.get(i + 1));
        scene.markAsFinished();
    }

    private void play(SceneBuilder scene, SceneBuildingUtil util, Map<BlockPos, Integer> claims,
                      Map<Integer, List<ElementLink<EntityElement>>> spawned, int n, Beat beat, @Nullable Verb verb) {
        Selection shown = shownIn(util, claims, n);
        if (shown != null) {
            scene.world().showSection(shown, Direction.DOWN);
            scene.idle(15);
        }
        List<ElementLink<EntityElement>> mine = spawn(scene, util, beat);
        if (!mine.isEmpty()) {
            spawned.put(n, mine);
            scene.idle(10);
        }
        for (int h : beat.hide()) {
            Selection gone = shownIn(util, claims, h);
            if (gone != null) scene.world().hideSection(gone, Direction.UP);
            for (ElementLink<EntityElement> link : spawned.getOrDefault(h, List.of())) scene.world().modifyEntity(link, Entity::discard);
        }
        for (BlockPos p : beat.dig()) scene.world().destroyBlock(p);
        for (Cells c : beat.set()) {
            BlockState state = state(c.state());
            for (BlockPos p : c.at()) scene.world().setBlock(p, state, false);
        }
        Vec3 at = util.vector().centerOf(beat.focus());
        String line = title != null ? beat.say() : I18n.get("exile_core.process." + process + ".step." + n);
        boolean words = line != null && !line.isEmpty();
        if (words) scene.overlay().showText(TEXT_TICKS).text(line).pointAt(at).placeNearTarget().attachKeyFrame();
        if (!words && beat.item() == null) {   // a course of a frame going up: the blocks are the step
            scene.idle(20);
            return;
        }
        InputElementBuilder hand = scene.overlay().showControls(util.vector().topOf(beat.focus()), Pointing.DOWN, HAND_TICKS);
        hand = beat.left() ? hand.leftClick() : hand.rightClick();
        ItemStack held = stack(beat.item());
        if (!held.isEmpty()) hand = hand.withItem(held);
        if (beat.sneak()) hand.whileSneaking();
        if (!held.isEmpty()) pose(scene, util, beat.focus(), held);
        if (verb != null) SceneTells.show(scene, util, beat.focus(), verb, held, HAND_TICKS);
        if (SceneReadings.any(verb, beat.reading(), tells(beat.focus()))) {
            SceneReadings.show(scene, util, beat.focus(), verb, beat.reading(), words ? TEXT_TICKS : HAND_TICKS);
        }
        for (SceneCues.Play cue : beat.cues()) SceneCues.play(scene, util, beat.focus(), cue);
        for (SceneCues.Play cue : SceneCues.auto(this, beat, n, verb)) SceneCues.play(scene, util, beat.focus(), cue);
        if (beat.smoke()) {
            scene.effects().emitParticles(at.add(0, 0.5, 0), scene.effects().simpleParticleEmitter(
                    ParticleTypes.CAMPFIRE_COSY_SMOKE, new Vec3(0, 0.05, 0)), 1f, 30);
        }
        scene.idle(words ? TEXT_TICKS + 10 : HAND_TICKS - 10);
        if (beat.why() != null) why(scene, util, beat.why());
    }

    /**
     * The block the hand points at takes the look the held item gives it in play ({@link ScenePose}): a carving, a
     * knapping surface, a clay blank or a workpiece shows only what it holds, so without this it stands empty. The
     * empty NBT edit after it redraws the block, for those drawn by their model (a wire bundle).
     */
    private static void pose(SceneBuilder scene, SceneBuildingUtil util, BlockPos at, ItemStack held) {
        scene.world().modifyBlockEntity(at, BlockEntity.class, be -> {
            if (be instanceof ScenePose p) {
                try {
                    p.pose(held.copy());
                } catch (RuntimeException e) {
                    ExileCore.LOGGER.debug("Ponder pose at {} failed", at, e);   // a scene never breaks on a pose
                }
            }
        });
        scene.world().modifyBlockEntityNBT(util.select().position(at), BlockEntity.class, tag -> {}, true);
    }

    /** The beat's creatures and dropped items, each stood on its cell; an unknown id is left out. */
    private static List<ElementLink<EntityElement>> spawn(SceneBuilder scene, SceneBuildingUtil util, Beat beat) {
        List<ElementLink<EntityElement>> out = new ArrayList<>();
        for (Spawn s : beat.entity()) {
            EntityType<?> type = EntityType.byString(s.id()).orElse(null);
            if (type == null) continue;
            Vec3 at = util.vector().topOf(s.at().below());
            out.add(scene.world().createEntity(level -> {
                Entity e = type.create(level);
                if (e == null) e = EntityType.ARMOR_STAND.create(level);   // never null for a summonable type
                e.setPos(at);
                e.setYRot(180);
                e.setYHeadRot(180);
                return e;
            }));
        }
        for (Spawn s : beat.drop()) {
            ItemStack stack = stack(s.id());
            if (!stack.isEmpty()) out.add(scene.world().createItemEntity(util.vector().topOf(s.at().below()), Vec3.ZERO, stack));
        }
        return out;
    }

    /** A refusal as in play (Cue.no): the dust and the named why-mark over the block, and the scene's reason beside. */
    private static void why(SceneBuilder scene, SceneBuildingUtil util, WhyMark why) {
        SceneCues.play(scene, util, why.at(), new SceneCues.Play("no", null, List.of(), why.mark(), null, 0, null));
        scene.overlay().showText(TEXT_TICKS).colored(PonderPalette.RED)
                .text(why.say())
                .pointAt(util.vector().centerOf(why.at())).placeNearTarget();
        scene.idle(TEXT_TICKS + 10);
    }

    /** Each shown cell's beat (from 1): the first entry naming a cell keeps it. */
    Map<BlockPos, Integer> claims() {
        Map<BlockPos, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < beats.size(); i++) {
            for (Cells c : beats.get(i).show()) for (BlockPos p : c.at()) out.putIfAbsent(p, i + 1);
        }
        return out;
    }

    @Nullable
    private static Selection shownIn(SceneBuildingUtil util, Map<BlockPos, Integer> claims, int beat) {
        Selection out = null;
        for (Map.Entry<BlockPos, Integer> e : claims.entrySet()) {
            if (e.getValue() != beat) continue;
            Selection one = util.select().position(e.getKey());
            out = out == null ? one : out.add(one);
        }
        return out;
    }

    private static BlockState state(String text) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), text, false).blockState();
        } catch (CommandSyntaxException e) {
            return Blocks.AIR.defaultBlockState();
        }
    }

    /** Whether the block a scene stands at {@code at} reads as a tell (its block entity is a {@link Tell}). */
    boolean tells(BlockPos at) {
        for (Beat b : beats) {
            for (Cells c : b.show()) {
                if (!c.at().contains(at)) continue;
                BlockState state = state(c.state());
                try {
                    return state.getBlock() instanceof EntityBlock e && e.newBlockEntity(at, state) instanceof Tell;
                } catch (RuntimeException ex) {   // a block entity that needs a live world to be made
                    return false;
                }
            }
        }
        return false;
    }

    static ItemStack stack(@Nullable String item) {
        ResourceLocation rl = item == null ? null : ResourceLocation.tryParse(item);
        return rl == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(rl).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    // ---- reading scenes.json ----

    static ProcessScene fromJson(String id, JsonObject o) {
        List<ResourceLocation> components = list(o.getAsJsonArray("components"), e -> ResourceLocation.parse(e.getAsString()));
        List<Beat> beats = list(o.getAsJsonArray("beats"), e -> beat(e.getAsJsonObject()));
        return new ProcessScene(id, str(o, "process", id), str(o, "family", "hand"), str(o, "requires", null),
                str(o, "title", null), components, o.get("plate").getAsInt(), o.getAsJsonArray("ground").size(), beats);
    }

    private static Beat beat(JsonObject o) {
        return new Beat(cellsList(o, "show"), list(o.getAsJsonArray("dig"), ProcessScene::pos), cellsList(o, "set"),
                list(o.getAsJsonArray("hide"), JsonElement::getAsInt), spawns(o, "entity"), spawns(o, "drop"),
                pos(o.get("focus")), str(o, "item", null),
                "left".equals(str(o, "click", "right")), bool(o, "sneak"), bool(o, "smoke"),
                o.has("why") ? whyMark(o.getAsJsonObject("why")) : null, str(o, "say", null), str(o, "tell", null),
                reading(o), SceneCues.parse(o.getAsJsonArray("cues")));
    }

    /** A beat's own dial ({@code "dial": {"gauge": "heat", "share": 0.6}}) and slip ({@code "slip": [{"icon", "value"}]}). */
    @Nullable
    private static SceneReadings.Reading reading(JsonObject o) {
        if (!o.has("dial") && !o.has("slip")) return null;
        Cue.Gauge gauge = null;
        double share = 0;
        if (o.has("dial")) {
            JsonObject d = o.getAsJsonObject("dial");
            try {
                gauge = Cue.Gauge.valueOf(str(d, "gauge", "progress").toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException e) {
                gauge = Cue.Gauge.PROGRESS;
            }
            share = d.has("share") ? d.get("share").getAsDouble() : 0.5;
        }
        List<SceneReadings.Line> slip = list(o.getAsJsonArray("slip"), e -> new SceneReadings.Line(
                str(e.getAsJsonObject(), "icon", ""), str(e.getAsJsonObject(), "value", "")));
        return new SceneReadings.Reading(gauge, share, slip);
    }

    private static List<Spawn> spawns(JsonObject o, String key) {
        return list(o.getAsJsonArray(key), e -> new Spawn(str(e.getAsJsonObject(), "id", ""), pos(e.getAsJsonObject().get("at"))));
    }

    private static WhyMark whyMark(JsonObject o) {
        return new WhyMark(str(o, "mark", "missing"), pos(o.get("at")), str(o, "say", ""));
    }

    private static List<Cells> cellsList(JsonObject o, String key) {
        return list(o.getAsJsonArray(key), e -> {
            JsonObject c = e.getAsJsonObject();
            return new Cells(str(c, "id", "minecraft:air"), c.has("at") ? List.of(pos(c.get("at"))) : box(pos(c.get("from")), pos(c.get("to"))));
        });
    }

    private static List<BlockPos> box(BlockPos a, BlockPos b) {
        List<BlockPos> out = new ArrayList<>();
        for (int y = Math.min(a.getY(), b.getY()); y <= Math.max(a.getY(), b.getY()); y++)
            for (int x = Math.min(a.getX(), b.getX()); x <= Math.max(a.getX(), b.getX()); x++)
                for (int z = Math.min(a.getZ(), b.getZ()); z <= Math.max(a.getZ(), b.getZ()); z++) out.add(new BlockPos(x, y, z));
        return out;
    }

    private static BlockPos pos(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        return new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
    }

    private static <T> List<T> list(@Nullable JsonArray a, Function<JsonElement, T> f) {
        if (a == null) return List.of();
        List<T> out = new ArrayList<>(a.size());
        for (JsonElement e : a) out.add(f.apply(e));
        return List.copyOf(out);
    }

    @Nullable
    private static String str(JsonObject o, String key, @Nullable String fallback) {
        return o.has(key) ? o.get(key).getAsString() : fallback;
    }

    private static boolean bool(JsonObject o, String key) {
        return o.has(key) && o.get(key).getAsBoolean();
    }
}
