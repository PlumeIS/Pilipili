package cn.plumc.fkbilibili.fixes;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.CompoundButton;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import cn.plumc.fkbilibili.core.Config;
import cn.plumc.fkbilibili.core.HookContext;
import cn.plumc.fkbilibili.core.Reflect;

public final class FixesModule {
    static final String SERVICE = "tv.danmaku.biliplayerv2.service.interact.biz.m";
    private static final String IMPLEMENTATION = "tv.danmaku.biliplayerv2.service.interact.biz.d0";
    private static final String STORY = "com.bilibili.video.story.danmaku.j";
    private final HookContext hooks;
    private final SharedPreferences prefs;
    private final Map<Object, Object> dialogServices = Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<Dialog, DialogInterface.OnDismissListener> dismissListeners = Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<Dialog, WeakReference<Dialog>> replacements = Collections.synchronizedMap(new WeakHashMap<>());

    public FixesModule(HookContext hooks) { this.hooks = hooks; prefs = hooks.preferences(Config.FIXES); }
    boolean forceOff() { return hooks.enabled(prefs, Config.MASK) && Config.OFF.equals(prefs.getString(Config.MASK_MODE, Config.FOLLOW)); }

    public void install() {
        hooks.install("mask/force", this::installForceMask);
        hooks.install("mask/story-switch", this::installStorySwitch);
        for (String name : new String[]{"com.bilibili.playerbizcommon.features.danmaku.e0",
                "com.bilibili.playerbizcommonv2.danmaku.setting.viewholder.e"}) {
            hooks.install("mask/" + name, () -> installPlayerSwitch(name));
        }
        hooks.install("settings/native-dialogs", this::installDialogs);
        hooks.install("settings/more-menu", this::installMoreMenu);
        new DetailMenuRepair(hooks, prefs, this).install();
        hooks.install("settings/player-v2", () -> installWidget(
                "com.bilibili.playerbizcommonv2.danmaku.setting.PlayerDanmakuSettingWidget", false));
        hooks.install("settings/player-v1", () -> installWidget(
                "com.bilibili.playerbizcommon.widget.control.PlayerDanmakuSettingWidget", true));
        new RechargeBlocker(hooks, prefs).install();
    }

    private void installForceMask() throws Exception {
        Class<?> params = hooks.type("dv3.a");
        hooks.intercept(params.getDeclaredMethod("e"), chain -> {
            if (!forceOff()) return chain.proceed();
            hooks.hit("mask/force");
            return false;
        });
        hooks.intercept(params.getDeclaredMethod("F", boolean.class), chain ->
                forceOff() ? chain.proceed(new Object[]{false}) : chain.proceed());
        hooks.intercept(hooks.type(IMPLEMENTATION).getDeclaredMethod("Q3", boolean.class, boolean.class), chain -> {
            Object result = forceOff() ? chain.proceed(new Object[]{false, chain.getArg(1)}) : chain.proceed();
            if (hooks.enabled(prefs, Config.MASK) && Boolean.TRUE.equals(chain.getArg(1))) {
                try {
                    Object player = Reflect.field(chain.getThisObject(), "f");
                    Object settings = hooks.type("tv.danmaku.biliplayerv2.h").getMethod("e").invoke(player);
                    Object state = hooks.type(SERVICE).getMethod("F").invoke(chain.getThisObject());
                    boolean actual = (Boolean) params.getDeclaredMethod("e").invoke(state);
                    hooks.type("tv.danmaku.biliplayerv2.service.setting.d")
                            .getMethod("putBoolean", String.class, boolean.class).invoke(settings, "DanmakuMask", actual);
                } catch (Throwable e) { hooks.failure("mask/sync-back", e); }
            }
            return result;
        });
        // Small property accessors may have been inlined in the Chronos serialization paths.
        hooks.deoptimize(IMPLEMENTATION, "D4");
        hooks.deoptimize(IMPLEMENTATION, "K0");
        hooks.deoptimize("tv.danmaku.biliplayerv2.service.interact.biz.chronos.chronosrpc.methods.receive.GetDanmakuFilter$Response$a", "a");
        hooks.deoptimize("tv.danmaku.biliplayerv2.service.interact.biz.chronos.chronosrpc.methods.send.DanmakuFilterChange$Request$a", "b");
    }

    private void installStorySwitch() throws Exception {
        Class<?> listener = hooks.type(STORY);
        Method getService = listener.getDeclaredMethod("g");
        hooks.intercept(listener.getDeclaredMethod("k", String.class, boolean.class), chain -> {
            Object result = chain.proceed();
            if (hooks.enabled(prefs, Config.MASK) && "DanmakuMask".equals(chain.getArg(0))) {
                try { setMask(getService.invoke(chain.getThisObject()), (Boolean) chain.getArg(1)); }
                catch (Throwable e) { hooks.failure("mask/story-write", e); }
            }
            return result;
        });
        hooks.intercept(listener.getDeclaredMethod("d", String.class, boolean.class), chain -> {
            if (hooks.enabled(prefs, Config.MASK) && "DanmakuMask".equals(chain.getArg(0))) {
                try {
                    Object service = getService.invoke(chain.getThisObject());
                    if (service != null) return forceOff() ? false : currentMask(service);
                } catch (Throwable e) { hooks.failure("mask/story-read", e); }
            }
            return chain.proceed();
        });
    }

    private void installPlayerSwitch(String name) throws Exception {
        Class<?> container = hooks.type("tv.danmaku.biliplayerv2.h");
        hooks.intercept(hooks.type(name).getDeclaredMethod("M3", container, CompoundButton.class, boolean.class), chain -> {
            Object result = chain.proceed();
            if (hooks.enabled(prefs, Config.MASK) && chain.getArg(1) != null) {
                try { setMask(container.getMethod("K0").invoke(chain.getArg(0)), (Boolean) chain.getArg(2)); }
                catch (Throwable e) { hooks.failure("mask/player-write", e); }
            }
            return result;
        });
    }

    void setMask(Object service, boolean enabled) throws Exception {
        if (service != null) {
            hooks.type(SERVICE).getMethod("Q3", boolean.class, boolean.class)
                    .invoke(service, forceOff() ? false : enabled, true);
            hooks.hit("mask/switch");
        }
    }
    boolean currentMask(Object service) throws Exception {
        Object state = hooks.type(SERVICE).getMethod("F").invoke(service);
        return (Boolean) hooks.type("dv3.a").getDeclaredMethod("e").invoke(state);
    }

    private void installDialogs() throws Exception {
        String modern = "com.bilibili.playerbizcommonv2.danmaku.setting.v2.DanmakuSettingsDialog";
        Constructor<?> modernCtor = hooks.type(modern).getDeclaredConstructor(Context.class, hooks.type(SERVICE), hooks.type("kv3.a"));
        hooks.api.hook(modernCtor).intercept(chain -> {
            Object result = chain.proceed();
            dialogServices.put(chain.getThisObject(), chain.getArg(1));
            return result;
        });
        Constructor<?> oldCtor = hooks.type("com.bilibili.video.story.danmaku.t").getDeclaredConstructor(Context.class, hooks.type(STORY));
        hooks.api.hook(oldCtor).intercept(chain -> {
            Object result = chain.proceed();
            try {
                if (chain.getArg(1) != null) dialogServices.put(chain.getThisObject(), hooks.type(STORY).getMethod("g").invoke(chain.getArg(1)));
            } catch (Throwable e) { hooks.failure("settings/capture-story", e); }
            return result;
        });
        hooks.intercept(Dialog.class.getDeclaredMethod("setOnDismissListener", DialogInterface.OnDismissListener.class), chain -> {
            if (dialogServices.containsKey(chain.getThisObject())) {
                dismissListeners.put((Dialog) chain.getThisObject(), (DialogInterface.OnDismissListener) chain.getArg(0));
            }
            return chain.proceed();
        });
        hooks.intercept(Dialog.class.getDeclaredMethod("dismiss"), chain -> {
            WeakReference<Dialog> ref = replacements.remove(chain.getThisObject());
            Dialog replacement = ref == null ? null : ref.get();
            if (replacement != null) replacement.dismiss();
            return chain.proceed();
        });
        hooks.intercept(Dialog.class.getDeclaredMethod("isShowing"), chain -> {
            WeakReference<Dialog> ref = replacements.get(chain.getThisObject());
            Dialog replacement = ref == null ? null : ref.get();
            return replacement == null ? chain.proceed() : replacement.isShowing();
        });
        hooks.intercept(Dialog.class.getDeclaredMethod("show"), chain -> {
            if (hooks.enabled(prefs, Config.DANMAKU_PAGE)) {
                Object service = dialogServices.get(chain.getThisObject());
                if (service != null) {
                    try {
                        Dialog original = (Dialog) chain.getThisObject();
                        WeakReference<Dialog> existing = replacements.get(original);
                        if (existing != null && existing.get() != null && existing.get().isShowing()) return null;
                        Dialog replacement = CompatibilityPanel.create(original.getContext(), service, hooks, this);
                        replacement.setOnDismissListener(dialog -> {
                            if (replacements.remove(original) != null) original.dismiss();
                            DialogInterface.OnDismissListener listener = dismissListeners.get(original);
                            if (listener != null) listener.onDismiss(original);
                        });
                        replacement.show();
                        replacements.put(original, new WeakReference<>(replacement));
                        hooks.hit("settings/native-dialogs");
                        return null;
                    } catch (Throwable e) { hooks.failure("settings/dialog", e); }
                }
            }
            return chain.proceed();
        });
    }

    private void installWidget(String name, boolean legacy) throws Exception {
        Class<?> type = hooks.type(name);
        hooks.intercept(type.getDeclaredMethod("onClick", View.class), chain -> {
            if (hooks.enabled(prefs, Config.DANMAKU_PAGE)) {
                try {
                    Object service;
                    if (legacy) {
                        Object container = Reflect.field(chain.getThisObject(), "i");
                        service = hooks.type("tv.danmaku.biliplayerv2.h").getMethod("K0").invoke(container);
                    } else {
                        service = null;
                        for (Field field : type.getDeclaredFields()) {
                            if (field.getType().getName().equals(SERVICE)) { field.setAccessible(true); service = field.get(chain.getThisObject()); break; }
                        }
                    }
                    if (service != null) {
                        showSettings(((View) chain.getThisObject()).getContext(), service);
                        return null;
                    }
                } catch (Throwable e) { hooks.failure("settings/widget", e); }
            }
            return chain.proceed();
        });
    }

    private void installMoreMenu() throws Exception {
        String factoryName = "com.bilibili.playerbizcommon.widget.function.setting.FeatureSwitchFactory";
        Class<?> factoryType = hooks.type(factoryName);
        Class<?> callback = hooks.type(factoryName + "$buildDanmukuPlayerSetting$1$1");
        hooks.intercept(callback.getDeclaredMethod("invoke", View.class), chain -> {
            if (hooks.enabled(prefs, Config.DANMAKU_PAGE)) {
                try {
                    Object factory = null;
                    for (Field field : callback.getDeclaredFields()) {
                        if (field.getType() == factoryType) {
                            field.setAccessible(true);
                            factory = field.get(chain.getThisObject());
                            break;
                        }
                    }
                    Object player = factoryType.getMethod("t").invoke(factory);
                    Class<?> container = hooks.type("tv.danmaku.biliplayerv2.h");
                    Object service = container.getMethod("K0").invoke(player);
                    Context context = (Context) container.getMethod("z").invoke(player);
                    showSettings(context, service);
                    return null;
                } catch (Throwable e) { hooks.failure("settings/more-menu", e); }
            }
            return chain.proceed();
        });
        hooks.deoptimize(callback.getName(), "invoke");
    }

    private void showSettings(Context context, Object service) throws Exception {
        CompatibilityPanel.create(context, service, hooks, this).show();
        hooks.hit("settings/panel");
    }
}
