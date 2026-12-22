package cn.plumc.fkbilibili;

import android.app.Application;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.util.Log;
import java.util.concurrent.atomic.AtomicBoolean;
import cn.plumc.fkbilibili.core.Config;
import cn.plumc.fkbilibili.core.HookContext;
import cn.plumc.fkbilibili.fixes.FixesModule;
import cn.plumc.fkbilibili.comments.CommentModule;
import io.github.libxposed.api.XposedModule;

public final class ModuleEntry extends XposedModule {
    private final AtomicBoolean installed = new AtomicBoolean();
    private FixesModule fixes;
    private CommentModule comments;

    @Override public void onPackageReady(PackageReadyParam param) {
        if (!Config.TARGET.equals(param.getPackageName()) || !param.isFirstPackage()) return;
        HookContext hooks = new HookContext(this, param.getClassLoader());
        hooks.install("bootstrap", () -> hooks.intercept(Application.class.getDeclaredMethod("attach", Context.class), chain -> {
            Object result = chain.proceed();
            Context context = (Context) chain.getArg(0);
            if (!Config.TARGET.equals(context.getPackageName()) || !installed.compareAndSet(false, true)) return result;
            try {
                PackageInfo info = context.getPackageManager().getPackageInfo(Config.TARGET, 0);
                long version = android.os.Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
                if (version != Config.VERSION_CODE || !"3.20.4".equals(info.versionName)) {
                    log(Log.WARN, "Pilipili", "Unsupported target " + info.versionName + " (" + version + "); hooks skipped");
                    return result;
                }
                hooks.install("fixes", () -> { fixes = new FixesModule(hooks); fixes.install(); });
                hooks.install("comments", () -> { comments = new CommentModule(hooks); comments.install(); });
            } catch (Throwable e) { hooks.failure("bootstrap/version", e); }
            return result;
        }));
    }
}
