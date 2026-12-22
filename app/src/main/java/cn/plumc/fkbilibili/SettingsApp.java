package cn.plumc.fkbilibili;

import android.app.Application;
import java.util.concurrent.CopyOnWriteArraySet;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public final class SettingsApp extends Application implements XposedServiceHelper.OnServiceListener {
    public static volatile XposedService service;
    private static final CopyOnWriteArraySet<Runnable> listeners = new CopyOnWriteArraySet<>();
    public static void observe(Runnable listener) { listeners.add(listener); }
    public static void remove(Runnable listener) { listeners.remove(listener); }
    @Override public void onCreate() { super.onCreate(); XposedServiceHelper.registerListener(this); }
    @Override public void onServiceBind(XposedService bound) { service = bound; notifyListeners(); }
    @Override public void onServiceDied(XposedService dead) { service = null; notifyListeners(); }
    private void notifyListeners() { for (Runnable listener : listeners) listener.run(); }
}
