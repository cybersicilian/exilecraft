package com.cybersicilian.exile_commons.finance;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.zip.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Size-limited text transport for already authorised JSON. Ordinary replies
 * remain plain JSON. Compressed ones carry one zlib stream, never live objects.
 * Check wire characters and expanded bytes independently before parsing. */
record BoundedJson(int characters,int bytes) {
    private static final String TAG="~z1.";
    String encode(String json) {
        if(json.length()<=characters) return json;
        byte[] data=json.getBytes(UTF_8);
        if(data.length>bytes) throw invalid();
        var stream=new ByteArrayOutputStream();
        try(var packed=new DeflaterOutputStream(stream)) {
            packed.write(data);
        } catch(IOException ex) { throw invalid(); }
        String text=TAG+Base64.getEncoder().encodeToString(stream.toByteArray());
        if(text.length()>characters) throw invalid();
        return text;
    }
    String decode(String text) {
        if(text.length()>characters) throw invalid();
        if(!text.startsWith("~")) return text;
        if(!text.startsWith(TAG)) throw invalid();
        var source=Base64.getDecoder().decode(text.substring(TAG.length()));
        var reader=new Inflater();
        try {
            reader.setInput(source);
            var out=new ByteArrayOutputStream();
            byte[] block=new byte[8192];
            while(!reader.finished()) {
                int n=reader.inflate(block);
                if(n==0 && !reader.finished() || n>bytes-out.size()) throw invalid();
                out.write(block,0,n);
            }
            if(reader.getRemaining()!=0 || out.size()==0) throw invalid();
            return UTF_8.newDecoder().decode(ByteBuffer.wrap(out.toByteArray())).toString();
        } catch(DataFormatException|IOException malformed) {
            throw invalid();
        } finally { reader.end(); }
    }
    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Report damaged or too large. Request a fresh statement.");
    }
}
