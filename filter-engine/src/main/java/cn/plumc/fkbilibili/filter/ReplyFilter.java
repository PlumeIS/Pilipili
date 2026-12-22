package cn.plumc.fkbilibili.filter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Copy-on-write adapter for the verified reply.v1 protobuf model; no Android dependency. */
public final class ReplyFilter {
    private static final String API = "com.bapis.bilibili.main.community.reply.v1.";
    public Object filter(Object response, CommentFilter filter) throws ReflectiveOperationException {
        String name = response.getClass().getName();
        if (!name.startsWith(API)) return response;
        Object builder = call(response, "toBuilder");
        switch (response.getClass().getSimpleName()) {
            case "MainListReply":
                replaceList(response, builder, "Replies", filter, 0);
                replaceList(response, builder, "TopReplies", filter, 0);
                break;
            case "DialogListReply": replaceList(response, builder, "Replies", filter, 0); break;
            case "DetailListReply":
                if ((Boolean) call(response, "hasRoot")) {
                    Object root = filterChildren(call(response, "getRoot"), filter, 0);
                    invoke(builder, "setRoot", root.getClass(), root);
                }
                break;
            // A direct permalink retains its root as navigation context; its children are filtered.
            case "ReplyInfoReply":
                if ((Boolean) call(response, "hasReply")) {
                    Object reply = filterChildren(call(response, "getReply"), filter, 0);
                    invoke(builder, "setReply", reply.getClass(), reply);
                }
                break;
            default: return response;
        }
        return call(builder, "build");
    }

    private Object filterChildren(Object reply, CommentFilter filter, int depth) throws ReflectiveOperationException {
        if (depth > 32) return reply;
        Object builder = call(reply, "toBuilder");
        replaceList(reply, builder, "Replies", filter, depth + 1);
        return call(builder, "build");
    }

    private void replaceList(Object message, Object builder, String field, CommentFilter filter, int depth)
            throws ReflectiveOperationException {
        List<?> source = (List<?>) call(message, "get" + field + "List");
        List<Object> kept = new ArrayList<>(source.size());
        for (Object reply : source) if (!hidden(reply, filter, depth > 0)) kept.add(filterChildren(reply, filter, depth));
        call(builder, "clear" + field);
        invoke(builder, "addAll" + field, Iterable.class, kept);
        // Deliberately retain server counts and pagination cursors; these refer to the unfiltered thread.
    }

    private boolean hidden(Object reply, CommentFilter filter, boolean nested) throws ReflectiveOperationException {
        Object content = call(reply, "getContent");
        String text = (String) call(content, "getMessage");
        Map<?, ?> mentions = (Map<?, ?>) call(content, "getAtNameToMidMap");
        List<String> names = new ArrayList<>();
        for (Map.Entry<?, ?> entry : mentions.entrySet()) {
            if (entry.getKey() instanceof String && entry.getValue() instanceof Number
                    && ((Number) entry.getValue()).longValue() > 0) names.add((String) entry.getKey());
        }
        boolean media = ((Number) call(content, "getPicturesCount")).intValue() > 0;
        // Dialog pages can contain child replies at list depth zero.
        boolean isReply = nested || ((Number) call(reply, "getParent")).longValue() > 0;
        return filter.hide(text, names, media, isReply);
    }

    private static Object call(Object object, String name) throws ReflectiveOperationException {
        return object.getClass().getMethod(name).invoke(object);
    }
    private static void invoke(Object object, String name, Class<?> type, Object arg) throws ReflectiveOperationException {
        object.getClass().getMethod(name, type).invoke(object, arg);
    }
}
