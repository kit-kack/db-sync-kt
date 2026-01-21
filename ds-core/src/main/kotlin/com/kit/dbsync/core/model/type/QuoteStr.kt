package com.kit.dbsync.core.model.type;

import com.kit.kitool.common.syntax.SyntaxTokenizer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.kotlin.it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import org.jetbrains.kotlin.it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

import java.io.IOException;
import java.io.StringReader;
import java.util.Map;



public record QuoteStr(char[] chars, Int2ObjectMap<Boolean> indexedWithMap) {



    public @NotNull String buildStr(char newStartQuoteChar, char newEndQuoteChar) {
        char[] newChars = new char[chars.length];
        for (int i = 0; i < chars.length; i++) {
            if(indexedWithMap.containsKey(i)){
                newChars[i] = indexedWithMap.get(i) ? newStartQuoteChar : newEndQuoteChar;
            }else{
                newChars[i] = this.chars[i];
            }
        }
        return new String(newChars);
    }

    public static @NotNull QuoteStr newQuoteStr(String str, char startQuoteChar,char endQuoteChar) throws IOException {
        Int2ObjectMap<Boolean> indexedWithMap = new Int2ObjectOpenHashMap<>();
        SyntaxTokenizer tz = new SyntaxTokenizer(new StringReader(str));
        resolve(tz,startQuoteChar,endQuoteChar,indexedWithMap);


        char[] chars  = new char[str.length()];
        for (int i = 0; i < chars.length; i++) {
            if(indexedWithMap.containsKey(i)){
                chars[i] = 0;
            }else{
                chars[i] = str.charAt(i);
            }
        }
        return new QuoteStr(chars,indexedWithMap);
    }

    private static void resolve(SyntaxTokenizer tz, char startQuoteChar, char endQuoteChar, Map<Integer,Boolean> map) throws IOException {

        while (tz.hasNext()) {
            int ch = tz.next();
            if (ch == -1) {
                break;
            }

            if(ch == '\''){
                tz.ignoreUntil('\'','\'');
                continue;
            }

            if(ch == startQuoteChar){
                map.put(tz.getOffset(), true);
            } else if(ch == endQuoteChar){
                map.put(tz.getOffset(), false);
            }
        }
    }

}
