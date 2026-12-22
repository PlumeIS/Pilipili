package cn.plumc.fkbilibili.fixes;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.webkit.WebView;
import android.widget.Toast;
import java.lang.reflect.Method;
import java.util.Map;
import cn.plumc.fkbilibili.core.Config;
import cn.plumc.fkbilibili.core.HookContext;
import cn.plumc.fkbilibili.core.Reflect;

/** Restrict blocking to the verified live-room recharge dialogs/routes. No payment callbacks are fabricated. */
final class RechargeBlocker {
    private final HookContext hooks;
    private final SharedPreferences prefs;
    RechargeBlocker(HookContext hooks, SharedPreferences prefs) { this.hooks = hooks; this.prefs = prefs; }
    void install() {
        entry("com.bilibili.bililive.room.ui.roomv3.gift.view.panel.base.LiveBaseRoomGiftPanel", "EA", "onClick");
        entry("com.bilibili.bilibili.giftPanel.biz.balance.LiveGiftBalanceWidget", "j0", "h0");
        dialog("com.bilibili.bililive.biz.dialog.LiveRechargeDialog", "Hx");
        dialog("com.bilibili.bililive.room.ui.roomv3.gift.dialog.LiveRechargeDialog", "Mx");
        hooks.install("recharge/live-web", () -> {
            hookWeb(WebView.class.getDeclaredMethod("loadUrl", String.class));
            hookWeb(WebView.class.getDeclaredMethod("loadUrl", String.class, Map.class));
        });
    }
    private void entry(String name, String method, String caller) {
        hooks.install("recharge/entry/" + name, () -> {
            hooks.intercept(hooks.type(name).getDeclaredMethod(method), chain -> {
                if (!hooks.enabled(prefs, Config.RECHARGE)) return chain.proceed();
                hooks.hit("recharge/entry");
                try {
                    Context context = (Context) Reflect.call(chain.getThisObject(), "getContext");
                    notifyBlocked(context);
                } catch (Throwable e) { hooks.failure("recharge/notice", e); }
                return null;
            });
            // The click dispatchers are candidates for inlining these short entry methods.
            hooks.deoptimize(name, caller);
        });
    }
    private void dialog(String name, String method) {
        hooks.install("recharge/" + name, () -> {
            Class<?> dialogType = hooks.type(name);
            Method show = dialogType.getMethod(method, hooks.type("androidx.fragment.app.FragmentManager"), String.class);
            hooks.intercept(show, chain -> {
                // Hx is inherited; its declaring class is shared by unrelated dialogs.
                if (!dialogType.isInstance(chain.getThisObject()) || !hooks.enabled(prefs, Config.RECHARGE)) return chain.proceed();
                try {
                    // Dialog may not be attached yet; the manager's host is not a public stable API.
                    Context context = (Context) Reflect.call(chain.getThisObject(), "getContext");
                    if (context == null) context = (Context) hooks.type("com.bilibili.base.BiliContext").getMethod("e").invoke(null);
                    notifyBlocked(context);
                    hooks.hit("recharge/dialog");
                    return null;
                } catch (Throwable e) { hooks.failure("recharge/dialog", e); return chain.proceed(); }
            });
        });
    }
    private void hookWeb(Method method) {
        hooks.intercept(method, chain -> {
            if (!hooks.enabled(prefs, Config.RECHARGE) || !isLiveBatteryUrl((String) chain.getArg(0))) return chain.proceed();
            WebView view = (WebView) chain.getThisObject();
            hooks.hit("recharge/live-web");
            view.loadDataWithBaseURL(null, "<html><meta name='viewport' content='width=device-width,initial-scale=1'>"
                    + "<body style='padding:28px;font-family:sans-serif'><h2>直播充值已屏蔽</h2>"
                    + "<p>Pilipili 已阻止打开电池充值面板。</p><p>可在修复模块中关闭此功能，恢复客户端原行为。</p></body></html>",
                    "text/html", "UTF-8", null);
            return null;
        });
    }
    static boolean isLiveBatteryUrl(String value) {
        if (value == null) return false;
        Uri uri = Uri.parse(value);
        return ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
                && "live.bilibili.com".equals(uri.getHost())
                && "/p/html/live-app-store/index.html".equals(uri.getPath())
                && uri.getFragment() != null && uri.getFragment().startsWith("/bpToGold");
    }
    private static void notifyBlocked(Context context) {
        if (context != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(() ->
                Toast.makeText(context, "Pilipili：已屏蔽直播充值面板", Toast.LENGTH_SHORT).show());
    }
}
