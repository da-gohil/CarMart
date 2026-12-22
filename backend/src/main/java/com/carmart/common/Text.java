package com.carmart.common;

import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;

/** Input sanitization for free text: strips all HTML so stored values are plain text. Output is escaped by Angular. */
public final class Text {
    private Text() {}

    public static String clean(String s) {
        if (s == null) return null;
        String cleaned = Jsoup.clean(s, "", Safelist.none(), new org.jsoup.nodes.Document.OutputSettings().prettyPrint(false));
        cleaned = org.jsoup.parser.Parser.unescapeEntities(cleaned, false).trim();
        return cleaned.isEmpty() ? null : cleaned;
    }
}
