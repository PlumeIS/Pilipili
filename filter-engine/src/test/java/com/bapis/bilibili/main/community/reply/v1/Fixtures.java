package com.bapis.bilibili.main.community.reply.v1;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Test-only immutable messages implementing the subset of protobuf accessors used by the adapter. */
public final class Fixtures {
    public static final class Content {
        private final String message;
        private final Map<String, Long> mentions;
        private final int pictures;
        public Content(String message, Map<String, Long> mentions, int pictures) {
            this.message = message; this.mentions = mentions; this.pictures = pictures;
        }
        public String getMessage() { return message; }
        public Map<String, Long> getAtNameToMidMap() { return mentions; }
        public int getPicturesCount() { return pictures; }
    }
    public static final class ReplyInfo {
        private final Content content;
        private final List<ReplyInfo> replies;
        private final long parent;
        public long getParent() { return parent; }
        public ReplyInfo(Content content, ReplyInfo... replies) { this(0, content, replies); }
        public ReplyInfo(long parent, Content content, ReplyInfo... replies) {
            this.parent = parent;
            this.content = content; this.replies = List.of(replies);
        }
        public Content getContent() { return content; }
        public List<ReplyInfo> getRepliesList() { return replies; }
        public Builder toBuilder() { return new Builder(this); }
        public static final class Builder {
            private final Content content;
            private final List<ReplyInfo> replies = new ArrayList<>();
            private final long parent;
            Builder(ReplyInfo source) { parent = source.parent; content = source.content; replies.addAll(source.replies); }
            public void clearReplies() { replies.clear(); }
            public void addAllReplies(Iterable<ReplyInfo> list) { list.forEach(replies::add); }
            public ReplyInfo build() { return new ReplyInfo(parent, content, replies.toArray(ReplyInfo[]::new)); }
        }
    }
    public static final class MainListReply {
        public final long cursor;
        public final int count;
        private final List<ReplyInfo> replies, tops;
        public MainListReply(long cursor, int count, List<ReplyInfo> replies, List<ReplyInfo> tops) {
            this.cursor = cursor; this.count = count;
            this.replies = List.copyOf(replies); this.tops = List.copyOf(tops);
        }
        public List<ReplyInfo> getRepliesList() { return replies; }
        public List<ReplyInfo> getTopRepliesList() { return tops; }
        public Builder toBuilder() { return new Builder(this); }
        public static final class Builder {
            private final MainListReply source;
            private final List<ReplyInfo> replies = new ArrayList<>(), tops = new ArrayList<>();
            Builder(MainListReply source) { this.source = source; replies.addAll(source.replies); tops.addAll(source.tops); }
            public void clearReplies() { replies.clear(); }
            public void clearTopReplies() { tops.clear(); }
            public void addAllReplies(Iterable<ReplyInfo> list) { list.forEach(replies::add); }
            public void addAllTopReplies(Iterable<ReplyInfo> list) { list.forEach(tops::add); }
            public MainListReply build() { return new MainListReply(source.cursor, source.count, replies, tops); }
        }
    }
    public static final class DetailListReply {
        private final ReplyInfo root;
        public DetailListReply(ReplyInfo root) { this.root = root; }
        public boolean hasRoot() { return root != null; }
        public ReplyInfo getRoot() { return root; }
        public Builder toBuilder() { return new Builder(root); }
        public static final class Builder {
            private ReplyInfo root;
            Builder(ReplyInfo root) { this.root = root; }
            public void setRoot(ReplyInfo value) { root = value; }
            public DetailListReply build() { return new DetailListReply(root); }
        }
    }
    public static final class DialogListReply {
        private final List<ReplyInfo> replies;
        public DialogListReply(ReplyInfo... replies) { this.replies = List.of(replies); }
        public List<ReplyInfo> getRepliesList() { return replies; }
        public Builder toBuilder() { return new Builder(replies); }
        public static final class Builder {
            private final List<ReplyInfo> replies;
            Builder(List<ReplyInfo> replies) { this.replies = new ArrayList<>(replies); }
            public void clearReplies() { replies.clear(); }
            public void addAllReplies(Iterable<ReplyInfo> list) { list.forEach(replies::add); }
            public DialogListReply build() { return new DialogListReply(replies.toArray(ReplyInfo[]::new)); }
        }
    }
    public static final class ReplyInfoReply {
        private final ReplyInfo reply;
        public ReplyInfoReply(ReplyInfo reply) { this.reply = reply; }
        public boolean hasReply() { return reply != null; }
        public ReplyInfo getReply() { return reply; }
        public Builder toBuilder() { return new Builder(reply); }
        public static final class Builder {
            private ReplyInfo reply;
            Builder(ReplyInfo reply) { this.reply = reply; }
            public void setReply(ReplyInfo value) { reply = value; }
            public ReplyInfoReply build() { return new ReplyInfoReply(reply); }
        }
    }
}
