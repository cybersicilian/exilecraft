package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.compat.ExileCompat;
import com.cybersicilian.exile.compat.plan.BlueprintSharing.Result;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.plan.BlockPlan;
import com.cybersicilian.exile_core.api.FormedMultiblock;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.BlueprintLabel;
import com.cybersicilian.exile_core.multiblock.ConstructionOrders;
import com.cybersicilian.exile_core.multiblock.ConstructionOrders.Request;
import com.cybersicilian.exile_core.multiblock.ConstructionOrders.Status;
import net.minecraft.core.GlobalPos;
import com.projectreddog.minetorio.blueprint.GhostBlock;
import com.projectreddog.minetorio.blueprint.GhostBlockEntity;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import com.projectreddog.minetorio.blueprint.Blueprint;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Multiblock plans (#2376), run with {@code -PwithMinetorio}: every loaded definition lays out with nothing left out;
 * the storehouse's page stamps one MineTorio ghost per planned block; and a storehouse built from its page forms.
 * Registered by {@link Plans} only when Exile Core and MineTorio load (no {@code @GameTestHolder}: it names their types).
 */
@PrefixGameTestTemplate(false)
public final class PlanGameTest {
    /** One batch each: the stamping tests clear and build round their spot, and tests in one batch stand side by side. */
    private static final String BATCH = "exile_multiblock_plans";
    private static final String GHOST_BATCH = "exile_multiblock_plan_ghosts";
    private static final String BUILD_BATCH = "exile_multiblock_plan_build";
    private static final ResourceLocation STOREHOUSE = ResourceLocation.fromNamespaceAndPath("exile_core", "storehouse");
    private static final ResourceLocation GHOST = ResourceLocation.fromNamespaceAndPath("minetorio", "ghost");
    /** Where the page is laid, in test coordinates, and how far round it to look (the storehouse is 7 by 4 by 5). */
    private static final BlockPos AT = new BlockPos(8, 2, 8);
    private static final int REACH = 9;

    private PlanGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = BATCH)
    public static void workshopCarriesGeometryOnly(GameTestHelper h) {
        var slab = Blocks.STONE_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                net.minecraft.world.level.block.state.properties.SlabType.DOUBLE);
        var head = Blocks.RED_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.PART,
                net.minecraft.world.level.block.state.properties.BedPart.HEAD);
        var door = Blocks.OAK_DOOR.defaultBlockState();
        var lit = Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.LIT, true);
        var chest = Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, Direction.WEST);
        var builder = new Design.Builder(6, 2, 2);
        int x = 0;
        for (var s : List.of(slab, head, door, lit, chest)) h.assertTrue(builder.add(x++, 0, 0, s), "capture " + s);
        var workshop = builder.finish(Design.fresh(), "Workshop");
        var file = JournalSchematic.write(workshop.guide(), workshop::state);
        var nativePlan = new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate();
        nativePlan.load(BuiltInRegistries.BLOCK.asLookup(), file);
        h.assertTrue(nativePlan.getSize().getX() == 6, "lost empty margin");
        var cells = file.getList("blocks", net.minecraft.nbt.Tag.TAG_COMPOUND);
        h.assertTrue(cells.size() == 2 && !cells.getCompound(1).contains("nbt"), "hand cells or inventory in cannon file");
        var contents = new CompoundTag();
        contents.putString("Items", "private");
        contents.putInt("Energy", 1000);
        cells.getCompound(1).put("nbt", contents);
        var copy = JournalSchematic.read(file, "Imported");
        h.assertTrue(copy.states().equals(List.of(Blocks.FURNACE.defaultBlockState(), chest)), "power or facing changed");
        var clean = JournalSchematic.write(copy.guide(), copy::state);
        h.assertTrue(!clean.toString().contains("private") && !clean.toString().contains("Energy"), "copied contents");
        h.assertTrue(!ConstructionOrders.canFire(h.getLevel(), "", h.absolutePos(AT)), "ownerless shot");
        cells.add(cells.getCompound(0).copy());
        boolean rejected = false;
        try { JournalSchematic.read(file, "Duplicate"); }
        catch (IllegalArgumentException invalid) { rejected = true; }
        h.assertTrue(rejected, "duplicate cell accepted");
        h.succeed();
    }


    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = BATCH)
    public static void everyMultiblockHasACompletePlan(GameTestHelper helper) {
        List<String> incomplete = new ArrayList<>();
        for (ResourceLocation id : MultiblockTable.INSTANCE.ids()) {
            Optional<BlockPlan> plan = PlanBlueprints.plan(id, b -> 0);
            if (plan.isEmpty()) { incomplete.add(id.toString()); continue; }
            BlockPlan layout = plan.get();
            FrameGuide guide = FrameGuide.of(MultiblockTable.INSTANCE.get(id).orElseThrow(), layout);
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                var listing = new FrameGuide.Listing(List.of(guide));
                FrameGuide.Listing.CODEC.encode(buf, listing);
                helper.assertTrue(FrameGuide.Listing.CODEC.decode(buf).equals(listing), "guide round trip " + id);
            } finally {
                buf.release();
            }
            for (var cell : layout.cells()) {
                char key = guide.layers().get(cell.y()).get(cell.z()).charAt(cell.x());
                helper.assertTrue(cell.key() == key && guide.palette().get(key).chosen().equals(cell.block()), "wrong layer " + id);
            }
            if (layout.complete()) {
                var blueprint = PlanBlueprints.blueprint(layout);
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    var corner = Blueprint.stampCorner(blueprint, AT, facing);
                    var rotation = Blueprint.rotation(blueprint, facing);
                    var entries = Blueprint.entries(helper.getLevel(), blueprint, corner, rotation);
                    var places = new java.util.HashSet<BlockPos>();
                    for (var entry : entries) places.add(entry.offset());
                    for (var cell : layout.cells()) {
                        helper.assertTrue(places.remove(guide.position(AT, facing, cell.x(), cell.y(), cell.z())),
                                "hologram differs from construction blueprint " + id + " " + facing);
                    }
                    helper.assertTrue(places.isEmpty(), "extra robot cells " + id);
                }
            }
            List<Character> missing = plan.get().unresolved().stream().filter(k -> !onlyAbsentMods(id, k)).toList();
            if (!missing.isEmpty() || plan.get().cells().isEmpty()) incomplete.add(id + " " + missing);
        }
        helper.assertTrue(!MultiblockTable.INSTANCE.ids().isEmpty(), "no multiblock definitions loaded");
        helper.assertTrue(incomplete.isEmpty(), "plans with keys no block was found for: " + incomplete);
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = BATCH)
    public static void oldPaperIsOnlyABookmark(GameTestHelper helper) {
        var player = com.cybersicilian.exile_core.progress.ProgressGameTest.player(helper, "journal_test");
        var rows = FrameGuide.listing(player).rows();
        helper.assertTrue(rows.stream().allMatch(r -> r.act() == 0), "later act visible to a new player");
        helper.assertTrue(rows.stream().anyMatch(r -> r.id().equals(STOREHOUSE)), "missing Landfall storehouse");
        var stack = new net.minecraft.world.item.ItemStack(Plans.PLAN.get());
        var data = new CompoundTag();
        data.putString("Plan", STOREHOUSE.toString());
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(data));
        helper.assertTrue(STOREHOUSE.equals(PlanItem.bookmark(stack)), "lost old plan bookmark");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = BATCH)
    public static void directSharesRequireConsentAndOwnership(GameTestHelper h) {
        var sender = com.cybersicilian.exile_core.progress.ProgressGameTest.player(h, "architect");
        var target = com.cybersicilian.exile_core.progress.ProgressGameTest.player(h, "neighbor");
        var stranger = com.cybersicilian.exile_core.progress.ProgressGameTest.player(h, "stranger");
        var source = DesignLibrary.of(sender);
        var dest = DesignLibrary.of(target);
        var builder = new Design.Builder(1, 1, 1);
        builder.add(0, 0, 0, Blocks.STONE.defaultBlockState());
        var original = builder.finish(Design.fresh(), "Keep");
        var id = original.id();
        source.put(original);
        var label = BlueprintLabel.DEFAULT.in("  Houses  ").withIcon(ResourceLocation.parse("minecraft:oak_door")).toggleStar();
        h.assertTrue(source.file(id, label) && label.folder().equals("Houses"), "folder");
        h.assertTrue(!dest.file(id, label) && !source.file(id, label.withIcon(ResourceLocation.parse("minecraft:air"))), "invalid label");
        h.assertTrue(BlueprintSharing.offer(sender, sender, id, 6, 6).result() == Result.UNAVAILABLE, "self");
        h.assertTrue(BlueprintSharing.offer(stranger, target, id, 6, 6).result() == Result.UNAVAILABLE, "not owner");
        h.assertTrue(BlueprintSharing.offer(sender, target, id, 5, 6).result() == Result.LOCKED, "sender Act");
        h.assertTrue(BlueprintSharing.offer(sender, target, id, 6, 5).result() == Result.LOCKED, "recipient Act");
        var future = ResourceLocation.parse("exile_core:factory_hall");
        h.assertTrue(BlueprintSharing.offer(sender, target, future, 10, 6).result() == Result.LOCKED, "future layout");
        var offer = BlueprintSharing.offer(sender, target, id, 6, 6);
        var token = offer.token();
        h.assertTrue(offer.result() == Result.RECEIVED && dest.titles().isEmpty(), "saved without consent");
        h.assertTrue(BlueprintSharing.offer(sender, target, id, 6, 6).result() == Result.ALREADY, "duplicate");
        var registries = h.getLevel().registryAccess();
        var reload = DesignLibrary.read(dest.save(new CompoundTag(), registries), registries);
        h.assertTrue(reload.inbox().size() == 1 && reload.find(token).equals(dest.find(token)), "lost pending share");
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var request = new BlueprintSharing.Request(BlueprintSharing.Action.OFFER, target.getUUID(), id);
            var labels = new PlanNetwork.Labels(List.of(new PlanNetwork.Label(id, label)));
            PlanNetwork.Labels.CODEC.encode(buf, labels);
            h.assertTrue(PlanNetwork.Labels.CODEC.decode(buf).equals(labels), "label wire format");
            BlueprintSharing.Request.CODEC.encode(buf, request);
            BlueprintSharing.Notice.CODEC.encode(buf, offer);
            h.assertTrue(BlueprintSharing.Request.CODEC.decode(buf).equals(request)
                    && BlueprintSharing.Notice.CODEC.decode(buf).equals(offer) && !buf.isReadable(), "share wire format");
        } finally {
            buf.release();
        }
        h.assertTrue(BlueprintSharing.answer(stranger, token, true, 6).result() == Result.GONE, "wrong inbox");
        h.assertTrue(BlueprintSharing.answer(target, token, true, 5).result() == Result.LOCKED, "lost Act");
        h.assertTrue(BlueprintSharing.answer(target, token, false, 6).result() == Result.DECLINED
                && dest.inbox().isEmpty() && dest.titles().isEmpty(), "decline");
        var second = BlueprintSharing.offer(sender, target, id, 6, 6);
        var saved = BlueprintSharing.answer(target, second.token(), true, 6);
        h.assertTrue(dest.label(saved.design()).folder().isEmpty() && !dest.label(saved.design()).starred()
                && !dest.label(saved.design()).icon().equals(label.icon()), "shared private label");
        h.assertTrue(saved.result() == Result.SAVED && !saved.design().equals(id) && !source.contains(saved.design())
                && java.util.Arrays.equals(source.bytes(id), dest.bytes(saved.design())), "private copy");
        h.assertTrue(BlueprintSharing.answer(target, second.token(), true, 6).result() == Result.GONE, "replay");
        var stale = BlueprintSharing.offer(sender, target, id, 6, 6);
        source.remove(id);
        h.assertTrue(BlueprintSharing.answer(target, stale.token(), true, 6).result() == Result.GONE
                && dest.get(saved.design()).name().equals("Keep"), "deleted original");
        var layout = BlueprintSharing.offer(sender, target, STOREHOUSE, 6, 6);
        var opened = BlueprintSharing.answer(target, layout.token(), true, 6);
        h.assertTrue(opened.result() == Result.OPEN && opened.design().equals(STOREHOUSE)
                && dest.titles().size() == 1 && dest.inbox().isEmpty(), "guide duplicated or lost");
        for (int i = 0; i < 9; i++) {
            var revision = Design.fresh();
            source.put(DesignData.decode(revision, dest.bytes(saved.design())));
            var result = BlueprintSharing.offer(sender, target, revision, 6, 6);
            h.assertTrue(result.result() == (i == 8 ? Result.FULL : Result.RECEIVED), "sender queue");
        }
        h.assertTrue(BlueprintSharing.offer(stranger, target, STOREHOUSE, 6, 6).result() == Result.RECEIVED,
                "another sender blocked by queue");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = BATCH)
    public static void offlineSharesWaitForTheRightAccount(GameTestHelper h) {
        var sender = com.cybersicilian.exile_core.progress.ProgressGameTest.player(h, "drafter");
        var recipient = com.cybersicilian.exile_core.progress.ProgressGameTest.player(h, "returning");
        var target = recipient.getUUID();
        var registries = h.getLevel().registryAccess();
        var directory = BlueprintRecipients.of(sender.server);
        h.assertTrue(sender.server.getPlayerList().getPlayer(target) == null, "recipient should be offline");
        h.assertTrue(BlueprintSharing.queue(sender, target, STOREHOUSE, 6).result() == Result.UNAVAILABLE, "unknown UUID");
        directory.remember(sender.getGameProfile());
        directory.remember(recipient.getGameProfile());
        var renamed = new com.mojang.authlib.GameProfile(target, "renamed");
        directory.remember(renamed);
        var restored = BlueprintRecipients.read(directory.save(new CompoundTag(), registries), registries);
        h.assertTrue("renamed".equals(restored.name(target)), "account rename was lost");
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var batch = new BlueprintRecipients.Batch(true, List.of(renamed));
            BlueprintRecipients.Batch.CODEC.encode(buf, batch);
            h.assertTrue(BlueprintRecipients.Batch.CODEC.decode(buf).equals(batch), "offline picker wire format");
        } finally {
            buf.release();
        }
        h.assertTrue(BlueprintSharing.queue(sender, sender.getUUID(), STOREHOUSE, 6).result() == Result.UNAVAILABLE, "self");
        h.assertTrue(BlueprintSharing.queue(sender, target, STOREHOUSE, 5).result() == Result.LOCKED, "sender Act");
        h.assertTrue(BlueprintSharing.queue(sender, target, Design.fresh(), 6).result() == Result.UNAVAILABLE, "not owned");
        var builder = new Design.Builder(1, 1, 1);
        builder.add(0, 0, 0, Blocks.STONE.defaultBlockState());
        var design = builder.finish(Design.fresh(), "Tower");
        DesignLibrary.of(sender).put(design);
        var queued = BlueprintSharing.queue(sender, target, design.id(), 6);
        h.assertTrue(queued.result() == Result.QUEUED && queued.player().equals("renamed"), "offline receipt");
        h.assertTrue(BlueprintSharing.queue(sender, target, design.id(), 6).result() == Result.ALREADY, "duplicate");
        var saved = DesignLibrary.of(sender.server, target).save(new CompoundTag(), registries);
        var mailbox = DesignLibrary.read(saved, registries);
        var pending = mailbox.find(queued.token());
        h.assertTrue(mailbox.titles().isEmpty() && pending.sender().equals(sender.getUUID())
                && pending.design().equals(design.id()), "offer not persisted privately");
        h.assertTrue(!BlueprintSharing.unlocked(pending.design(), 5) && BlueprintSharing.unlocked(pending.design(), 6),
                "premature delivery");
        h.assertTrue(BlueprintSharing.answer(sender, queued.token(), true, 6).result() == Result.GONE, "wrong UUID");
        h.assertTrue(BlueprintSharing.answer(recipient, queued.token(), true, 5).result() == Result.LOCKED, "early accept");
        var copy = BlueprintSharing.answer(recipient, queued.token(), true, 6);
        h.assertTrue(copy.result() == Result.SAVED && !copy.design().equals(design.id())
                && DesignLibrary.of(recipient).inbox().isEmpty(), "accept after rejoin");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = "exile_private_designs")
    public static void copyDraftReopenAndOrder(GameTestHelper h) {
        clear(h);
        var p = com.cybersicilian.exile_core.progress.ProgressGameTest.player(h, "designer");
        var other = com.cybersicilian.exile_core.progress.ProgressGameTest.player(h, "other");
        var level = h.getLevel();
        BlockPos a = h.absolutePos(AT);
        p.setPos(a.getX() + .5, a.getY(), a.getZ() + 2.5);
        other.setPos(p.getX(), p.getY(), p.getZ());
        var site = GlobalPos.of(level.dimension(), a);
        var log = Blocks.OAK_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X);
        level.setBlockAndUpdate(a, log);
        level.setBlockAndUpdate(a.east(), Blocks.CHEST.defaultBlockState());
        ((net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(a.east()))
                .setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND));
        var first = new PlanNetwork.Request(PlanNetwork.Action.FIRST, site, PlanNetwork.NONE);
        var last = new PlanNetwork.Request(PlanNetwork.Action.SECOND, GlobalPos.of(level.dimension(), a.east()),
                PlanNetwork.NONE);
        h.assertTrue(PlanNetwork.handle(p, first, 5).result() == PlanNetwork.Result.LOCKED, "early copy");
        h.assertTrue(PlanNetwork.handle(p, last, 6).result() == PlanNetwork.Result.RANGE, "missing corner");
        PlanNetwork.handle(p, first, 6);
        var result = PlanNetwork.handle(p, last, 6);
        h.assertTrue(result.result() == PlanNetwork.Result.SAVED && !DesignLibrary.of(p).get(result.selected()).page().toString().contains("diamond"), "copied inventory");
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            PlanNetwork.Library.CODEC.encode(buf, result);
            h.assertTrue(PlanNetwork.Library.CODEC.decode(buf).equals(result), "library wire format");
        } finally { buf.release(); }
        Design design = DesignLibrary.of(p).get(result.selected());
        h.assertTrue(design.width() == 2 && design.state('A').equals(log), "lost orientation");
        h.assertTrue(DesignLibrary.of(other).get(design.id()) == null, "another player's copy");
        var order = new Request(11, design.id(), GlobalPos.of(level.dimension(), a.south()), Direction.NORTH,
                ConstructionOrders.layout(design.guide()));
        h.assertTrue(new DroneOrders(order).prepare(other, 6) == Status.DENIED, "built another player's copy");
        var job = new DroneOrders(order);
        h.assertTrue(job.prepare(p, 6) == Status.QUEUED && job.step(p), "copy did not dispatch");
        h.assertTrue(level.getBlockEntity(a.south()) instanceof GhostBlockEntity ghost && ghost.target().equals(log), "wrong log axis");
        p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(Blocks.STONE));
        var draft = new Design.Builder(2, 1, 1);
        draft.add(0, 0, 0, log);
        draft.add(1, 0, 0, Blocks.STONE.defaultBlockState());
        var save = new DesignTransfer(DesignTransfer.Mode.SAVE, site, design.id(), 0, true,
                DesignData.encode(draft.finish(Design.fresh(), "East wall")));
        h.assertTrue(PlanNetwork.upload(p, save, 6).result() == PlanNetwork.Result.RANGE, "no workbench");
        level.setBlockAndUpdate(a, Plans.BENCH.get().defaultBlockState());
        var label = BlueprintLabel.DEFAULT.in("Fortifications").toggleStar();
        h.assertTrue(DesignLibrary.of(p).file(design.id(), label), "organize");
        var edited = PlanNetwork.upload(p, save, 6);
        var disk = DesignLibrary.of(p).save(new CompoundTag(), level.registryAccess());
        h.assertTrue(DesignLibrary.read(disk, level.registryAccess()).label(edited.selected()).equals(label), "lost label on edit");
        var legacy = disk.getList("Designs", net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0);
        for (var key : List.of("Folder", "Icon", "Starred")) legacy.remove(key);
        var restored = DesignLibrary.read(disk, level.registryAccess());
        h.assertTrue(restored.label(edited.selected()).equals(BlueprintLabel.DEFAULT) && restored.get(edited.selected()) != null,
                "lost old entry without metadata");
        h.assertTrue(edited.result() == PlanNetwork.Result.SAVED && DesignLibrary.of(p).titles().size() == 1
                && DesignLibrary.of(p).get(edited.selected()).state('B').is(Blocks.STONE), "draft failed");
        h.assertTrue(PlanNetwork.upload(p, save, 6).result() == PlanNetwork.Result.CHANGED, "stale revision accepted");
        h.assertTrue(new DroneOrders(order).prepare(p, 6) == Status.DENIED, "stale order accepted");
        var remove = new PlanNetwork.Request(PlanNetwork.Action.REMOVE, site, edited.selected());
        PlanNetwork.handle(p, remove, 6);
        h.assertTrue(DesignLibrary.of(p).titles().isEmpty(), "could not remove design");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = BATCH)
    public static void buildingLibraryAndShareCodes(GameTestHelper h) {
        var p = com.cybersicilian.exile_core.progress.ProgressGameTest.player(h, "builder");
        var other = com.cybersicilian.exile_core.progress.ProgressGameTest.player(h, "recipient");
        var site = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(AT));
        var lib = DesignLibrary.of(p);
        var block = Blocks.STONE.defaultBlockState();
        var archived = new CompoundTag();
        var legacy = new CompoundTag();
        var palette = new net.minecraft.nbt.ListTag();
        palette.add(net.minecraft.nbt.NbtUtils.writeBlockState(block));
        legacy.put("Palette", palette);
        var legacyId = Design.fresh();
        legacy.putString("Id", legacyId.toString());
        legacy.putString("Name", "Original");
        legacy.putInt("Width", 1);
        legacy.putInt("Height", 1);
        legacy.putInt("Depth", 1);
        legacy.putString("Cells", "A");
        var originals = new net.minecraft.nbt.ListTag();
        originals.add(legacy);
        archived.put("exile_compat:designs", originals);
        p.getPersistentData().put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, archived);
        h.assertTrue(DesignLibrary.of(p).get(legacyId).state('A').equals(block) && originals.isEmpty(), "old journal migration");
        var tower = new Design.Builder(48, 32, 40);
        for (int y = 0; y < 32; y++) for (int z = 0; z < 40; z++) for (int x = 0; x < 48; x++)
            if (y % 4 == 0 || x == 0 || x == 47 || z == 0 || z == 39) tower.add(x, y, z, block);
        var hall = tower.finish(Design.fresh(), "Great hall");
        lib.put(hall);
        for (int i = 0; i < 40; i++) {
            var one = new Design.Builder(1, 1, 1);
            one.add(0, 0, 0, block);
            lib.put(one.finish(Design.fresh(), "House " + i));
        }
        var lookup = h.getLevel().registryAccess();
        var reloaded = DesignLibrary.read(lib.save(new CompoundTag(), lookup), lookup);
        h.assertTrue(reloaded.titles().size() == 42 && reloaded.get(hall.id()).guide().equals(hall.guide()), "lost building after reload");
        String code = com.projectreddog.minetorio.blueprint.BlueprintCode.of(hall.page());
        var contents = com.projectreddog.minetorio.blueprint.BlueprintCode.read(code, BuiltInRegistries.BLOCK.asLookup());
        var shared = Design.fromPage(contents.blueprint());
        h.assertTrue(shared != null && shared.guide().layers().equals(hall.guide().layers()), "MineTorio code round trip");
        var parts = new ArrayList<DesignTransfer>();
        DesignTransfer.upload(DesignTransfer.Mode.IMPORT, site, hall.id(), shared, parts::add);
        h.assertTrue(parts.size() > 1, "expected multiple payloads");
        h.assertTrue(PlanNetwork.upload(other, parts.getFirst(), 5).result() == PlanNetwork.Result.LOCKED, "early import");
        h.assertTrue(PlanNetwork.upload(other, parts.getLast(), 6).result() == PlanNetwork.Result.INVALID, "truncated transfer");
        PlanNetwork.Library answer = null;
        for (var part : parts) answer = PlanNetwork.upload(other, part, 6);
        h.assertTrue(answer != null && answer.result() == PlanNetwork.Result.SAVED && !answer.selected().equals(hall.id()), "share ID");
        var copy = DesignLibrary.of(other).get(answer.selected());
        h.assertTrue(copy.guide().layers().equals(hall.guide().layers()) && !DesignLibrary.of(other).contains(hall.id()), "private copy");
        h.assertTrue(!PlanNetwork.fits(BlockPos.ZERO, BlockPos.ZERO.above(Design.HEIGHT)), "overheight");
        h.assertTrue(!PlanNetwork.fits(BlockPos.ZERO, BlockPos.ZERO.east(Design.SIDE)), "overwidth");
        h.succeed();
    }

    /** Supply the reached act explicitly so the Core + MineTorio harness needs no Frontier advancement tabs. */
    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = "exile_drone_orders")
    public static void emptyHandsOrderMissingCellsAtTheHologram(GameTestHelper h) {
        clear(h);
        var player = com.cybersicilian.exile_core.progress.ProgressGameTest.player(h, "drone_test");
        var level = h.getLevel();
        BlockPos at = h.absolutePos(AT);
        player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 2.5);
        h.assertTrue(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty(), "empty hands");
        var id = ResourceLocation.parse("exile_core:gravel_riddle");
        var layout = PlanBlueprints.plan(id, b -> 0).orElseThrow();
        var frame = FrameGuide.of(MultiblockTable.INSTANCE.get(id).orElseThrow(), layout);
        var site = GlobalPos.of(level.dimension(), at);
        var order = new Request(7, id, site, Direction.EAST, ConstructionOrders.layout(frame));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            Request.CODEC.encode(buf, order);
            h.assertTrue(Request.CODEC.decode(buf).equals(order), "order round trip");
            var reply = new ConstructionOrders.Reply(7, Status.QUEUED, 4, 1);
            ConstructionOrders.Reply.CODEC.encode(buf, reply);
            h.assertTrue(ConstructionOrders.Reply.CODEC.decode(buf).equals(reply), "reply round trip");
        } finally {
            buf.release();
        }
        h.assertTrue(new DroneOrders(order).prepare(player, 5) == Status.DENIED, "robots before Act 6");
        var future = new Request(8, ResourceLocation.parse("exile_core:factory_hall"), site, Direction.EAST, 0);
        h.assertTrue(new DroneOrders(future).prepare(player, 6) == Status.DENIED, "future frame");
        var stale = new Request(9, id, site, Direction.EAST, order.layout() + 1);
        h.assertTrue(new DroneOrders(stale).prepare(player, 6) == Status.STALE, "stale materials");
        var far = new Request(10, id, GlobalPos.of(level.dimension(), at.east(50)), Direction.NORTH, order.layout());
        h.assertTrue(new DroneOrders(far).prepare(player, 6) == Status.RANGE, "out of reach");
        level.setBlockAndUpdate(at, Blocks.COBBLESTONE.defaultBlockState());
        var job = new DroneOrders(order);
        h.assertTrue(job.prepare(player, 6) == Status.QUEUED, "could not send the projection");
        // A real block arrives between confirmation and the first tick. It must survive.
        level.setBlockAndUpdate(at.above(), Blocks.GOLD_BLOCK.defaultBlockState());
        var veto = frame.position(at, Direction.EAST, 0, 0, 0);
        var visits = new ArrayList<BlockPos>();
        Consumer<BlockEvent.EntityPlaceEvent> refuse = event -> {
            if (event.getEntity() != player || event.getLevel() != level) return;
            visits.add(event.getPos().immutable());
            if (event.getPos().equals(veto)) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, refuse);
        try {
            h.assertTrue(job.step(player), "six cells fit in a single tick");
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }
        h.assertTrue(visits.size() == 4 && visits.contains(veto), "only four open cells should attempt placement");
        h.assertTrue(level.isEmptyBlock(veto) && level.getBlockEntity(veto) == null, "veto left a ghost or job");
        h.assertTrue(count(h, pos -> level.getBlockEntity(pos) instanceof GhostBlockEntity) == 3, "wrong partial count");

        var retry = new DroneOrders(order);
        h.assertTrue(retry.prepare(player, 6) == Status.QUEUED, "missing retry");
        visits.clear();
        Consumer<BlockEvent.EntityPlaceEvent> observe = event -> {
            if (event.getEntity() == player && event.getLevel() == level) visits.add(event.getPos().immutable());
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, observe);
        try {
            h.assertTrue(retry.step(player), "one missing cell should finish this tick");
        } finally {
            NeoForge.EVENT_BUS.unregister(observe);
        }
        h.assertTrue(visits.equals(List.of(veto)), "retry replaced an accepted job");
        h.assertTrue(level.getBlockState(at).is(Blocks.COBBLESTONE)
                && level.getBlockState(at.above()).is(Blocks.GOLD_BLOCK), "overwrote a real block");
        for (var cell : layout.cells()) {
            var pos = frame.position(at, Direction.EAST, cell.x(), cell.y(), cell.z());
            if (pos.equals(at) || pos.equals(at.above())) continue;
            h.assertTrue(level.getBlockEntity(pos) instanceof GhostBlockEntity ghost && ghost.wantsRobot(level.getGameTime())
                    && BuiltInRegistries.BLOCK.getKey(ghost.target().getBlock()).toString().equals(cell.block()),
                    "wrong robot target at " + pos);
        }
        level.setBlockAndUpdate(at.above(), Blocks.GRAVEL.defaultBlockState());
        h.assertTrue(new DroneOrders(order).prepare(player, 6) == Status.BLOCKED, "obstructions are not matches");
        // Replace the two obstructions with what this projection actually requested.
        for (var cell : layout.cells()) {
            var pos = frame.position(at, Direction.EAST, cell.x(), cell.y(), cell.z());
            if (pos.equals(at) || pos.equals(at.above())) {
                var target = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(cell.block()));
                h.assertTrue(target != Blocks.AIR && level.setBlockAndUpdate(pos, target.defaultBlockState()),
                        "missing centre material " + cell.block());
            }
        }
        h.assertTrue(new DroneOrders(order).prepare(player, 6) == Status.NOTHING, "duplicate jobs");

        // Pay for the retried cell through MineTorio's survival inventory path.
        var inventory = player.getInventory();
        h.assertTrue(!player.getAbilities().instabuild && inventory.isEmpty(), "expected empty survival inventory");
        var marker = (GhostBlockEntity) level.getBlockEntity(veto);
        var target = marker.target().getBlock();
        var cost = marker.item();
        h.assertTrue(target == Blocks.COBBLESTONE && cost == Items.COBBLESTONE, "wrong bill for retry");
        inventory.setItem(8, new ItemStack(Items.DIRT, 2));
        h.assertTrue(!GhostBlock.buildFromInventory(player, marker)
                && inventory.countItem(Items.DIRT) == 2 && level.getBlockEntity(veto) == marker
                && marker.wantsRobot(level.getGameTime()), "wrong item spent or order retired");

        inventory.setItem(7, new ItemStack(cost, 2));
        h.assertTrue(GhostBlock.buildFromInventory(player, marker), "stocked marker refused payment");
        h.assertTrue(level.getBlockState(veto).is(target) && level.getBlockEntity(veto) == null,
                "paid piece did not replace the marker");
        h.assertTrue(inventory.countItem(cost) == 1 && inventory.countItem(Items.DIRT) == 2, "wrong construction debit");
        h.assertTrue(new DroneOrders(order).prepare(player, 6) == Status.NOTHING, "paid cell requeued");
        h.assertTrue(inventory.countItem(cost) == 1 && inventory.countItem(Items.DIRT) == 2,
                "checking the completed order spent stock");
        for (var cell : layout.cells()) {
            var pos = frame.position(at, Direction.EAST, cell.x(), cell.y(), cell.z());
            if (pos.equals(veto) || pos.equals(at) || pos.equals(at.above())) continue;
            h.assertTrue(level.getBlockEntity(pos) instanceof GhostBlockEntity remaining
                    && remaining.wantsRobot(level.getGameTime())
                    && BuiltInRegistries.BLOCK.getKey(remaining.target().getBlock()).toString().equals(cell.block()),
                    "payment changed another job at " + pos);
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = GHOST_BATCH)
    public static void theStorehousePageLaysOneGhostPerBlock(GameTestHelper helper) {
        BlockPlan plan = PlanBlueprints.plan(STOREHOUSE, b -> 0).orElseThrow();
        CompoundTag page = PlanBlueprints.blueprint(STOREHOUSE, "Storehouse", b -> 0).orElseThrow();
        clear(helper);
        Blueprint.stamp(helper.getLevel(), page, helper.absolutePos(AT), Direction.NORTH, false, null, Long.MAX_VALUE);
        helper.runAfterDelay(2, () -> {
            int ghosts = count(helper, pos -> BuiltInRegistries.BLOCK.getKey(helper.getLevel().getBlockState(pos).getBlock()).equals(GHOST));
            int jobs = count(helper, pos -> helper.getLevel().getBlockEntity(pos) instanceof GhostBlockEntity ghost
                    && ghost.wantsRobot(helper.getLevel().getGameTime()));
            helper.assertTrue(jobs == plan.cells().size(), "construction robots can see " + jobs + " of " + plan.cells().size());
            helper.assertTrue(ghosts == plan.cells().size(), "ghosts " + ghosts + ", planned " + plan.cells().size());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = BUILD_BATCH, timeoutTicks = 400)
    public static void aStorehouseBuiltFromItsPageForms(GameTestHelper helper) {
        CompoundTag page = PlanBlueprints.blueprint(STOREHOUSE, "Storehouse", b -> 0).orElseThrow();
        clear(helper);
        Blueprint.stamp(helper.getLevel(), page, helper.absolutePos(AT), Direction.NORTH, true, null, Long.MAX_VALUE);
        helper.succeedWhen(() -> {
            FormedMultiblock controller = controller(helper);
            helper.assertTrue(controller != null, "no storehouse controller was built");
            helper.assertTrue(controller.isFormed(), "the storehouse built from its page did not form");
        });
    }

    /**
     * Whether a key only names blocks of mods this run doesn't load (the trip-hammer forge's Create shaft on a runtime
     * without Create): its plan is complete in the pack, where they load.
     */
    private static boolean onlyAbsentMods(ResourceLocation id, char key) {
        List<BlockMatcher> alts = MultiblockTable.INSTANCE.get(id).map(d -> d.pattern().keys().get(key)).orElse(null);
        if (alts == null || alts.isEmpty()) return false;
        for (BlockMatcher m : alts) {
            if (m.kind() != BlockMatcher.Kind.EXACT && m.kind() != BlockMatcher.Kind.TAG) return false;
            String ns = m.value().substring(0, Math.max(0, m.value().indexOf(':')));
            if (ns.equals("minecraft") || ns.equals("c") || ModList.get().isLoaded(ns)) return false;
        }
        return true;
    }

    private static FormedMultiblock controller(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos centre = helper.absolutePos(AT);
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-REACH, -2, -REACH), centre.offset(REACH, REACH, REACH))) {
            if (level.getBlockEntity(pos) instanceof FormedMultiblock f && f.definitionId().equals(STOREHOUSE)) return f;
        }
        return null;
    }

    private static void clear(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos centre = helper.absolutePos(AT);
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-REACH, 0, -REACH), centre.offset(REACH, REACH, REACH))) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-REACH, -1, -REACH), centre.offset(REACH, -1, REACH))) {
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
    }

    private static int count(GameTestHelper helper, java.util.function.Predicate<BlockPos> test) {
        BlockPos centre = helper.absolutePos(AT);
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-REACH, 0, -REACH), centre.offset(REACH, REACH, REACH))) {
            if (test.test(pos)) n++;
        }
        return n;
    }
}
