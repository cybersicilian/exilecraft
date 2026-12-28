package com.cybersicilian.exile.compat.plan.client;

import com.cybersicilian.exile.compat.plan.Design;
import com.cybersicilian.exile.compat.plan.JournalSchematic;
import com.cybersicilian.exile_core.multiblock.ConstructionOrders;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.foundation.utility.CreatePaths;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Local file exchange only. Create's table still owns the blank sheet, upload and deployment. */
final class JournalSheets {
    private JournalSheets() {}

    static String write(FrameGuide frame, Function<Character, BlockState> exact) throws IOException {
        var data = JournalSchematic.write(frame, exact);
        Path root = CreatePaths.SCHEMATICS_DIR;
        Files.createDirectories(root);
        String name = ConstructionOrders.SHEET_PREFIX + UUID.randomUUID().toString().substring(0, 8) + ".nbt";
        try (var out = Files.newOutputStream(root.resolve(name), StandardOpenOption.CREATE_NEW)) {
            NbtIo.writeCompressed(data, out);
        }
        return name;
    }

    static Design read(ItemStack held, String player) throws IOException {
        if (!(held.getItem() instanceof SchematicItem) || !player.equals(held.get(AllDataComponents.SCHEMATIC_OWNER)))
            throw new IOException("own sheet required");
        String file = held.get(AllDataComponents.SCHEMATIC_FILE);
        if (file == null || !file.endsWith(".nbt") || file.length() <= 4 || !Path.of(file).getFileName().toString().equals(file))
            throw new IOException("local sheet required");
        Path path = CreatePaths.SCHEMATICS_DIR.resolve(file);
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > 4 * 1024 * 1024)
            throw new IOException("missing or oversized schematic");
        try (var in = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            return JournalSchematic.read(NbtIo.readCompressed(in, NbtAccounter.create(16 * 1024 * 1024)), file.substring(0, file.length() - 4));
        }
    }
}
