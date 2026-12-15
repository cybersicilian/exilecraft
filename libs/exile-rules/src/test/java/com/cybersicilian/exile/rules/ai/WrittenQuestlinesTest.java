package com.cybersicilian.exile.rules.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.ai.ClaimJudge.Stance;
import com.cybersicilian.exile.rules.ai.ClaimJudge.Verdict;
import com.cybersicilian.exile.rules.ai.WrittenQuestlines.Text;
import com.cybersicilian.exile.rules.realm.codec.Tree;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.story.ActBand;
import com.cybersicilian.exile.rules.story.ArcShape;
import com.cybersicilian.exile.rules.story.Archetype;
import com.cybersicilian.exile.rules.story.Cast;
import com.cybersicilian.exile.rules.story.Hook;
import com.cybersicilian.exile.rules.story.Mood;
import com.cybersicilian.exile.rules.story.Questline;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.Role;
import com.cybersicilian.exile.rules.story.Telling;
import com.cybersicilian.exile.rules.story.Tenor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** A questline's hook through the writer (#3466): checked text replaces the template and is kept; an invented name leaves it. */
public class WrittenQuestlinesTest {
    private static final Ref PATRON = new Ref.PersonRef(new PersonId(3));
    private static final Ref HOUSE = new Ref.HouseRef(new HouseId(1));
    private static final Questline Q = new Questline("vengeance:412", Archetype.VENGEANCE, Optional.empty(),
            ArcShape.VENGEANCE, new Hook(Hook.Kind.KIN_SLAIN, 412L, 848), new ActBand(1, 2),
            List.of(new Cast(Role.PATRON, PATRON), new Cast(Role.RIVAL, HOUSE)), List.of(), List.of(),
            Telling.of(Tenor.REVENGE, Mood.GRIM), "story.vengeance");
    private static final Function<Ref, String> NAMES = r -> r.equals(PATRON) ? "Maren Holt" : "House Vael";
    private static final String TEMPLATE = "Maren Holt seeks a sword arm; she holds court at Greywater.";
    private static final ClaimJudge YES = (s, p) -> CompletableFuture.completedFuture(
            p.claims().stream().map(c -> new Verdict(Stance.SUPPORTS, 0.9)).toList());

    private static final Piece CHECKED = new Piece("They say Maren Holt holds court at Greywater and wants her kin"
            + " avenged on House Vael.", List.of(new Piece.Claim("Maren Holt holds court at Greywater", "questline:vengeance:412"),
            new Piece.Claim("her kin was slain", "event:412"), new Piece.Claim("House Vael is the rival", "cast:rival")));
    private static final Piece INVENTED = new Piece("They say old Tobren holds court at Greywater.",
            List.of(new Piece.Claim("someone holds court at Greywater", "questline:vengeance:412")));

    /** The live service as Exile Core builds it: a Scribe over a fake writer that hands out its pieces in order. */
    private static WrittenFacts.Service service(Piece... pieces) {
        List<Piece> left = new ArrayList<>(List.of(pieces));
        Writer writer = (sheet, brief, note) -> CompletableFuture.completedFuture(
                left.isEmpty() ? Optional.empty() : Optional.of(left.remove(0)));
        Scribe scribe = new Scribe("claude-opus-5-5", writer, YES, new Budget(40, 600, 0, () -> 0L), Answers.inMemory());
        return scribe::write;
    }

    private static Sheet sheet() {
        return WrittenQuestlines.sheet(Q, TEMPLATE, NAMES, List.of("Greywater"), turn -> "the spring of year " + (turn / 4));
    }

    /** What the story ledger keeps, as a save would: the written hooks, gained after the ledger was. */
    public record Kept(int turn, @Tree.Sparse List<Text> written) {
    }

    @Test
    void theSheetCarriesTheCastTheWrongAndItsDate() {
        Sheet s = sheet();
        assertEquals("questline", s.kind());
        assertEquals(List.of("Maren Holt", "House Vael", "Greywater"), s.names());
        assertEquals(Optional.of(new Sheet.Fact("questline:vengeance:412", TEMPLATE, "")), s.fact("questline:vengeance:412"));
        assertEquals("the spring of year 212", s.fact("event:412").orElseThrow().date());
        assertEquals("Maren Holt is the patron of it.", s.fact("cast:patron").orElseThrow().text());
        assertEquals("grim", s.voice());
        assertTrue(s.tags().isEmpty(), "a hook everyone reads carries no one's tags");
    }

    @Test
    void aCheckedTextReplacesTheHookAndIsKeptAcrossAReload() {
        Optional<Text> text = WrittenQuestlines.write(service(CHECKED), Q, sheet(), TEMPLATE).join();
        assertEquals(Optional.of(new Text("vengeance:412", TEMPLATE, CHECKED.text())), text);
        assertEquals(CHECKED.text(), WrittenQuestlines.shown(text, Q.id(), TEMPLATE));

        Object saved = Tree.encode(new Kept(7, List.of(text.orElseThrow())));
        Kept loaded = (Kept) Tree.decode(saved, Kept.class);
        Optional<Text> again = loaded.written().stream().filter(t -> t.questline().equals(Q.id())).findFirst();
        assertEquals(CHECKED.text(), WrittenQuestlines.shown(again, Q.id(), TEMPLATE));
        assertFalse(WrittenQuestlines.wanted(again, TEMPLATE), "a kept hook is not asked for again");
    }

    @Test
    void aLedgerSavedBeforeWrittenHooksReadsWithNone() {
        Kept loaded = (Kept) Tree.decode(Map.of("turn", 7), Kept.class);
        assertEquals(List.of(), loaded.written());
    }

    @Test
    void anInventedNameLeavesTheTemplate() {
        Optional<Text> text = WrittenQuestlines.write(service(INVENTED, INVENTED), Q, sheet(), TEMPLATE).join();
        assertEquals(Optional.empty(), text);
        assertEquals(TEMPLATE, WrittenQuestlines.shown(text, Q.id(), TEMPLATE));
    }

    @Test
    void theServiceOffLeavesTheTemplate() {
        WrittenFacts.Service off = (sheet, brief, template) -> CompletableFuture.completedFuture(
                new Scribe.Written(template, Scribe.Source.TEMPLATE_OFF, List.of()));
        assertEquals(Optional.empty(), WrittenQuestlines.write(off, Q, sheet(), TEMPLATE).join());
    }

    @Test
    void aRecastHookTellsItsTemplateUntilWrittenAnew() {
        Optional<Text> kept = Optional.of(new Text(Q.id(), TEMPLATE, CHECKED.text()));
        String recast = "Maren Holt seeks a sword arm; she holds court at Stonebridge.";
        assertEquals(recast, WrittenQuestlines.shown(kept, Q.id(), recast));
        assertTrue(WrittenQuestlines.wanted(kept, recast));
    }
}
