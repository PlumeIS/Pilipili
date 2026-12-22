package cn.plumc.fkbilibili.filter;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;

public class CommentFilterTest {
    private CommentFilter filter(CommentFilter.AtMode mode) { return new CommentFilter("", false, true, mode); }
    @Test public void literalKeywordsAndEmptyLines() {
        CommentFilter f = new CommentFilter(" \n 广告 \nA.B\n", true, true, CommentFilter.AtMode.OFF);
        assertTrue(f.hide("这是广告", List.of(), false));
        assertTrue(f.hide("a.b", List.of(), false));
        assertFalse(f.hide("axb", List.of(), false));
        assertFalse(f.hide("正常评论", List.of(), false));
    }
    @Test public void disabledAndCaseSensitive() {
        assertFalse(new CommentFilter("广告", false, false, CommentFilter.AtMode.OFF).hide("广告", List.of(), false));
        assertFalse(new CommentFilter("ABC", true, false, CommentFilter.AtMode.OFF).hide("abc", List.of(), false));
    }
    @Test public void anyMentionRequiresMetadata() {
        assertFalse(filter(CommentFilter.AtMode.ANY).hide("@小明", List.of(), false));
        assertTrue(filter(CommentFilter.AtMode.ANY).hide("来看 @小明！", List.of("小明"), false));
        assertTrue(filter(CommentFilter.AtMode.ANY).hide("来看@小明！", List.of("小明"), false));
        assertFalse(filter(CommentFilter.AtMode.ONLY).hide("来看@小明！", List.of("小明"), false));
        assertFalse(filter(CommentFilter.AtMode.ANY).hide("me@example.com", List.of("example"), false));
        assertFalse(filter(CommentFilter.AtMode.ANY).hide("@AliceExtra", List.of("Alice"), false));
    }
    @Test public void mentionOnlyIgnoresPunctuationAndInvisibleSpacing() {
        assertTrue(filter(CommentFilter.AtMode.ONLY).hide("@小明 @小红！\u200b", List.of("小明", "小红"), false));
        assertTrue(filter(CommentFilter.AtMode.ONLY).hide("@小明\u00a0", List.of("小明"), false));
        assertFalse(filter(CommentFilter.AtMode.ONLY).hide("@小明 这个很好", List.of("小明"), false));
        assertFalse(filter(CommentFilter.AtMode.ONLY).hide("@小明 [笑哭]", List.of("小明"), false));
        assertFalse(filter(CommentFilter.AtMode.ONLY).hide("@小明 😀", List.of("小明"), false));
        assertFalse(filter(CommentFilter.AtMode.ONLY).hide("@小明", List.of("小明"), true));
    }
    @Test public void longestNamesAndRepeatedMentions() {
        assertTrue(filter(CommentFilter.AtMode.ONLY).hide("@小 明 @小 明", List.of("小", "小 明"), false));
        assertFalse(filter(CommentFilter.AtMode.ONLY).hide(null, List.of("小明"), false));
        assertFalse(filter(CommentFilter.AtMode.OFF).hide("@小明", List.of("小明"), false));
    }
}
