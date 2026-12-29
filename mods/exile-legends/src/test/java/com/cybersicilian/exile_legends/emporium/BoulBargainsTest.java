package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile.rules.character.TraitPrice;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.LimbState;
import com.cybersicilian.exile.rules.implant.Appendages;
import com.cybersicilian.exile_core.purse.BeadText;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;

import static com.cybersicilian.exile.rules.implant.LimbState.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class BoulBargainsTest {
    @Test void everyCombinationOfAdditionalOrgansSurvivesRemovalAndStaleQuotes() {
        for (int bits=0;bits<=Appendages.MAX_BITS;bits++) {
            var state=new Appendages(bits);
            for (var site : Appendages.Site.values()) {
                var before=state.at(site);
                for (var organ : Appendages.Organ.values()) {
                    var quote=state.change(site,organ);
                    boolean ok=site==organ.site && before!=organ;
                    var next=quote.perform(state,() -> { assertTrue(ok); return true; });
                    assertEquals(ok,next.isPresent());
                    if (!ok) continue;
                    var restored=new Appendages(next.orElseThrow().bits());
                    assertTrue(restored.has(organ));
                    for (var other : Appendages.Site.values())
                        if (other!=site) assertEquals(state.at(other),restored.at(other));
                    assertTrue(quote.perform(restored,() -> fail("stale")).isEmpty());
                    assertTrue(quote.perform(state,() -> false).isEmpty());
                    var removal=restored.change(site,null);
                    assertNull(removal.perform(restored,() -> true).orElseThrow().at(site));
                    assertTrue(new MeatTreatment.Addition(removal).outcome().contains("effect has ended"));
                }
            }
        }
        assertThrows(IllegalArgumentException.class,() -> new Appendages(64));
    }

    @Test void accessoryTrayRespectsAnatomyAndReceiptNamesEachTrigger() {
        var id=new java.util.UUID(8,42);
        var seen=new HashSet<Appendages.Organ>();
        for (int seed=0;seed<64;seed++) for (var site : Appendages.Site.values()) {
            var tray=Appendages.tray(site,seed,id);
            assertEquals(tray,Appendages.tray(site,seed,id));
            assertEquals(2,new HashSet<>(tray).size());
            for (var organ : tray) {
                assertEquals(site,organ.site);
                seen.add(organ);
                var order=new MeatTreatment.Addition(Appendages.NONE.change(site,organ));
                assertTrue(order.outcome().contains(organ.effect));
                assertTrue(order.outcome().contains(organ.label));
                assertTrue(order.terms().contains(organ.effect));
                assertEquals(order.cost(seed,false)*3/4,order.cost(seed,true));
            }
        }
        assertEquals(9,seen.size());
    }

    @Test void existingLivingLimbsHaveActionInstructions() {
        for (var part : LimbState.LIMBS) for (var kind : LimbState.Kind.values()) {
            if (!kind.graft() || !kind.fits(part)) continue;
            var change=LimbState.WHOLE.change(part,kind,LimbState.Trait.BUOYANT);
            var body=change.perform(LimbState.WHOLE,true,() -> true).orElseThrow();
            assertTrue(body.has(kind));
            var op=new MeatTreatment.Surgery(change);
            assertTrue(op.findings().contains("every"));
            assertTrue(op.findings().contains(LimbState.Trait.BUOYANT.effect));
            assertFalse(body.change(part,MISSING,LimbState.Trait.PLAIN).perform(body,true,() -> true).orElseThrow().has(kind));
        }
    }

    @Test void theTrayIsStableThroughReopeningButChangesBetweenVisitsSidesAndPatients() {
        var id = new java.util.UUID(14,25);
        var results = new HashSet<String>();
        var other = new java.util.UUID(15,26);
        boolean differentPatients=false, differentSides=false;
        for (long seed=0;seed<128;seed++) for (var part : LimbState.LIMBS) {
            var tray = GraftTray.roll(seed,id,part,LimbState.WHOLE);
            assertEquals(tray,GraftTray.roll(seed,id,part,LimbState.WHOLE));
            assertEquals(2,tray.size());
            assertNotEquals(tray.getFirst().next(),tray.getLast().next());
            differentPatients |= !tray.equals(GraftTray.roll(seed,other,part,LimbState.WHOLE));
            if (part==BodyPart.LEFT_ARM) differentSides |= tray.getFirst().next()!=GraftTray.roll(seed,id,BodyPart.RIGHT_ARM,LimbState.WHOLE).getFirst().next();
            for (var change : tray) {
                assertTrue(change.allowed(LimbState.WHOLE,true));
                assertTrue(change.after().graft());
                assertNotEquals(LimbState.Trait.PLAIN,change.next());
                results.add(change.after().name()+"/"+change.next().name());
                var op = new MeatTreatment.Surgery(change);
                assertTrue(op.outcome().contains(change.next().effect));
                assertTrue(op.action().contains(change.next().title));
            }
        }
        assertEquals(32,results.size());
        assertTrue(differentPatients && differentSides);
    }

    @Test void aSoldGraftKeepsItsExactTraitThroughAnotherAmputation() {
        var shelf = new SpecimenShelf();
        var donor = new java.util.UUID(5,4);
        var buyer = new java.util.UUID(5,6);
        var part = BodyPart.RIGHT_LEG;
        var cut = new LimbState.Change(part,RANARI,MISSING,LimbState.Trait.BUOYANT,LimbState.Trait.PLAIN);
        assertTrue(shelf.exchange(donor,"human",cut,null,() -> true));
        var data = shelf.save();
        data.add(data.getCompound(0).copy());
        shelf.load(data);
        assertEquals(1,shelf.forPart(part).size());
        var jar = shelf.forPart(part).getFirst();
        assertEquals("Buoyant Ranari Hopper",jar.label(buyer));
        var wrong = LimbState.WHOLE.change(part,RANARI,LimbState.Trait.GILLED);
        assertFalse(shelf.exchange(buyer,"human",wrong,jar,() -> fail("wrong trait")));
        var right = LimbState.WHOLE.change(part,jar.fitting(buyer),jar.inherited(buyer));
        assertTrue(shelf.exchange(buyer,"human",right,jar,() -> true));
        assertTrue(shelf.exchange(buyer,"human",cut,null,() -> true));
        assertEquals(jar.trait(),shelf.forPart(part).getFirst().inherited(donor));
    }

    @Test void aNaturalLimbCanBeReclaimedOrExpressALatentTraitInAnotherPatient() {
        var donor = new java.util.UUID(5,4);
        var patient = new java.util.UUID(5,6);
        var part = BodyPart.RIGHT_ARM;
        var shelf = new SpecimenShelf();
        var cut = new LimbState.Change(part,FLESH,MISSING);
        var missing = cut.perform(LimbState.WHOLE,true,() -> true).orElseThrow();
        assertTrue(shelf.exchange(donor,"human",cut,null,() -> true));
        var jar = shelf.forPart(part).getFirst();
        var latent = jar.inherited(patient);
        assertNotEquals(LimbState.Trait.PLAIN,latent);
        var transplant = LimbState.WHOLE.change(part,jar.fitting(patient),latent);
        var fitted = transplant.perform(LimbState.WHOLE,true,() -> true).orElseThrow();
        assertEquals(latent,fitted.trait(part));
        assertEquals(1,fitted.effects(part,1).size());
        var retrieve = missing.change(part,jar.fitting(donor),jar.inherited(donor));
        assertTrue(shelf.exchange(donor,"human",retrieve,jar,
                () -> retrieve.perform(missing,true,() -> true).orElseThrow().equals(LimbState.WHOLE)));
        assertFalse(shelf.exchange(patient,"human",transplant,jar,() -> fail("already claimed")));
    }

    @Test void onlyTheFirstPayingBuyerTakesTheActualSavedLimb() {
        var world = new EmporiumData();
        var owner = java.util.UUID.randomUUID();
        var other = java.util.UUID.randomUUID();
        var part = BodyPart.LEFT_ARM;
        var amputation = new LimbState.Change(part,FLESH,MISSING);
        var shelf = world.specimens;
        assertFalse(shelf.exchange(owner,"mantlefolk",amputation,null,() -> false));
        assertTrue(shelf.forPart(part).isEmpty());
        assertTrue(shelf.exchange(owner,"mantlefolk",amputation,null,() -> true));
        var jar = shelf.forPart(part).getFirst();
        var loaded = EmporiumData.load(world.save(new net.minecraft.nbt.CompoundTag(),null),null).specimens;
        assertEquals(java.util.List.of(jar),loaded.forPart(part));
        assertEquals("Your Own Left Arm",jar.label(owner));
        assertTrue(jar.label(other).endsWith("Krakeni Tentacle"));
        assertNotEquals(LimbState.Trait.PLAIN,jar.inherited(other));
        assertEquals(FLESH,jar.fitting(owner));
        var purchase = LimbState.WHOLE.change(part,KRAKENI,jar.inherited(other));
        var wrong = LimbState.WHOLE.change(BodyPart.RIGHT_ARM,KRAKENI,jar.inherited(other));
        assertFalse(loaded.exchange(other,"human",wrong,jar,() -> fail("wrong side")));
        assertFalse(loaded.exchange(other,"human",purchase,jar,() -> false));
        assertEquals(java.util.List.of(jar),loaded.forPart(part));
        assertTrue(loaded.exchange(other,"human",purchase,jar,() -> true));
        assertTrue(loaded.forPart(part).isEmpty());
        assertFalse(loaded.exchange(owner,"mantlefolk",new LimbState.Change(part,MISSING,FLESH),jar,
                () -> fail("charged twice")));
    }

    @Test void metalNeverBecomesFleshAndTheShelfTurnsOver() {
        var shelf = new SpecimenShelf();
        var owner = java.util.UUID.randomUUID();
        var part = BodyPart.LEFT_LEG;
        shelf.exchange(owner,"human",new LimbState.Change(part,POWER,MISSING),null,() -> true);
        assertTrue(shelf.forPart(part).isEmpty());
        var cut = new LimbState.Change(part,MERROW,MISSING);
        shelf.exchange(owner,"human",cut,null,() -> true);
        var first = shelf.forPart(part).getFirst();
        for (int i=0;i<4;i++) shelf.exchange(owner,"human",cut,null,() -> true);
        assertEquals(4,shelf.forPart(part).size());
        assertFalse(shelf.forPart(part).contains(first));
        var buy = new LimbState.Change(part,MISSING,MERROW);
        assertFalse(shelf.exchange(owner,"human",buy,first,() -> fail("stale jar")));
        assertTrue(shelf.exchange(owner,"human",buy,shelf.forPart(part).getFirst(),() -> true));
        assertEquals(3,shelf.forPart(part).size());
    }

    @Test void surgicalAmountsUseThePurseGlyphsAndNarrateInWords() {
        String text = MeatLab.Procedure.paid(13645);
        assertEquals("Paid " + BeadText.format(13645),text);
        assertEquals(3,text.chars().filter(c -> BeadText.isIcon((char)c)).count());
        assertEquals("Paid 1 sapphire bead 36 topaz beads 45 garnet beads",BeadText.readable(text));
    }

    @Test void surgeryReceiptsNameTheSideAndDescribeTheActualChange() {
        var ids = new HashSet<String>();
        for (var part : LimbState.LIMBS) for (var kind : LimbState.Kind.values()) {
            if (!kind.fits(part)) continue;
            var before = kind == LimbState.Kind.FLESH ? LimbState.Kind.MISSING : LimbState.Kind.FLESH;
            var op = new MeatTreatment.Surgery(new LimbState.Change(part,before,kind));
            assertTrue(ids.add(op.id()));
            assertTrue(op.title().contains(MeatTreatment.Surgery.side(part)));
            assertTrue(op.outcome().contains(MeatTreatment.Surgery.side(part)));
            assertTrue(op.outcome().contains(op.effect()));
            assertEquals(op.cost(74,false)*3/4,op.cost(74,true));
            assertTrue(op.cost(74,true)>0);
        }
    }

    @Test void personalValuationsAreStableAndBounded() {
        var amounts = new HashSet<Long>();
        for (long visitor=0; visitor<256; visitor++) {
            long price = BoulBargains.beads(100,visitor,4);
            assertEquals(price,BoulBargains.beads(100,visitor,4));
            assertTrue(price >= 80 && price <= 120);
            amounts.add(price);
        }
        assertTrue(amounts.size()>20);
        assertEquals(1,BoulBargains.beads(1,1,1));
    }

    @Test void lensDiscountAppliesToBothCountersWithoutRoundingToZero() {
        var fees = new HashSet<Long>();
        for (int i=0;i<100;i++) {
            String flaw = "flaw"+i;
            long fee = BoulBargains.fee(flaw,73,false);
            assertTrue(fee>=4000 && fee<=30000);
            assertEquals(fee*3/4,BoulBargains.fee(flaw,73,true));
            assertEquals(BoulBargains.beads(400,i,0)*3/4,BoulBargains.beads(400,i,0,true));
            fees.add(fee);
        }
        assertTrue(fees.size()>6);
        assertEquals(1,BoulBargains.beads(1,1,1,true));
    }

    @Test void everyDistinctLeafIsRequiredEvenAfterReload() {
        var pages = BoulContract.PAGES;
        assertTrue(pages.size()>100);
        assertEquals(pages.size(), new HashSet<>(pages).size());
        var save = new EmporiumData();
        var id = java.util.UUID.randomUUID();
        var read = new java.util.BitSet();
        assertFalse(BoulContract.record(read,-1));
        assertFalse(BoulContract.record(read,pages.size()));
        for (int i=pages.size()-1;i>0;i--) assertTrue(BoulContract.record(read,i));
        save.pages.put(id,read);
        var load = EmporiumData.load(save.save(new net.minecraft.nbt.CompoundTag(),null),null);
        assertTrue(load.bookmark(java.util.UUID.randomUUID()).isEmpty());
        var copy = load.bookmark(id);
        assertFalse(BoulContract.complete(copy));
        assertTrue(BoulContract.record(copy,0));
        assertFalse(BoulContract.complete(load.bookmark(id)));
        assertTrue(BoulContract.complete(copy));
        assertFalse(BoulContract.record(copy,0));
    }

    @Test void unavailableTagsNeverQuoteAnUnpayablePrice() {
        var card = new BoulMarket.Card(null,"123","...","...","",false,false);
        assertEquals("You can't afford me",card.tag());
        assertFalse(card.available());
        assertEquals("Sold",new BoulMarket.Card(null,"123","...","...","",true,false).tag());
    }

    @Test void waiverBelongsToOneCharacterAndSurvivesReload() {
        var d = new EmporiumData();
        var id = java.util.UUID.randomUUID();
        d.signatories.add(id);
        d.furnished = true;
        var copy = EmporiumData.load(d.save(new net.minecraft.nbt.CompoundTag(),null),null);
        assertEquals(java.util.Set.of(id), copy.signatories);
        assertTrue(copy.furnished);
        var legacy = EmporiumData.load(new net.minecraft.nbt.CompoundTag(),null);
        assertFalse(legacy.furnished);
        assertTrue(legacy.signatories.isEmpty());
    }
    @Test void noTwoLotsInitiallyAskForTheSameTrait() {
        var eligible = new ArrayList<TraitPrice>();
        for (int i=0; i<20; i++) eligible.add(new TraitPrice(i%2==0,"t"+i,"Trait "+i,"Effect "+i,"body"));
        for (int seed=0; seed<200; seed++) {
            var prices = BoulBargains.prices(seed, eligible, 14);
            assertEquals(prices, BoulBargains.prices(seed, eligible, 14));
            var traits = prices.stream().filter(Objects::nonNull).toList();
            assertTrue(traits.size() == 9 || traits.size() == 10);
            assertEquals(traits.size(),new HashSet<>(traits).size());
            assertTrue(traits.stream().anyMatch(TraitPrice::forfeit));
            assertTrue(traits.stream().anyMatch(t -> !t.forfeit()));
        }
    }

    @Test void fallsBackToMoneyWhenNoTraitsRemain() {
        assertTrue(BoulBargains.prices(44L,List.of(),13).stream().allMatch(Objects::isNull));
        var sight = new TraitPrice(false,"achromatopsia","Color Sight","The world turns gray.","senses");
        var prices = BoulBargains.prices(44L,List.of(sight),13);
        assertEquals(1,prices.stream().filter(Objects::nonNull).count());
        assertTrue(BoulBargains.pitch(sight).contains("colors"));
        assertTrue(BoulBargains.consequence(sight).contains("Permanent"));
    }

    @Test void customTraitsReceiveNamesMechanicalEffectsAndTerms() {
        var boon = new TraitPrice(true,"custom","Soft Shoe","Silences falls.","stealth");
        var flaw = new TraitPrice(false,"other","Leaden Feet","You sink.","moving");
        for (var t : List.of(boon,flaw)) {
            assertTrue(BoulBargains.pitch(t).contains(t.name()));
            assertTrue(BoulBargains.consequence(t).contains(t.effect()));
        }
        assertTrue(BoulBargains.consequence(boon).contains("never regain"));
        assertTrue(BoulBargains.consequence(flaw).contains("Permanent flaw"));
    }
}
