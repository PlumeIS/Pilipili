package cn.plumc.fkbilibili.core;

import android.content.SharedPreferences;
import android.util.Log;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedInterface;

/** One missing hook disables only that feature; never suppress the host's own exceptions. */
public final class HookContext {
    public final XposedModule api;
    public final ClassLoader loader;
    private final Set<String> reported = new HashSet<>();
    private final Set<String> active = new HashSet<>();

    public HookContext(XposedModule api, ClassLoader loader) {
        this.api = api;
        this.loader = loader;
    }
    public Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(name, false, loader);
    }
    public SharedPreferences preferences(String group) { return api.getRemotePreferences(group); }
    public boolean enabled(SharedPreferences prefs, String feature) {
        return prefs.getBoolean(Config.ENABLED, false) && prefs.getBoolean(feature, false);
    }
    public void install(String name, InstallAction action) {
        try {
            action.run();
            api.log(Log.INFO, "Pilipili", name + ": installed");
        } catch (Throwable e) { failure(name, e); }
    }
    public void intercept(Method method, XposedInterface.Hooker hooker) {
        method.setAccessible(true);
        api.hook(method).intercept(hooker);
    }
    public synchronized void failure(String name, Throwable e) {
        if (reported.add(name)) api.log(Log.ERROR, "Pilipili", name + ": disabled/fallback", e);
    }
    public synchronized void hit(String name) {
        if (active.add(name)) api.log(Log.INFO, "Pilipili", name + ": active");
    }
    public void deoptimize(String className, String methodName) throws Exception {
        for (Method m : type(className).getDeclaredMethods()) {
            if (m.getName().equals(methodName)) api.deoptimize(m);
        }
    }
    @FunctionalInterface public interface InstallAction { void run() throws Throwable; }
}
