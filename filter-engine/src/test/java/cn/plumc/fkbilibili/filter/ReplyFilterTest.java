package cn.plumc.fkbilibili.filter;

import org.junit.Test;
import java.util.List;
import java.util.Map;
import com.bapis.bilibili.main.community.reply.v1.Fixtures.*;
import static org.junit.Assert.*;

public class ReplyFilterTest {
    private final ReplyFilter adapter = new ReplyFilter();
    private final CommentFilter keywords = new CommentFilter("广告", true, true, CommentFilter.AtMode.OFF);
    private ReplyInfo reply(String text, ReplyInfo... children) {
        return new ReplyInfo(new Content(text, Map.of(), 0), children);
    }
    @Test public void mainCardsPinnedAndNestedRepliesAreFilteredIndependently() throws Exception {
        ReplyInfo child = reply("普通回复", reply("广告"), reply("保留的孙回复"));
        ReplyInfo parent = reply("普通主评论", reply("广告"), child);
        MainListReply original = new MainListReply(99, 100, List.of(reply("广告", reply("普通")), parent), List.of(reply("广告")));
        MainListReply result = (MainListReply) adapter.filter(original, keywords);
        assertEquals(1, result.getRepliesList().size());
        assertTrue(result.getTopRepliesList().isEmpty());
        assertEquals(1, result.getRepliesList().get(0).getRepliesList().size());
        assertEquals("保留的孙回复", result.getRepliesList().get(0).getRepliesList().get(0).getRepliesList().get(0).getContent().getMessage());
        assertEquals(99, result.cursor);
        assertEquals(100, result.count);
        assertEquals(2, original.getRepliesList().size());
        assertEquals(2, parent.getRepliesList().size());
    }
    @Test public void emptyFilteredPageRetainsServerCursor() throws Exception {
        MainListReply result = (MainListReply) adapter.filter(new MainListReply(123, 50, List.of(reply("广告")), List.of()), keywords);
        assertTrue(result.getRepliesList().isEmpty());
        assertEquals(123, result.cursor);
        assertEquals(50, result.count);
    }
    @Test public void directNavigationRetainsRootAndFiltersChildren() throws Exception {
        ReplyInfo root = reply("广告", reply("广告"), reply("普通回复"));
        DetailListReply detail = (DetailListReply) adapter.filter(new DetailListReply(root), keywords);
        assertEquals("广告", detail.getRoot().getContent().getMessage());
        assertEquals(1, detail.getRoot().getRepliesList().size());
        ReplyInfoReply info = (ReplyInfoReply) adapter.filter(new ReplyInfoReply(root), keywords);
        assertEquals(1, info.getReply().getRepliesList().size());
        assertFalse(((DetailListReply) adapter.filter(new DetailListReply(null), keywords)).hasRoot());
        assertFalse(((ReplyInfoReply) adapter.filter(new ReplyInfoReply(null), keywords)).hasReply());
    }
    @Test public void atOnlyRequiresPositiveMidAndPreservesPictures() throws Exception {
        CommentFilter atOnly = new CommentFilter("", false, true, CommentFilter.AtMode.ONLY);
        ReplyInfo actual = new ReplyInfo(new Content("@小明", Map.of("小明", 42L), 0));
        ReplyInfo invalid = new ReplyInfo(new Content("@小明", Map.of("小明", 0L), 0));
        ReplyInfo picture = new ReplyInfo(new Content("@小明", Map.of("小明", 42L), 1));
        DialogListReply result = (DialogListReply) adapter.filter(new DialogListReply(actual, invalid, picture), atOnly);
        assertEquals(2, result.getRepliesList().size());
        assertEquals(Long.valueOf(0), result.getRepliesList().get(0).getContent().getAtNameToMidMap().get("小明"));
        assertEquals(1, result.getRepliesList().get(1).getContent().getPicturesCount());
    }
    @Test public void automaticAddresseeIsNotAnActiveMention() throws Exception {
        Map<String, Long> mentions = Map.of("楼主", 7L, "小明", 9L);
        ReplyInfo toOp = new ReplyInfo(12, new Content("回复 @楼主 : 谢谢！", mentions, 0));
        ReplyInfo fromOp = new ReplyInfo(15, new Content("回复@小明：收到", mentions, 0));
        ReplyInfo anotherAt = new ReplyInfo(15, new Content("回复@小明：@楼主", mentions, 0));
        ReplyInfo repeatedAt = new ReplyInfo(15, new Content("回复 @小明 : 来看 @小明", mentions, 0));
        ReplyInfo root = new ReplyInfo(new Content("主评论", Map.of(), 0), toOp, fromOp, anotherAt, repeatedAt);
        DialogListReply flat = new DialogListReply(toOp, fromOp, anotherAt, repeatedAt);
        for (CommentFilter.AtMode mode : List.of(CommentFilter.AtMode.ANY, CommentFilter.AtMode.ONLY)) {
            CommentFilter rules = new CommentFilter("", false, false, mode);
            List<Content> expected = mode == CommentFilter.AtMode.ANY
                    ? List.of(toOp.getContent(), fromOp.getContent())
                    : List.of(toOp.getContent(), fromOp.getContent(), repeatedAt.getContent());
            DetailListReply detail = (DetailListReply) adapter.filter(new DetailListReply(root), rules);
            DialogListReply dialog = (DialogListReply) adapter.filter(flat, rules);
            assertEquals(expected, detail.getRoot().getRepliesList().stream().map(ReplyInfo::getContent).toList());
            assertEquals(expected, dialog.getRepliesList().stream().map(ReplyInfo::getContent).toList());
        }
    }
    @Test public void replyHeaderExceptionDoesNotChangeKeywordsOrMainComments() throws Exception {
        Content content = new Content("回复 @小明 : 正文", Map.of("小明", 7L), 0);
        ReplyInfo root = new ReplyInfo(content);
        ReplyInfo child = new ReplyInfo(1, content);
        CommentFilter any = new CommentFilter("", false, false, CommentFilter.AtMode.ANY);
        DialogListReply result = (DialogListReply) adapter.filter(new DialogListReply(root, child), any);
        assertEquals(1, result.getRepliesList().size());
        assertEquals(1L, result.getRepliesList().get(0).getParent());
        CommentFilter keyword = new CommentFilter("小明", true, false, CommentFilter.AtMode.ANY);
        assertTrue(((DialogListReply) adapter.filter(new DialogListReply(child), keyword)).getRepliesList().isEmpty());
    }
    @Test public void unrelatedObjectIsUntouched() throws Exception {
        Object value = new Object();
        assertSame(value, adapter.filter(value, keywords));
    }
}
