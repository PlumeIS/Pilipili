package cn.plumc.fkbilibili;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.pm.PackageInfoCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import cn.plumc.fkbilibili.core.Config;
import io.github.libxposed.service.XposedService;

public final class MainActivity extends AppCompatActivity {
    private static final String HOME = "home";
    private static final String SUPPORTED = "国际版 3.20.4";
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor();
    private final Runnable serviceChanged = () -> runOnUiThread(() -> refresh(true));
    private final OnBackPressedCallback back = new OnBackPressedCallback(false) {
        @Override public void handleOnBackPressed() { leaveSettings(); }
    };

    private SettingsViews ui;
    private NestedScrollView scroll;
    private LinearLayout body;
    private MaterialToolbar toolbar;
    private String page = HOME;
    private SharedPreferences prefs;
    private TextInputEditText keywords;
    private String draft;
    private String savedKeywords = "";
    private int restoreY;
    private String framework;
    private String client;
    private boolean scoped;
    private boolean compatible;
    private boolean connected;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            page = state.getString("page", HOME);
            draft = state.getString("draft");
            restoreY = state.getInt("scroll");
        }
        ui = new SettingsViews(this);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        boolean light = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                != Configuration.UI_MODE_NIGHT_YES;
        LinearLayout root = ui.stack();
        root.setBackgroundColor(ui.color(R.color.page));
        toolbar = new MaterialToolbar(this);
        toolbar.setBackgroundColor(ui.color(R.color.page));
        toolbar.setTitleTextColor(ui.color(R.color.ink));
        toolbar.setNavigationIconTint(ui.color(R.color.ink));
        toolbar.setMinimumHeight(ui.dp(64));
        toolbar.setContentInsetsRelative(ui.dp(22), ui.dp(8));
        toolbar.setNavigationOnClickListener(v -> leaveSettings());
        MenuItem about = toolbar.getMenu().add("关于 Pilipili");
        about.setIcon(R.drawable.ic_info);
        about.getIcon().mutate().setTint(ui.color(R.color.ink));
        about.setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        about.setOnMenuItemClickListener(item -> { showAbout(); return true; });
        root.addView(toolbar, ui.fill());
        scroll = new NestedScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        body = ui.stack();
        body.setFocusableInTouchMode(true);
        body.setPadding(ui.dp(18), ui.dp(8), ui.dp(18), ui.dp(32));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightStatusBars(light);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightNavigationBars(light);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int gutter = Math.max(0, (v.getWidth() - v.getPaddingLeft() - v.getPaddingRight() - ui.dp(640)) / 2);
            scroll.setPadding(gutter, 0, gutter, 0);
            toolbar.setPadding(gutter, 0, gutter, 0);
        });
        getOnBackPressedDispatcher().addCallback(this, back);
    }

    @Override protected void onStart() {
        super.onStart();
        SettingsApp.observe(serviceChanged);
        refresh(body.getChildCount() > 0);
    }

    @Override protected void onStop() {
        SettingsApp.remove(serviceChanged);
        super.onStop();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("page", page);
        state.putString("draft", pendingKeywords());
        state.putInt("scroll", scroll.getScrollY());
        super.onSaveInstanceState(state);
    }

    private String pendingKeywords() {
        if (keywords == null) return draft;
        String current = keywords.getText().toString();
        return current.equals(savedKeywords) ? null : current;
    }

    private void leaveSettings() {
        if (pendingKeywords() == null) { open(HOME); return; }
        new MaterialAlertDialogBuilder(this).setTitle("关键词尚未保存")
                .setMessage("返回后将丢弃这次编辑。")
                .setPositiveButton("继续编辑", null)
                .setNegativeButton("丢弃并返回", (d, which) -> open(HOME)).show();
    }

    private void open(String destination) {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(body.getWindowToken(), 0);
        draft = null;
        page = destination;
        refresh(false);
    }

    private void refresh(boolean retain) {
        if (isFinishing() || isDestroyed()) return;
        if (retain) draft = pendingKeywords();
        int y = retain ? scroll.getScrollY() : restoreY;
        restoreY = 0;
        keywords = null;
        body.removeAllViews();
        body.requestFocus();
        boolean home = HOME.equals(page);
        back.setEnabled(!home);
        toolbar.setTitle(home ? getString(R.string.app_name) : Config.FIXES.equals(page) ? "修复模块" : "评论区模块");
        toolbar.setNavigationIcon(home ? null : AppCompatResources.getDrawable(this, R.drawable.ic_back));
        toolbar.setNavigationContentDescription(home ? null : "返回首页");
        readEnvironment();
        if (home) home();
        else {
            if (prefs == null) readOnlyHint();
            else if (!scoped || !compatible) warning(!scoped ? "请先在 LSPosed 勾选哔哩哔哩国际版。" : "设置将在安装匹配版本后生效。");
            if (Config.FIXES.equals(page)) fixes(); else comments();
        }
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    private void readEnvironment() {
        prefs = null;
        connected = scoped = compatible = false;
        framework = "未连接";
        XposedService service = SettingsApp.service;
        if (service != null) {
            try {
                framework = service.getFrameworkName() + " " + service.getFrameworkVersion() + " · API " + service.getApiVersion();
                scoped = service.getScope().contains(Config.TARGET);
                if (!HOME.equals(page)) prefs = service.getRemotePreferences(page);
                connected = true;
            } catch (RuntimeException e) { framework = "连接失效"; }
        }
        try {
            PackageInfo target = getPackageManager().getPackageInfo(Config.TARGET, 0);
            long code = PackageInfoCompat.getLongVersionCode(target);
            compatible = code == Config.VERSION_CODE && "3.20.4".equals(target.versionName);
            client = target.versionName + " (" + code + ")" + (compatible ? "" : " · 版本不匹配");
        } catch (PackageManager.NameNotFoundException e) { client = "未检测到客户端"; }
    }

    private void home() {
        Configuration config = getResources().getConfiguration();
        boolean wide = config.screenWidthDp >= 570 && config.fontScale <= 1.25f;
        boolean compact = wide && config.screenHeightDp < 500;
        LinearLayout hero = ui.card(body, R.color.mint, 0, 0, null);
        LinearLayout banner = ui.row();
        int space = ui.dp(compact ? 10 : 20);
        banner.setPadding(ui.dp(22), space, ui.dp(8), space);
        hero.addView(banner, ui.fill());
        LinearLayout message = ui.column(banner, 0, 0);
        if (!compact) {
            LinearLayout tag = ui.row();
            message.addView(tag);
            ui.icon(tag, R.drawable.ic_plug, R.color.mint_ink, 18);
            ui.text(tag, "  LSPosed", 14, R.color.mint_ink, true);
        }
        String headline = !connected ? "框架未连接" : !scoped ? "待设置作用域" : "框架已连接";
        TextView title = ui.text(message, headline, compact ? 21 : 25, R.color.mint_ink, true);
        title.setPadding(0, compact ? 0 : ui.dp(10), 0, ui.dp(6));
        String tip = !connected ? "请在 LSPosed 启用模块，再重开 Pilipili。"
                : !scoped ? "请勾选哔哩哔哩国际版。" : !compatible ? "请安装哔哩哔哩国际版 3.20.4。" : "已选择哔哩哔哩国际版。";
        ui.text(message, tip, 14, R.color.mint_ink, false);
        ImageView mascot = new ImageView(this);
        mascot.setImageResource(R.drawable.mascot);
        int size = compact ? 70 : Math.min(146, Math.max(84, config.screenWidthDp / 3));
        if (config.fontScale > 1.25f) size = 82;
        banner.addView(mascot, ui.square(size));

        if (!compact) ui.section(body, "功能模块");
        LinearLayout modules = wide ? ui.row() : ui.stack();
        modules.setPadding(0, compact ? ui.dp(12) : 0, 0, 0);
        body.addView(modules, ui.fill());
        moduleCard(modules, Config.FIXES, R.drawable.ic_tune, "修复模块", wide ? "弹幕与直播" : "人像防遮挡、弹幕设置与直播充值");
        moduleCard(modules, Config.COMMENTS, R.drawable.ic_chat, "评论区模块", wide ? "关键词与提及" : "关键词与 @ 提及过滤");

        ui.section(body, "运行环境");
        LinearLayout panel = ui.card(body, R.color.surface, 0, 0, null);
        environmentRow(panel, R.drawable.ic_layers, "LSPosed", framework);
        ui.divider(panel);
        environmentRow(panel, R.drawable.ic_tv, "哔哩哔哩国际版", client);
        LinearLayout actions = ui.row();
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        actions.setPadding(ui.dp(8), 0, ui.dp(10), ui.dp(6));
        panel.addView(actions, ui.fill());
        actions.addView(ui.button("复制诊断信息", R.drawable.ic_copy,
                R.attr.diagnosticsButtonStyle, this::copyDiagnostics));
        TextView footer = ui.text(body, "Pilipili  ·  " + BuildConfig.VERSION_NAME, 13, R.color.muted, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, ui.dp(24), 0, 0);
    }

    private void moduleCard(LinearLayout parent, String key, int icon, String label, String summary) {
        boolean second = Config.COMMENTS.equals(key);
        boolean wide = parent.getOrientation() == LinearLayout.HORIZONTAL;
        LinearLayout card = ui.card(parent, R.color.surface, second && !wide ? 10 : 0, 16, () -> open(key));
        if (wide) {
            LinearLayout.LayoutParams params = ui.flex();
            if (second) params.setMarginStart(ui.dp(12));
            ((View) card.getParent()).setLayoutParams(params);
        }
        LinearLayout row = ui.row();
        card.addView(row, ui.fill());
        ui.badge(row, icon, second ? R.color.purple : R.color.accent, second ? R.color.lilac : R.color.mint);
        LinearLayout labels = ui.column(row, 15, 6);
        ui.text(labels, label, 18, R.color.ink, true);
        ui.caption(labels, summary);
        ui.icon(row, R.drawable.ic_arrow, R.color.muted, 22);
    }

    private void environmentRow(LinearLayout panel, int icon, String label, String value) {
        LinearLayout row = ui.row();
        row.setPadding(ui.dp(20), ui.dp(16), ui.dp(16), ui.dp(16));
        panel.addView(row, ui.fill());
        ui.icon(row, icon, R.color.muted, 23);
        LinearLayout labels = ui.column(row, 16, 0);
        ui.text(labels, label, 16, R.color.ink, true);
        ui.caption(labels, value);
    }

    private void showAbout() {
        new MaterialAlertDialogBuilder(this).setTitle("Pilipili  " + BuildConfig.VERSION_NAME)
                .setIcon(R.drawable.ic_book)
                .setMessage("适配哔哩哔哩" + SUPPORTED + "（8230800）\n\n在 LSPosed 中启用 Pilipili 并勾选客户端。打开模块和所需功能后，强行停止并重新打开哔哩哔哩。\n\n框架连接状态仅表示设置服务可用。要确认功能是否生效，请查看 LSPosed 中的 Pilipili 日志。")
                .setPositiveButton("知道了", null).show();
    }

    private void copyDiagnostics() {
        String report = "Pilipili " + BuildConfig.VERSION_NAME + "\n" + framework
                + "\n作用域 " + (!connected ? "未知" : scoped ? "已选择" : "未选择")
                + "\n" + client + "\nAndroid API " + android.os.Build.VERSION.SDK_INT;
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Pilipili", report));
        Snackbar.make(scroll, "已复制诊断信息，不含关键词", Snackbar.LENGTH_SHORT).show();
    }

    private void readOnlyHint() {
        warning("未连接 LSPosed，当前仅供预览。连接后即可读取和修改设置。");
    }

    private void warning(String message) {
        LinearLayout row = ui.row();
        row.setPadding(ui.dp(6), 0, ui.dp(6), ui.dp(16));
        body.addView(row, ui.fill());
        ui.icon(row, R.drawable.ic_info, R.color.muted, 20);
        ui.text(ui.column(row, 12, 0), message, 14, R.color.muted, false);
    }

    private LinearLayout group(String label) {
        ui.section(body, label);
        LinearLayout card = ui.card(body, R.color.surface, 0, 0, null);
        card.setPadding(ui.dp(18), ui.dp(4), ui.dp(16), ui.dp(6));
        return card;
    }

    private void master(String label) {
        LinearLayout card = ui.card(body, R.color.mint, 0, 0, null);
        card.setPadding(ui.dp(18), ui.dp(5), ui.dp(16), ui.dp(5));
        toggle(card, Config.ENABLED, label, null, false);
    }

    private void fixes() {
        master("启用修复模块");
        LinearLayout mask = group("人像防遮挡");
        toggle(mask, Config.MASK, "修复防遮挡开关", "同步短视频开关与播放器设置", false);
        ui.divider(mask);
        choices(mask, Config.MASK_MODE, new String[]{Config.FOLLOW, Config.OFF},
                new String[]{"跟随客户端开关", "强制关闭防遮挡"}, Config.FOLLOW);
        LinearLayout playback = group("播放与直播");
        toggle(playback, Config.DANMAKU_PAGE, "弹幕设置兼容页", "在详情页调节防遮挡、透明度和字号", false);
        ui.divider(playback);
        toggle(playback, Config.RECHARGE, "屏蔽直播电池充值", "阻止打开充值面板，关闭后恢复原入口", false);
        footnote("修改后请退出视频并重新播放。");
    }

    private void comments() {
        master("启用评论区模块");
        LinearLayout filter = group("关键词屏蔽");
        toggle(filter, Config.KEYWORDS_ENABLED, "屏蔽关键词", "命中主评论时隐藏整卡，命中子回复时仅隐藏该回复。", false);
        ui.divider(filter);
        toggle(filter, Config.IGNORE_CASE, "忽略英文字母大小写", null, true);
        TextInputLayout field = new TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        field.setHint("关键词");
        field.setHelperText("每行一项，按文字包含匹配");
        keywords = new TextInputEditText(field.getContext());
        keywords.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        keywords.setGravity(Gravity.TOP | Gravity.START);
        keywords.setMinLines(3);
        keywords.setMaxLines(9);
        savedKeywords = prefs == null ? "" : prefs.getString(Config.KEYWORDS, "");
        keywords.setText(draft == null ? savedKeywords : draft);
        field.addView(keywords, new LinearLayout.LayoutParams(-1, -2));
        field.setEnabled(prefs != null);
        filter.addView(field, ui.fill());
        MaterialButton save = ui.button("保存关键词", R.drawable.ic_check,
                com.google.android.material.R.attr.materialButtonStyle, this::saveKeywords);
        save.setEnabled(prefs != null);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
        params.gravity = Gravity.END;
        params.topMargin = ui.dp(8);
        params.bottomMargin = ui.dp(6);
        filter.addView(save, params);

        LinearLayout mentions = group("@ 提及屏蔽");
        choices(mentions, Config.AT_MODE, new String[]{"OFF", "ANY", "ONLY"},
                new String[]{"关闭", "出现即屏蔽", "无有效评论即屏蔽"}, "OFF");
        ui.divider(mentions);
        TextView hint = ui.caption(mentions, "只识别真实提及，楼中楼开头的回复对象不计入。选择第三项时，带正文、表情或图片的评论会保留。");
        hint.setPadding(0, ui.dp(14), 0, ui.dp(12));
        footnote("刷新评论后生效。通过通知或链接直达时，保留根评论作为上下文。");
    }

    private void footnote(String message) {
        ui.caption(body, message).setPadding(ui.dp(6), ui.dp(16), ui.dp(6), 0);
    }

    private void toggle(LinearLayout parent, String key, String label, String description, boolean fallback) {
        LinearLayout row = ui.row();
        row.setMinimumHeight(ui.dp(62));
        row.setPadding(0, ui.dp(12), 0, ui.dp(12));
        parent.addView(row, ui.fill());
        LinearLayout labels = ui.column(row, 0, 12);
        boolean master = Config.ENABLED.equals(key);
        ui.text(labels, label, master ? 18 : 16, master ? R.color.mint_ink : R.color.ink, true);
        if (description != null) ui.caption(labels, description);
        MaterialSwitch control = new MaterialSwitch(this);
        control.setContentDescription(description == null ? label : label + "，" + description);
        labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        control.setMinHeight(ui.dp(48));
        control.setEnabled(prefs != null);
        control.setChecked(prefs == null ? fallback : prefs.getBoolean(key, fallback));
        control.setOnCheckedChangeListener((b, checked) -> save(edit -> edit.putBoolean(key, checked), null));
        row.addView(control);
        if (prefs != null) {
            row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.setOnClickListener(v -> control.performClick());
        }
    }

    private void choices(LinearLayout parent, String key, String[] values, String[] labels, String fallback) {
        RadioGroup group = new RadioGroup(this);
        String selected = prefs == null ? fallback : prefs.getString(key, fallback);
        for (int i = 0; i < values.length; i++) {
            MaterialRadioButton button = new MaterialRadioButton(this);
            button.setId(View.generateViewId());
            button.setText(labels[i]);
            button.setTextSize(16);
            button.setTag(values[i]);
            button.setPaddingRelative(ui.dp(8), 0, 0, 0);
            button.setMinHeight(ui.dp(52));
            button.setEnabled(prefs != null);
            group.addView(button, new RadioGroup.LayoutParams(-1, -2));
            if (values[i].equals(selected)) group.check(button.getId());
        }
        group.setOnCheckedChangeListener((g, id) -> {
            if (id == View.NO_ID) return;
            String selection = (String) g.findViewById(id).getTag();
            save(edit -> edit.putString(key, selection), null);
        });
        parent.addView(group, ui.fill());
    }

    private void saveKeywords() {
        String value = keywords.getText().toString();
        save(edit -> edit.putString(Config.KEYWORDS, value), () -> {
            savedKeywords = value;
            draft = null;
            Snackbar.make(scroll, "关键词已保存，刷新评论后生效", Snackbar.LENGTH_SHORT).show();
        });
    }

    private void save(Consumer<SharedPreferences.Editor> change, Runnable onSaved) {
        SharedPreferences current = prefs;
        if (current == null) return;
        WRITER.execute(() -> {
            boolean success;
            try {
                SharedPreferences.Editor edit = current.edit();
                change.accept(edit);
                success = edit.commit();
            } catch (RuntimeException e) { success = false; }
            boolean saved = success;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (!saved) {
                    refresh(true);
                    new MaterialAlertDialogBuilder(this).setTitle("保存失败")
                            .setMessage("设置未同步到 LSPosed，请确认框架连接后重试。")
                            .setPositiveButton("知道了", null).show();
                } else if (onSaved != null && current == prefs) onSaved.run();
            });
        });
    }
}
