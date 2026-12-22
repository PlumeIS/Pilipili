package cn.plumc.fkbilibili.comments;

import android.content.SharedPreferences;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import cn.plumc.fkbilibili.core.Config;
import cn.plumc.fkbilibili.core.HookContext;
import cn.plumc.fkbilibili.filter.CommentFilter;
import cn.plumc.fkbilibili.filter.ReplyFilter;

/** Filter immutable protobuf replies at the Moss callback boundary, before comment2/comment3 see them. */
public final class CommentModule {
    private static final String API = "com.bapis.bilibili.main.community.reply.v1.";
    private final HookContext hooks;
    private final SharedPreferences prefs;
    private final Object gate = new Object();
    private final ReplyFilter replyFilter = new ReplyFilter();
    private volatile CommentFilter rules;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (p, k) -> reload();

    public CommentModule(HookContext hooks) {
        this.hooks = hooks;
        prefs = hooks.preferences(Config.COMMENTS);
        reload();
        prefs.registerOnSharedPreferenceChangeListener(listener);
    }

    private void reload() {
        CommentFilter.AtMode mode;
        try { mode = CommentFilter.AtMode.valueOf(prefs.getString(Config.AT_MODE, "OFF")); }
        catch (IllegalArgumentException e) { mode = CommentFilter.AtMode.OFF; }
        rules = new CommentFilter(prefs.getString(Config.KEYWORDS, ""),
                prefs.getBoolean(Config.KEYWORDS_ENABLED, false), prefs.getBoolean(Config.IGNORE_CASE, true), mode);
    }

    public void install() {
        hooks.install("comments/moss-sync", () -> {
            for (Method method : hooks.type(API + "ReplyMoss").getDeclaredMethods()) {
                if (!Arrays.asList("executeMainList", "executeDetailList", "executeDialogList", "executeReplyInfo").contains(method.getName())) continue;
                hooks.intercept(method, chain -> {
                    Object result = chain.proceed();
                    if (result == null || !prefs.getBoolean(Config.ENABLED, false)) return result;
                    try {
                        synchronized (gate) {
                            Object filtered = replyFilter.filter(result, rules);
                            hooks.hit("comments/moss-sync");
                            return filtered;
                        }
                    }
                    catch (Throwable e) { hooks.failure("comments/filter-sync", e); return result; }
                });
            }
        });
        hooks.install("comments/moss", () -> {
            int count = 0;
            for (Method method : hooks.type(API + "ReplyMoss").getDeclaredMethods()) {
                if (!Arrays.asList("mainList", "detailList", "dialogList", "replyInfo").contains(method.getName())) continue;
                Class<?>[] types = method.getParameterTypes();
                if (types.length != 2 || !types[1].isInterface()
                        || !types[1].getName().equals("com.bilibili.lib.moss.api.MossResponseHandler")) continue;
                Class<?> handlerType = types[1];
                hooks.intercept(method, chain -> {
                    Object original = chain.getArg(1);
                    if (original == null) return chain.proceed();
                    Object wrapped = Proxy.newProxyInstance(hooks.loader, new Class<?>[]{handlerType}, (proxy, called, args) -> {
                        Object[] forwarded = args;
                        if (args != null && args.length == 1 && args[0] != null
                                && (called.getName().equals("onNext") || called.getName().equals("onNextForAck"))
                                && prefs.getBoolean(Config.ENABLED, false)) {
                            try {
                                forwarded = args.clone();
                                synchronized (gate) { forwarded[0] = replyFilter.filter(args[0], rules); }
                                hooks.hit("comments/moss");
                            } catch (Throwable e) { hooks.failure("comments/filter", e); forwarded = args; }
                        }
                        try { return called.invoke(original, forwarded); }
                        catch (InvocationTargetException e) { throw e.getCause(); }
                    });
                    return chain.proceed(new Object[]{chain.getArg(0), wrapped});
                });
                count++;
            }
            if (count != 4) throw new IllegalStateException("Expected 4 Moss methods, installed " + count);
        });
    }

}
