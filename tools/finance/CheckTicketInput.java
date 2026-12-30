package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Products.*;
import static com.cybersicilian.exile_commons.finance.TicketInput.*;

public final class CheckTicketInput {
    private static TicketInput type(Field f,String value) {
        var entry=new TicketInput(f,f.initial());
        for(char digit:value.toCharArray()) entry.digit(digit-'0');
        return entry;
    }
    public static void main(String[] args) {
        CheckDesk.book=new Exchange();
        var book=CheckDesk.book;
        book.day=4;
        book.change(CheckDesk.owner,"beads",200);
        book.quotes.put("grain",3L);
        book.change(CheckDesk.owner,"grain",4);
        CheckDesk.sign(CheckDesk.owner,"found bank 10");
        book=CheckDesk.book;
        String before=book.save();
        var person=CheckDesk.get(CheckDesk.owner,0);
        var forms=new ArrayList<Form>();
        for(var s:List.of(person,CheckDesk.get(CheckDesk.owner,2))) {
            forms.addAll(create(s,"c2"));
            for(boolean buy:List.of(true,false)) forms.add(order(s,s.stocks().getFirst(),buy));
        }
        assert com.cybersicilian.exile_core.purse.BeadText.readable(DeskMoney.amount(-1_020_304))
            .equals("−1 diamond bead 2 sapphire beads 3 topaz beads 4 garnet beads");
        for(var form:forms) for(var field:form.fields()) if(field.numeric()) {
            boolean count=Set.of("Units","Shares","Days","Buyer Desk #").contains(field.label());
            assert count!=field.tender():field;
            if(field.max()>=101) {
                var entry=type(field,"101");
                assert entry.prompt().contains(DeskMoney.amount(101))==field.tender();
                assert field.value(101).equals("101");
            }
        }
        int changed=0;
        for(Form form:forms) {
            var values=form.fields().stream().mapToInt(Field::initial).toArray();
            for(int i=0;i<values.length;i++) {
                var field=form.fields().get(i);
                if(!field.numeric()) continue;
                var entry=type(field,""+field.max());
                assert entry.value()==field.max();
                entry.digit(1);
                assert entry.value()==0;
                entry.erase();
                assert entry.value()==field.max();
                entry.clear();
                assert entry.value()==0;
                entry.digit(0);
                assert entry.value()==0;
                entry.digit(1);
                assert entry.value()==1;
                assert values[i]==field.initial();
                changed++;
            }
        }
        assert changed>60;
        var draft=goods(person,"deliver","grain");
        assert new TicketInput(draft.fields().getFirst(),0).choice(person,0).contains("4 held");
        assert draft.instruction(new int[]{0,type(draft.fields().get(1),"4").value()}).equals("deliver grain 4");
        var hoard=person.stocks().getFirst();
        assert option(person,hoard,true).fields().getFirst().choices().isEmpty();
        var issues=option(person,hoard,false).fields().getFirst();
        assert !issues.choices().contains("p1");
        var picker=new TicketInput(issues,0);
        assert picker.choice(person,issues.choices().indexOf("c1")).contains("The Eternal Hoard");
        assert picker.choice(person,issues.choices().indexOf("p2")).contains("Garnet Trust #2 · Preferred");
        assert book.save().equals(before);
        System.out.println("PASS every numeric ticket limit, correction, zero and overflow refusal, named securities and no automatic signature");
        for(int height:List.of(228,248,312)) for(int y:List.of(24,25,96,100,101)) {
            int size=rows(height,y);
            assert size>0 && y+13+(size-1)*20+18<=height-33;
            assert pages(0,size)==1;
            for(int index=0;index<512;index++) {
                int page=pageAt(index,512,size);
                assert page>=0 && page<pages(512,size) && page*size+index%size==index;
            }
            assert pageAt(511,1,size)==0;
        }
        System.out.println("PASS 512 entries at each table height, no pager collision, empty and shrunk lists");
    }
}
