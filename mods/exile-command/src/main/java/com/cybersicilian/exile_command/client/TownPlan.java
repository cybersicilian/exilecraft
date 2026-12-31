package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.net.CampNetwork;
import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;

/** The first seven choices are the ordinary area and blueprint tools. No alternate order path. */
final class TownPlan {
    private TownPlan() {}

    enum Choice {
        YARD("yard", DistrictKind.STOCKPILE), WOOD("wood", DistrictKind.WOODLOT),
        MINE("mine", DistrictKind.MINE), FIELD("field", DistrictKind.FIELD),
        LODGE("lodge", "camp_lodge", FieldGlyph.HOME), FARM("farm", "croft", FieldGlyph.CROFT),
        SHED("shed", "wrights_shed", FieldGlyph.BENCH),
        PAINT("paint", CivicGlyph.PAINT), BUILD("build", CivicGlyph.BUILD),
        SIGN("settle", CivicGlyph.CAMP), CAMP("camp", CivicGlyph.CAMP),
        CREW("crew", CivicGlyph.WORKERS), BEDS("beds", CivicGlyph.BEDS),
        LOGS("logs", CivicGlyph.GOODS), STONE("stone", CivicGlyph.GOODS),
        SKILLS("skills", CivicGlyph.SKILLS), FREE("free", CivicGlyph.WORKERS),
        GOODS("goods", CivicGlyph.GOODS), TOOLS("tools", CivicGlyph.AREA), TOWN("town", CivicGlyph.TOWNS),
        JOBS("jobs", CivicGlyph.JOBS), WORKS("works", CivicGlyph.WORKS), ZONES("zones", CivicGlyph.ZONES);

        final String key;
        final DistrictKind area;
        final String plan;
        private final CivicGlyph civic;
        private final FieldGlyph field;

        Choice(String key, DistrictKind area) { this(key, area, "", FieldGlyph.of(area), null); }
        Choice(String key, String plan, FieldGlyph field) { this(key, null, "exile_command:stamp/" + plan, field, null); }
        Choice(String key, CivicGlyph civic) { this(key, null, "", null, civic); }
        Choice(String key, DistrictKind area, String plan, FieldGlyph field, CivicGlyph civic) {
            this.key = key;
            this.area = area;
            this.plan = plan;
            this.field = field;
            this.civic = civic;
        }
        void icon(GuiGraphics g, int cx, int cy) {
            if (field != null) field.center(g, cx, cy);
            else civic.draw(g, cx - 5, cy - 5);
        }
    }

    static final List<Choice> BRUSHES = List.of(Choice.YARD, Choice.WOOD, Choice.MINE, Choice.FIELD,
            Choice.LODGE, Choice.FARM, Choice.SHED);
    static final List<Choice> MANAGE = List.of(Choice.CAMP, Choice.ZONES, Choice.WORKS, Choice.CREW,
            Choice.SKILLS, Choice.JOBS, Choice.GOODS);
    static final List<Choice> FIGURES = List.of(Choice.CAMP, Choice.CREW, Choice.BEDS, Choice.CREW, Choice.FREE);
    static final List<Choice> TOP = List.of(Choice.CAMP, Choice.CREW, Choice.BEDS, Choice.LOGS,
            Choice.STONE, Choice.ZONES, Choice.WORKS, Choice.JOBS);
    static final List<Choice> BOTTOM = List.of(Choice.YARD, Choice.WOOD, Choice.MINE, Choice.FIELD,
            Choice.PAINT, Choice.LODGE, Choice.FARM, Choice.SHED, Choice.BUILD, Choice.SIGN);

    /** The server owns eligibility. Any change to the reviewed offer invalidates the second click. */
    record Signature(UUID town, long revision, boolean empty, boolean space, boolean review, boolean pending) {
        boolean accepts(Signature now) {
            return empty && space && !pending && equals(now);
        }
    }

    /** Never infer a completed building, hired worker or usable storage from a marker. */
    record Status(boolean empty, boolean active, boolean planned, int yards, boolean undersized,
                  boolean stopped, int woodlots, int mines, boolean lumberPaused, boolean stonePaused,
                  boolean canStart, CampNetwork.Next next) {
        Choice suggestion() {
            if (!empty && !active) return Choice.CAMP;
            if (yards == 0) {
                if (stopped) return Choice.ZONES;
                if (!planned || undersized) return Choice.YARD;
            }
            if (woodlots == 0) return Choice.WOOD;
            if (mines == 0) return Choice.MINE;
            if (lumberPaused || stonePaused) return Choice.ZONES;
            if (empty) return null;
            if (yards == 0) return Choice.ZONES;
            return switch (next) {
                case EDGE, HAMMER, TWIGS, FIBRE, GRAIN -> Choice.ZONES;
                case KNIFE, PICK, AXE, KAMA, BAKE -> Choice.CREW;
                default -> Choice.WORKS;
            };
        }
    }
}
