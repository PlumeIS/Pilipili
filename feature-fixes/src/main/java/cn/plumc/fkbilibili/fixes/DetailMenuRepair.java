package cn.plumc.fkbilibili.fixes;

import android.content.Context;
import android.content.SharedPreferences;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import cn.plumc.fkbilibili.core.Config;
import cn.plumc.fkbilibili.core.HookContext;
import cn.plumc.fkbilibili.core.Reflect;

/** The international Theseus menu has no SETTING_DM handler. Fill only that item's empty action. */
final class DetailMenuRepair {
    private final HookContext hooks;
    private final SharedPreferences prefs;
    private final FixesModule module;
    private final ThreadLocal<Object> buildingMenu = new ThreadLocal<>();

    DetailMenuRepair(HookContext hooks, SharedPreferences prefs, FixesModule module) {
        this.hooks = hooks; this.prefs = prefs; this.module = module;
    }

    void install() {
        hooks.install("settings/detail-menu", () -> {
            Class<?> owner = hooks.type("com.bilibili.ship.theseus.united.page.toolbar.MenuService");
            Class<?> item = hooks.type("com.bapis.bilibili.playershared.SettingItem");
            scope(owner.getDeclaredMethod("Z0", item, hooks.type("com.bilibili.playerbizcommonv2.widget.setting.channel.VideoSettingType")));
            scope(owner.getDeclaredMethod("a1", item));
            Class<?> function = hooks.type("sf3.a");
            Class<?> unitType = hooks.type("gf3.s");
            Object unit = null;
            for (Field field : unitType.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) && field.getType() == unitType) {
                    field.setAccessible(true); unit = field.get(null); break;
                }
            }
            if (unit == null) throw new IllegalStateException("Missing Kotlin Unit instance");
            final Object unitValue = unit;
            Class<?> adapter = hooks.type("com.bilibili.playerbizcommonv2.widget.setting.VideoSettingAdapter");
            int count = 0;
            for (Method method : adapter.getDeclaredMethods()) {
                int index = method.getName().equals("c") && method.getParameterCount() == 7 ? 3
                        : method.getName().equals("e") && method.getParameterCount() == 9 ? 8 : -1;
                if (index < 0 || method.getParameterTypes()[index] != function) continue;
                hooks.intercept(method, chain -> {
                    Object menu = buildingMenu.get();
                    if (menu == null) return chain.proceed();
                    Object original = chain.getArg(index);
                    Object[] args = chain.getArgs().toArray();
                    args[index] = Proxy.newProxyInstance(hooks.loader, new Class<?>[]{function}, (proxy, called, values) -> {
                        if (called.getDeclaringClass() == Object.class) {
                            switch (called.getName()) {
                                case "equals": return proxy == values[0];
                                case "hashCode": return System.identityHashCode(proxy);
                                case "toString": return "Pilipili.DanmakuMenuAction";
                                default: throw new UnsupportedOperationException(called.getName());
                            }
                        }
                        if (called.getName().equals("invoke") && hooks.enabled(prefs, Config.DANMAKU_PAGE)) {
                            try {
                                Context context = (Context) Reflect.field(menu, "b");
                                Object service = Reflect.field(menu, "o");
                                CompatibilityPanel.create(context, service, hooks, module).show();
                                hooks.hit("settings/detail-menu");
                                return unitValue;
                            } catch (Throwable e) { hooks.failure("settings/detail-menu-click", e); }
                        }
                        if (original == null) return unitValue;
                        try { return called.invoke(original, values); }
                        catch (InvocationTargetException e) { throw e.getCause(); }
                    });
                    return chain.proceed(args);
                });
                count++;
            }
            if (count != 2) throw new IllegalStateException("Expected 2 menu builders, installed " + count);
            hooks.deoptimize(owner.getName(), "Z0");
            hooks.deoptimize(owner.getName(), "a1");
        });
    }

    private void scope(Method method) {
        hooks.intercept(method, chain -> {
            boolean matches = false;
            if (hooks.enabled(prefs, Config.DANMAKU_PAGE)) {
                try {
                    Object base = Reflect.call(chain.getArg(0), "getBase");
                    matches = ((Number) Reflect.call(base, "getTypeValue")).intValue() == 30; // SETTING_DM
                } catch (Throwable e) { hooks.failure("settings/detail-menu-type", e); }
            }
            if (!matches) return chain.proceed();
            Object previous = buildingMenu.get();
            buildingMenu.set(chain.getThisObject());
            try { return chain.proceed(); }
            finally {
                if (previous == null) buildingMenu.remove(); else buildingMenu.set(previous);
            }
        });
    }
}
