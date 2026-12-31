package com.cybersicilian.exile_command.net;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_command.net.WorkDirectory.*;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WorkDirectoryTest {
    @Test void visiblePeopleCanChangeWithoutRetargetingTheReviewedOrder() {
        var home = new UUID(1, 2);
        var person = new CampNetwork.Resident(742,"Elin Finch","toolsmith","available",
                com.cybersicilian.exile_command.role.Task.WORKING, true);
        var faces = java.util.stream.IntStream.rangeClosed(1, Census.LIMIT)
                .mapToObj(i -> new Face(new UUID(1,i),person)).toList();
        var counts = new Counts(164,173,104,7);
        var a = new Roll(home,14,"Alderwick",counts,"",0,new Census(162,28,28,faces));
        var b = new Roll(home,14,"Alderwick",counts,"",0,Census.NONE);
        assertTrue(a.sameOrders(b));
        assertFalse(a.sameOrders(null));
        assertFalse(a.sameOrders(new Roll(home,15,"Alderwick",counts,"",0)));
        assertFalse(a.sameOrders(new Roll(home,14,"Alderwick",counts,"toolsmith",1)));
        assertFalse(a.sameOrders(new Roll(new UUID(2,2),14,"Alderwick",counts,"",0)));
        var buf = Unpooled.buffer();
        try {
            Roll.CODEC.encode(buf,a);
            Roll.CODEC.encode(buf,b);
            assertEquals(a,Roll.CODEC.decode(buf));
            assertEquals(b,Roll.CODEC.decode(buf));
            assertFalse(buf.isReadable());
        } finally { buf.release(); }
    }

    @Test void previewBedsAndBillScaleTogetherWithoutChangingStoredQuantities() {
        var q=new PlanCosts.Quote("camp_lodge","birch",List.of(new PlanCosts.Line("minecraft:white_bed",4,1)),4);
        var buffer=Unpooled.buffer();
        try {
            PlanCosts.Quote.CODEC.encode(buffer,q);
            var quote=PlanCosts.Quote.CODEC.decode(buffer);
            assertEquals(q,quote);
            assertEquals(12,quote.futureBeds(3));
            assertEquals(11,quote.shortage(3));
            assertEquals(4,quote.futureBeds(1));
            var catalog=new PlanCosts(new UUID(2,3),List.of(quote));
            PlanCosts.CODEC.encode(buffer,catalog);
            assertEquals(catalog,PlanCosts.CODEC.decode(buffer));
            assertFalse(buffer.isReadable());
        } finally { buffer.release(); }
    }

    @Test void inputAndWorkshopReportsSurviveTheWire() {
        var b=Unpooled.buffer();
        try {
            for (var kind:com.cybersicilian.exile.rules.work.ShiftIssue.Kind.values()) {
                var issue=new com.cybersicilian.exile.rules.work.ShiftIssue(kind,"ingots");
                var report=new PostingNetwork.Crew(5,6,Optional.of(issue));
                PostingNetwork.Crew.CODEC.encode(b,report);
                assertEquals(report,PostingNetwork.Crew.CODEC.decode(b));
                assertFalse(b.isReadable());
            }
        } finally { b.release(); }
    }

    @Test void openingAndShiftAreBoundToOneNamedWorker() {
        var home = new UUID(1, 2);
        var person = new UUID(1, 123);
        var peer = new Peer(new UUID(1, 43),"Liv Hill",48);
        var desk = new Workplace(1, List.of("ingots"), Optional.of(peer));
        var role = new Trade("toolsmith", "smithing", "workshop", "tools", Optional.of(desk));
        var catalog = new Catalog(home, List.of(role), List.of("construction","smithing","reading","alchemy"));
        var q = new SkillNetwork.Query(home, role.id(), 0,0,0);
        var change = new SkillNetwork.Change(person, "", false);
        var find = new Find(new SkillNetwork.Request(11,q,Optional.of(change)),new Filter("",true,Optional.of(person)));
        var order = new PostingNetwork.Post(find,new PostingNetwork.Opening(5,6,1,8,role.skill()));
        var ref = new PostingNetwork.Follow(home, person, role.id(), 11);
        var reply = new PostingNetwork.Reading(ref,34,false,true,true,Optional.of(new PostingNetwork.Yield("tools",.35)),new PostingNetwork.Crew(6,6));
        var b=Unpooled.buffer();
        try {
            Catalog.CODEC.encode(b, catalog);
            PostingNetwork.Post.CODEC.encode(b, order);
            PostingNetwork.Follow.CODEC.encode(b, ref);
            PostingNetwork.Reading.CODEC.encode(b, reply);
            assertEquals(catalog,Catalog.CODEC.decode(b));
            assertEquals(order,PostingNetwork.Post.CODEC.decode(b));
            assertEquals(ref,PostingNetwork.Follow.CODEC.decode(b));
            assertEquals(reply,PostingNetwork.Reading.CODEC.decode(b));
            assertFalse(b.isReadable());
        } finally { b.release(); }
    }

    @Test void optionalCompanionsKeepTheOriginalQueryOrderAndSelection() {
        var town = new UUID(1, 2);
        var resident = new UUID(5, 98);
        var row = new Trade("bookbinder", "reading", "study", "books");
        var index = new Catalog(town, List.of(row));
        var query = new SkillNetwork.Query(town, row.id(), 0, 0, 2);
        var change = new SkillNetwork.Change(resident, "", false);
        var filter = new Filter("Nessa Vale", true, Optional.of(resident));
        var find = new Find(new SkillNetwork.Request(78, query, Optional.of(change)), filter);
        var buffer = Unpooled.buffer();
        try {
            Catalog.CODEC.encode(buffer, index);
            Find.CODEC.encode(buffer, find);
            SkillNetwork.Request.CODEC.encode(buffer, find.request());
            assertEquals(index, Catalog.CODEC.decode(buffer));
            assertEquals(find, Find.CODEC.decode(buffer));
            assertEquals(find.request(), SkillNetwork.Request.CODEC.decode(buffer));
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }
}
