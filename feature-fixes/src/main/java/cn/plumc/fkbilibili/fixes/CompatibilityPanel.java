package cn.plumc.fkbilibili.fixes;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import cn.plumc.fkbilibili.core.HookContext;

final class CompatibilityPanel {
    static Dialog create(Context host, Object service, HookContext hooks, FixesModule module) throws Exception {
        Class<?> contract = hooks.type(FixesModule.SERVICE);
        Object state = contract.getMethod("F").invoke(service);
        Class<?> stateClass = hooks.type("dv3.a");
        // This dialog runs inside the player. Keep it independent of module resources and themes.
        boolean dark = (host.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        int ink = dark ? 0xFFE4EDED : 0xFF172324;
        int accent = dark ? 0xFF77DAD2 : 0xFF006B68;
        AlertDialog dialog = new AlertDialog.Builder(host, dark
                ? android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert).create();
        Context context = dialog.getContext();
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(context.getResources().getDisplayMetrics().density * 24);
        panel.setPadding(padding, padding, padding, padding);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(padding * 1.16f);
        bg.setColor(dark ? 0xFF192223 : 0xFFF4F7F7);
        panel.setBackground(bg);
        TextView title = new TextView(context);
        title.setText("弹幕设置");
        title.setTextSize(24);
        title.setTextColor(ink);
        title.setPadding(0, 0, 0, padding / 3);
        panel.addView(title);
        TextView note = new TextView(context);
        note.setText("Pilipili 兼容面板 · 自动保存");
        note.setTextColor(accent);
        note.setTextSize(14);
        panel.addView(note);
        Switch mask = new Switch(context);
        mask.setTextSize(16);
        mask.setTextColor(ink);
        mask.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{accent, dark ? 0xFFB1C5C5 : 0xFF637574}));
        mask.setTrackTintList(ColorStateList.valueOf((accent & 0x00FFFFFF) | 0x4D000000));
        mask.setText(module.forceOff() ? "人像防遮挡（模块强制关闭）" : "人像防遮挡");
        mask.setPadding(0, padding, 0, padding);
        mask.setChecked(!module.forceOff() && module.currentMask(service));
        mask.setEnabled(!module.forceOff());
        mask.setOnCheckedChangeListener((view, value) -> {
            try { module.setMask(service, value); }
            catch (Exception e) { hooks.failure("settings/mask", e); failure(context); }
        });
        panel.addView(mask);
        addSlider(context, panel, accent, "透明度", 20, 100,
                Math.round(((Number) stateClass.getMethod("d").invoke(state)).floatValue() * 100), value ->
                        contract.getMethod("A1", float.class, boolean.class).invoke(service, value / 100f, true), hooks);
        addSlider(context, panel, accent, "字号", 50, 200,
                Math.round(((Number) stateClass.getMethod("o").invoke(state)).floatValue() * 100), value ->
                        contract.getMethod("K1", float.class, boolean.class).invoke(service, value / 100f, true), hooks);
        Button done = new Button(context, null, android.R.attr.borderlessButtonStyle);
        done.setText("完成");
        done.setTextColor(accent);
        done.setTypeface(Typeface.DEFAULT_BOLD);
        done.setMinHeight(2 * padding);
        done.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
        params.gravity = Gravity.END;
        panel.addView(done, params);
        ScrollView scroll = new ScrollView(context);
        scroll.addView(panel);
        scroll.setPadding(padding / 2, padding / 2, padding / 2, padding / 2);
        dialog.setView(scroll, 0, 0, 0, 0);
        dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        return dialog;
    }
    private static void addSlider(Context context, LinearLayout panel, int accent, String title, int min, int max,
                                  int initial, Setter setter, HookContext hooks) {
        TextView label = new TextView(context); panel.addView(label);
        label.setTextSize(16);
        SeekBar bar = new SeekBar(context); bar.setMax(max - min);
        bar.setContentDescription(title);
        bar.setMinimumHeight(Math.round(context.getResources().getDisplayMetrics().density * 48));
        bar.setProgressTintList(ColorStateList.valueOf(accent));
        bar.setThumbTintList(ColorStateList.valueOf(accent));
        bar.setProgress(Math.max(min, Math.min(max, initial)) - min);
        label.setText(title + " " + (bar.getProgress() + min) + "%");
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar view, int progress, boolean fromUser) {
                label.setText(title + " " + (progress + min) + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar view) { }
            @Override public void onStopTrackingTouch(SeekBar view) {
                try { setter.set(view.getProgress() + min); }
                catch (Exception e) { hooks.failure("settings/" + title, e); failure(context); }
            }
        });
        panel.addView(bar);
    }
    private static void failure(Context context) { Toast.makeText(context, "未能应用设置，请查看模块日志", Toast.LENGTH_SHORT).show(); }
    @FunctionalInterface private interface Setter { void set(int value) throws Exception; }
}
