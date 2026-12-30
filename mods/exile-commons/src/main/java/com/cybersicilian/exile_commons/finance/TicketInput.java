package com.cybersicilian.exile_commons.finance;

import com.cybersicilian.exile_commons.finance.Products.Field;
import com.cybersicilian.exile_commons.finance.TradingDesk.Statement;
import java.util.Locale;

/** Local input only. A draft changes on Apply. It still requires a server quote and signature. */
public final class TicketInput {
    private final Field field;
    private final int original;
    private String digits="";
    private boolean overflow;

    public TicketInput(Field field,int original) {
        this.field=field;
        this.original=original;
    }

    public void digit(int n) {
        if(n<0 || n>9 || !field.numeric()) throw new IllegalArgumentException();
        if(digits.length()>=7) overflow=true;
        else digits+=n;
    }
    public void erase() {
        if(overflow) overflow=false;
        else if(!digits.isEmpty()) digits=digits.substring(0,digits.length()-1);
    }
    public void clear() { digits=""; overflow=false; }
    public String display() { return overflow?"Too long":digits.isEmpty()?"—":digits; }
    public int value() {
        if(overflow || digits.isEmpty()) return 0;
        int n=Integer.parseInt(digits);
        return n<=field.max()?n:0;
    }
    public String prompt() {
        String input=field.tender()?"Enter Garnets · "+display():field.caption(original)+" → "+display();
        return field.label()+" · "+input+(field.tender() && value()>=100?" · "+DeskMoney.amount(value()):"")+
            ((overflow || !digits.isEmpty() && value()==0)?" · Out of range":"");
    }
    public String choice(Statement s,int index) {
        String code=field.value(index);
        if(field.label().equals("Security") || field.label().endsWith(" #") || field.label().equals("Desk")) {
            String key=field.label().equals("Security")?code:"c"+code;
            for(var stock:s.stocks()) if(stock.asset().equals(key))
                return code+" · "+stock.name()+(key.startsWith("p")?" · Preferred":"");
        }
        if(field.label().equals("Commodity"))
            return code+" · "+s.stores().getOrDefault(code,0L)+" held · fixing "+DeskMoney.amount(s.quotes().get(code));
        if(code.equals("best")) return "Best Price Across Desks";
        if(field.label().equals("Charter"))
            return code.charAt(0)+code.substring(1).toLowerCase(Locale.ROOT);
        return field.caption(index);
    }

    public static int rows(int height,int y) { return Math.max(1,(height-y-48)/20); }
    public static int pages(int items,int rows) { return Math.max(1,Math.ceilDiv(items,rows)); }
    public static int pageAt(int first,int items,int rows) {
        return Math.clamp(first/rows,0,pages(items,rows)-1);
    }
}
