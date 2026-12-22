package cn.plumc.fkbilibili.filter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure rules: only server-confirmed positive MID mentions count as an @. */
public final class CommentFilter {
    // comment2_post_input_reply_fmt and cmt3_input_reply_hint_fmt in the target APK.
    private static final Pattern REPLY_HEADER = Pattern.compile(
            "^[\\p{Zs}\\t]*(?:回复|回覆|回復)[\\p{Zs}\\t]*@[^@：:\\r\\n]+[：:]");

    public enum AtMode { OFF, ANY, ONLY }
    private final List<String> keywords;
    private final boolean ignoreCase;
    private final AtMode atMode;

    public CommentFilter(String lines, boolean keywordEnabled, boolean ignoreCase, AtMode atMode) {
        this.ignoreCase = ignoreCase;
        this.atMode = atMode;
        keywords = new ArrayList<>();
        if (keywordEnabled && lines != null) {
            for (String line : lines.split("\\R")) {
                String word = line.trim();
                if (!word.isEmpty()) keywords.add(normalize(word));
            }
        }
    }

    public boolean hide(String message, Collection<String> validMentionNames, boolean hasMedia) {
        return hide(message, validMentionNames, hasMedia, false);
    }

    boolean hide(String message, Collection<String> validMentionNames, boolean hasMedia, boolean isReply) {
        String text = message == null ? "" : message;
        String normalized = normalize(text);
        for (String word : keywords) if (normalized.contains(word)) return true;
        if (atMode == AtMode.OFF || validMentionNames == null || validMentionNames.isEmpty()) return false;
        List<String> names = new ArrayList<>();
        for (String name : validMentionNames) if (name != null && !name.isEmpty()) names.add(name);
        names.sort(Comparator.comparingInt(String::length).reversed());
        boolean found = false;
        StringBuilder remainder = new StringBuilder();
        int bodyStart = 0;
        if (isReply) {
            Matcher header = REPLY_HEADER.matcher(text);
            if (header.find()) bodyStart = header.end();
        }
        for (int pos = bodyStart; pos < text.length();) {
            int matched = 0;
            if (text.charAt(pos) == '@') {
                for (String name : names) {
                    String token = "@" + name;
                    if (!text.startsWith(token, pos)) continue;
                    int end = pos + token.length();
                    // Avoid treating @AliceExtra as a mention of @Alice.
                    if (end < text.length() && isNameCharacter(text.codePointAt(end))) continue;
                    if (pos > 0 && isEmailCharacter(text.codePointBefore(pos))) continue;
                    matched = token.length();
                    break;
                }
            }
            if (matched > 0) { found = true; pos += matched; }
            else { int cp = text.codePointAt(pos); remainder.appendCodePoint(cp); pos += Character.charCount(cp); }
        }
        if (!found) return false;
        if (atMode == AtMode.ANY) return true;
        if (hasMedia) return false;
        return remainder.codePoints().noneMatch(CommentFilter::substantive);
    }

    private String normalize(String text) { return ignoreCase ? text.toLowerCase(Locale.ROOT) : text; }
    private static boolean isNameCharacter(int cp) { return Character.isLetterOrDigit(cp) || cp == '_' || cp == '-'; }
    private static boolean isEmailCharacter(int cp) {
        return cp >= 'a' && cp <= 'z' || cp >= 'A' && cp <= 'Z' || cp >= '0' && cp <= '9'
                || cp == '_' || cp == '-' || cp == '.' || cp == '+';
    }
    private static boolean substantive(int cp) {
        if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) return false;
        int type = Character.getType(cp);
        return type != Character.CONNECTOR_PUNCTUATION && type != Character.DASH_PUNCTUATION
                && type != Character.START_PUNCTUATION && type != Character.END_PUNCTUATION
                && type != Character.INITIAL_QUOTE_PUNCTUATION && type != Character.FINAL_QUOTE_PUNCTUATION
                && type != Character.OTHER_PUNCTUATION && type != Character.FORMAT && type != Character.CONTROL;
    }
}
