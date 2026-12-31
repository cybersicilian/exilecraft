package com.cybersicilian.exile.rules.spellcraft;

import java.util.Optional;
import java.util.zip.CRC32;

/**
 * Directly constructed binary neural memory. A one-hot address selects one row of five signed
 * weights. A fixed bank of 32 threshold neurons recognizes the direction of that row. Every
 * rune is one such direction, so reading the runes can reconstruct the weights without training.
 * The check at the end catches transcription mistakes. It gives no authority to the contents.
 */
public final class RuneMemory {
    private RuneMemory() {}
    private static final String RUNES = "ᚠᚢᚦᚨᚱᚲᚷᚹᚺᚾᛁᛃᛇᛈᛉᛋᛏᛒᛖᛗᛚᛜᛞᛟᚫᚪᛠᚣᚩᚸᛣᛡ";
    private static final String LATIN = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LIMIT = 2048;
    private static final byte[][] DIRECTIONS = new byte[32][5];
    static {
        for (int n=0; n<32; n++) for (int k=0; k<5; k++)
            DIRECTIONS[n][k]=(byte)(((n >>> k)&1)==1 ? 1 : -1);
    }

    /** Dot product 5 for an exact match, at most 3 otherwise. Bias -4 leaves a margin of one. */
    private static int fire(byte[] row) {
        for (int i=0; i<DIRECTIONS.length; i++) {
            int activation=-4;
            for (int k=0; k<5; k++) activation += row[k]*DIRECTIONS[i][k];
            if (activation>0) return i;
        }
        throw new IllegalArgumentException("Invalid rune weights");
    }

    /** Address the memory with a one-hot vector. The five columns are signed output weights.
     * The sparse multiply visits just the active row, even on the longest inscription. */
    private record Memory(byte[][] weights) {
        int size() { return weights.length; }
        int rune(int address) { return fire(weights[address]); }
        boolean bit(int index) { return weights[index/5][index%5]>0; }
    }

    public static String inscribe(byte[] program, boolean latin) {
        if (program.length==0 || program.length>LIMIT) throw new IllegalArgumentException("Spell size");
        CRC32 crc = new CRC32();
        crc.update(program);
        int sum=(int)crc.getValue();
        StringBuilder inscription = new StringBuilder(latin ? "E1-" : "ᛝ·");
        String alphabet = latin ? LATIN : RUNES;
        byte[][] weights=new byte[((program.length+4)*8+4)/5][5];
        for (int start=0; start<(program.length+4)*8; start+=5) {
            for (int k=0; k<5; k++) {
                int bit=start+k, index=bit/8;
                int value = index < program.length ? program[index]
                        : index < program.length+4 ? sum >>> (8*(index-program.length)) : 0;
                weights[start/5][k]=(byte)((value & (1<<(bit%8)))==0 ? -1 : 1);
            }
        }
        var network=new Memory(weights);
        for (int address=0;address<network.size();address++) {
            if (address>0 && address%5==0) inscription.append(latin ? '-' : '·');
            inscription.append(alphabet.charAt(network.rune(address)));
        }
        return inscription.toString();
    }

    public static Optional<byte[]> recall(String text) {
        if (text==null || text.length()>4096) return Optional.empty();
        String clean=text.strip();
        boolean latin=clean.startsWith("E1-");
        if (!latin && !clean.startsWith("ᛝ·")) return Optional.empty();
        String alphabet=latin ? LATIN : RUNES;
        String sequence=clean.substring(latin ? 3 : 2).replace(latin ? "-" : "·","");
        int bytes=sequence.length()*5/8-4;
        if (bytes<1 || bytes>LIMIT || (bytes*8+32+4)/5!=sequence.length()) return Optional.empty();
        byte[][] rows=new byte[sequence.length()][];
        for (int i=0; i<sequence.length(); i++) {
            int unit=alphabet.indexOf(sequence.charAt(i));
            if (unit<0) return Optional.empty();
            rows[i]=DIRECTIONS[unit];
        }
        var network=new Memory(rows);
        byte[] program=new byte[bytes];
        int sum=0;
        for (int bit=0; bit<network.size()*5; bit++) {
            if (!network.bit(bit)) continue;
            if (bit<bytes*8) program[bit/8]|=(byte)(1<<(bit%8));
            else if (bit<bytes*8+32) sum|=1<<(bit-bytes*8);
            else return Optional.empty();
        }
        CRC32 crc=new CRC32();
        crc.update(program);
        return sum==(int)crc.getValue() ? Optional.of(program) : Optional.empty();
    }
}
