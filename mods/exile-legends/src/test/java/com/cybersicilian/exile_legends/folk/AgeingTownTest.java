package com.cybersicilian.exile_legends.folk;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.folk.Ageing;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_legends.dead.DeadRules;
import com.cybersicilian.exile_legends.dead.Departed;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * A seeded town lived for 300 seen days (#3329, ageing #1898): Commons' {@link Settlement#step}, then the folk's day
 * ({@link FolkRules#day}), then the day's ageing ({@link AgeHooks#count}) and its deaths ({@link DeadRules#depart}),
 * in the order the hooks run them. The town never holds more grown people than it has bedrooms, the specialist does
 * not age or die of age, and everyone who dies of age is grieved and leaves a record with a coffin to bury.
 */
class AgeingTownTest {
    static final int BEDROOMS = 8, DAYS = 300;

    @Test
    void aTownLivesThreeHundredSeenDays() {
        Random ids = new Random(1898);
        Settlement s = new Settlement(new UUID(1898, 3329), "Longyear", 0);
        s.rooms.put(RoomType.BEDROOM, BEDROOMS);
        s.rooms.put(RoomType.FARMHOUSE, 2);
        CommodityRegistry goods = CommodityRegistry.defaults();
        Map<String, Profession> jobs = Profession.defaults();
        Map<UUID, Folk> folk = new HashMap<>();
        Map<UUID, Departed> dead = new LinkedHashMap<>();

        // Six settlers and a specialist; two bedrooms stand free. Three settlers arrive close to turning elder.
        int[] ages = {0, 20, 60, 150, 160, 165};
        for (int age : ages) {
            Townsperson p = new Townsperson(new UUID(ids.nextLong(), ids.nextLong()), null);
            p.profession = "farmer";
            s.people.add(p);
            Folk f = FolkRules.create(p.id, s.id, FolkRulesTest.BOOK, new Random(p.id.getMostSignificantBits()));
            f.age = age;
            folk.put(p.id, f);
        }
        Townsperson specialist = new Townsperson(new UUID(ids.nextLong(), ids.nextLong()), "healer");
        s.people.add(specialist);
        Folk healer = FolkRules.create(specialist.id, s.id, FolkRulesTest.BOOK, new Random(7));
        folk.put(specialist.id, healer);
        s.freeBedrooms = BEDROOMS - s.people.size();
        s.freeBeds = s.freeBedrooms;

        int ofAge = 0, turnedElder = 0;
        for (long day = 1; day <= DAYS; day++) {
            s.market.addStock("grain", 40);   // the fields are not the test: the town eats
            Settlement.DayReport report = s.step(goods, jobs, () -> new UUID(ids.nextLong(), ids.nextLong()));
            for (Townsperson p : s.people) {   // a newcomer gets their record as FolkHooks.ensure gives it
                if (folk.containsKey(p.id)) continue;
                Folk f = FolkRules.create(p.id, s.id, FolkRulesTest.BOOK, new Random(p.id.getMostSignificantBits()));
                f.age = AgeHooks.arrival(s, p);
                folk.put(p.id, f);
            }
            FolkRules.day(s, folk, FolkRulesTest.BOOK, jobs, day, new Random(s.id.getLeastSignificantBits() ^ day * 31),
                    report.fedFraction());

            List<Townsperson> dying = AgeHooks.count(s, folk, day);
            for (Townsperson p : s.people) {
                Folk f = folk.get(p.id);
                if (!p.isSpecialist() && !p.isChild(s.day) && Ageing.turnsElder(f.age)) {
                    turnedElder++;
                    assertTrue(f.memories().stream().anyMatch(m -> m.kind().equals("slowing_down")),
                            "day " + day + ": turning elder is remembered");
                }
            }
            for (Townsperson p : dying) {
                assertFalse(p.isSpecialist(), "day " + day + ": a specialist died of age");
                assertTrue(Ageing.elder(folk.get(p.id).age), "day " + day + ": only an elder dies of age");
                String name = folk.get(p.id).name;
                s.remove(p.id);                    // FolkHooks.die: off the town's books,
                folk.remove(p.id);                 // and out of the folk ledger;
                List<Folk> town = s.people.stream().map(o -> folk.get(o.id)).toList();
                Departed d = DeadRules.depart(s, p, name, day, "of old age", false, dead, town);   // DeadHooks.died
                ofAge++;
                assertSame(d, dead.get(p.id), "day " + day + ": the dead are on record");
                assertEquals("of old age", d.how);
                assertTrue(DeadRules.leavesCoffin(d), "day " + day + ": a death of age leaves a coffin");
                for (Folk f : town) {
                    assertTrue(f.memories().stream().anyMatch(m -> p.id.equals(m.about())),
                            "day " + day + ": " + f.name + " remembers " + name + "'s death");
                }
            }

            long roomed = s.people.stream().filter(p -> p.ownsBedroom).count();
            assertTrue(s.freeBedrooms >= 0, "day " + day + ": free bedrooms went below none");
            assertTrue(roomed <= BEDROOMS, "day " + day + ": " + roomed + " people hold " + BEDROOMS + " bedrooms");
            assertEquals(BEDROOMS, roomed + s.freeBedrooms, "day " + day + ": every bedroom is held or free");
            assertTrue(s.person(specialist.id).isPresent(), "day " + day + ": the specialist is still in town");
        }

        assertEquals(0, healer.age, "a specialist does not age");
        // 150, 160 and 165 seen days grown at the start: by day 300 each is past ELDER_AT + LIFE_AFTER, where death is sure.
        assertTrue(turnedElder >= 3, "the three oldest turned elder: " + turnedElder);
        assertTrue(ofAge >= 3, "the three oldest died of age: " + ofAge);
        assertEquals(ofAge, dead.size());
    }
}
