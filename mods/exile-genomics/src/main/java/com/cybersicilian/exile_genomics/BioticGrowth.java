package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.genome.BioticLine;
import com.cybersicilian.exile.rules.genome.BioticLine.Form;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile_core.greenhouse.BioticGear;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.FarmBlock;

/** One reserved bed per house. The controller holds the actual piece, including its modifiers, until pickup. */
final class BioticGrowth {
    private static final String TAG = "biotic_growth";
    private static final int BASE_TICKS = 1200;

    private BioticGrowth() {}

    static Optional<BlockPos> bed(FormedMachine house) {
        if (!house.data().contains(TAG)) return Optional.empty();
        return Optional.of(BlockPos.of(house.data().getCompound(TAG).getLong("bed")));
    }

    private static boolean wet(ServerLevel level, BlockPos bed) {
        return GreenhouseBreeding.free(level, bed)
                && level.getBlockState(bed.below()).getValue(FarmBlock.MOISTURE) > 0;
    }

    private static ItemStack piece(FormedMachine house) {
        return ItemStack.parseOptional(house.level().registryAccess(), house.data().getCompound(TAG).getCompound("piece"));
    }

    private static boolean ready(CompoundTag job) {
        return job.getInt("elapsed") >= job.getInt("duration");
    }

    private static Component status(FormedMachine house, ServerLevel level) {
        CompoundTag job = house.data().getCompound(TAG);
        if (ready(job)) return text("ready");
        if (!MachineSettings.running(house)) return text("paused");
        if (!wet(level, bed(house).orElseThrow())) return text("water");
        return text("growing", 100 * job.getInt("elapsed") / job.getInt("duration"));
    }

    static Optional<MachinePanel.Job> job(FormedMachine house) {
        if (!(house.level() instanceof ServerLevel level) || !house.data().contains(TAG)) return Optional.empty();
        CompoundTag job = house.data().getCompound(TAG);
        BlockPos bed = bed(house).orElseThrow();
        ItemStack piece = piece(house);
        boolean done = ready(job);
        boolean growing = MachineSettings.running(house) && wet(level, bed);
        var state = done ? ProcessJob.Status.DONE : growing ? ProcessJob.Status.RUNNING : ProcessJob.Status.STOPPED;
        var chip = new MachinePanel.Chip(piece, ProcessJob.Kind.WORK, state,
                (100 * job.getInt("elapsed") / job.getInt("duration")) + "%", status(house, level));
        return Optional.of(new MachinePanel.Job(piece, List.of(chip), bed));
    }

    static void tick(FormedMachine house, ServerLevel level) {
        if (!house.data().contains(TAG)) return;
        CompoundTag job = house.data().getCompound(TAG);
        if (ready(job) || !wet(level, bed(house).orElseThrow())) return;
        int elapsed = job.getInt("elapsed") + 1;
        if (elapsed >= job.getInt("duration") && job.getBoolean("repair")) {
            var gear = BioticGear.get();
            if (gear.isEmpty()) return;
            ItemStack piece = piece(house);
            if (piece.isEmpty()) return;
            gear.get().repair(piece);
            job.put("piece", piece.save(level.registryAccess()));
        }
        job.putInt("elapsed", elapsed);
        if (ready(job) || elapsed % 20 == 0) house.changed();
    }

    static boolean use(FormedMachine house, ServerPlayer player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !(house.level() instanceof ServerLevel level)) return false;
        ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
        boolean repair = main.has(ExileGenomics.BIOTIC.get());
        boolean spear = main.is(Items.WHEAT_SEEDS) && off.is(ItemTags.WOOL);
        boolean coat = off.is(Items.WHEAT_SEEDS) && main.is(ItemTags.WOOL);
        boolean read = main.is(ExileGenomics.BREEDERS_LOUPE.get());
        if (!repair && !spear && !coat && !read) return false;
        if (!player.mayBuild() || !level.mayInteract(player, house.controllerPos())) return true;
        if (house.data().contains(TAG)) {
            if (read && ready(house.data().getCompound(TAG))) collect(house, player);
            else player.displayClientMessage(status(house, level), true);
            return true;
        }
        if (read) return false;
        if (!BreedersLoupe.carried(player)) return tell(player, "loupe");
        var gear = BioticGear.get();
        if (gear.isEmpty()) return tell(player, "missing_gear");
        var crops = CropGenetics.set(level);
        var animals = LivestockGenetics.set(level.registryAccess());
        if (crops.isEmpty() || animals.isEmpty()) return tell(player, "stock");
        ItemStack seed = spear ? main : off, wool = spear ? off : main;
        if (repair) {
            if (!gear.get().worn(main)) return tell(player, "unworn");
            BioticLine original = main.get(ExileGenomics.BIOTIC.get());
            seed = stock(player.getInventory(), original.wheat(), crops.get(), "rib");
            wool = stock(player.getInventory(), original.sheep(), animals.get(), "fleece");
        }
        var line = imprint(crops.get(), seed, animals.get(), wool);
        if (line.isEmpty()) return tell(player, repair ? "mismatch" : "stock");
        if (repair && !main.get(ExileGenomics.BIOTIC.get()).matches(line.get(), crops.get(), animals.get())) return tell(player, "mismatch");
        if (!MachineSettings.running(house)) return tell(player, "paused");
        var free = GreenhouseBreeding.freeBeds(level, house, GreenhouseCross.all(house.data(), level.registryAccess()), null);
        var bed = free.stream().filter(pos -> wet(level, pos)).findFirst();
        if (bed.isEmpty()) return tell(player, "water");
        ItemStack piece = repair ? main.copy() : gear.get().grow(spear ? Form.SPEAR : Form.COAT);
        if (piece.isEmpty()) return tell(player, "missing_gear");
        if (!repair) {
            piece.set(ExileGenomics.BIOTIC.get(), line.get());
            String name = !spear ? "coat" : line.get().rib() == BioticLine.Rib.STIFF ? "stiff_spear"
                    : line.get().fleece() == BioticLine.Fleece.CLASP ? "hook_spear" : "reed_spear";
            piece.set(net.minecraft.core.component.DataComponents.ITEM_NAME, text(name));
        }
        int duration = Math.max(1, (int) Math.ceil(BASE_TICKS / crops.get().stat(line.get().wheat(), CropGenetics.GROWTH)));
        CompoundTag job = new CompoundTag();
        job.putLong("bed", bed.get().asLong());
        job.putInt("duration", duration);
        job.putBoolean("repair", repair);
        job.put("piece", piece.save(level.registryAccess()));
        if (!player.getAbilities().instabuild) {
            job.put("seed", seed.copyWithCount(1).save(level.registryAccess()));
            job.put("wool", wool.copyWithCount(1).save(level.registryAccess()));
        }
        house.data().put(TAG, job);
        if (repair) main.shrink(1);
        if (!player.getAbilities().instabuild) {
            seed.shrink(1);
            wool.shrink(1);
        }
        house.changed();
        player.displayClientMessage(text(repair ? "repair" : "start", piece.getHoverName()), true);
        return true;
    }

    private static ItemStack stock(Inventory inventory, Genome source, GeneSet set, String gene) {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack candidate = inventory.getItem(i);
            if (gene.equals("rib") ? !candidate.is(Items.WHEAT_SEEDS) : !candidate.is(ItemTags.WOOL)) continue;
            Genome g = candidate.get(ExileGenomics.GENOME.get());
            if (g != null && BioticLine.sameSource(source, g, set, gene)) return candidate;
        }
        return ItemStack.EMPTY;
    }

    private static Optional<BioticLine> imprint(GeneSet crops, ItemStack seed, GeneSet animals, ItemStack wool) {
        Genome wheat = seed.get(ExileGenomics.GENOME.get()), sheep = wool.get(ExileGenomics.GENOME.get());
        if (wheat == null || sheep == null) return Optional.empty();
        return BioticLine.imprint(crops, wheat, animals, sheep);
    }

    private static void collect(FormedMachine house, ServerPlayer player) {
        ItemStack piece = piece(house);
        if (piece.isEmpty()) return;
        int slot = player.getInventory().getFreeSlot();
        if (slot < 0) {
            tell(player, "full");
            return;
        }
        player.getInventory().setItem(slot, piece);
        house.data().remove(TAG);
        house.changed();
        player.displayClientMessage(text("collected", piece.getHoverName()), true);
    }

    static void unforming(FormedMachine house, ServerLevel level) {
        if (!house.data().contains(TAG)) return;
        ItemStack piece = piece(house);
        CompoundTag job = house.data().getCompound(TAG);
        if (job.getBoolean("repair") || ready(job)) {
            net.minecraft.world.level.block.Block.popResource(level, house.controllerPos(), piece);
        }
        if (!ready(job)) {
            for (String key : List.of("seed", "wool")) {
                ItemStack stock = ItemStack.parseOptional(level.registryAccess(), job.getCompound(key));
                if (!stock.isEmpty()) net.minecraft.world.level.block.Block.popResource(level, house.controllerPos(), stock);
            }
        }
        house.data().remove(TAG);
        house.changed();
    }

    private static boolean tell(ServerPlayer player, String key) {
        player.displayClientMessage(text(key), true);
        return true;
    }

    static Component text(String key, Object... args) {
        return Component.translatable("exile_genomics.biotic." + key, args);
    }
}
