package com.candy.tools;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 卸载 / 冰冻 列表页。mode=uninstall 或 freeze。 */
public class AppOpsListActivity extends Activity {

    public static final String EXTRA_MODE = "mode";
    public static final String MODE_FREEZE = "freeze";
    public static final String MODE_UNINSTALL = "uninstall";

    /** 可选：进入后自动勾选的包（换行分隔）。 */
    public static final String EXTRA_PRESELECT = "preselect";
    /** 可选：true 时不显示范围/筛选，只列外面选中的那批包。 */
    public static final String EXTRA_LOCKED = "locked";
    /** 可选：锁定模式下要展示的全部包（换行分隔），不传则只展示预选的包。 */
    public static final String EXTRA_POOL = "pool";

    private static final int S_ALL = 0;
    private static final int S_SYSTEM = 2;

    private static final int F_DEFAULT = 0;
    private static final int F_YES = 1;
    private static final int F_NO = 2;

    private static final Pattern P_PKG = Pattern.compile("package:(\\S+)");

    private boolean freezeMode = true;

    private final Set<String> installed = new HashSet<String>();
    private final Set<String> frozenPkgs = new HashSet<String>();
    private final Set<String> uninstalled = new HashSet<String>();
    /** 锁定模式下要展示的固定包列表。 */
    private final Set<String> lockedPool = new java.util.LinkedHashSet<String>();
    private final Map<String, String> labels = new HashMap<String, String>();
    private final Map<String, Boolean> systemFlags = new HashMap<String, Boolean>();
    private final Set<String> checked = new HashSet<String>();
    private final List<TextView> scopeChips = new ArrayList<TextView>();

    private LinearLayout list;
    private EditText search;
    private TextView filterChip;
    private TextView summary;
    private SwapBar swapBar;
    private int scope = S_ALL;
    private int filter = F_DEFAULT;
    private String query = "";
    private boolean locked;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(ThemeHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        freezeMode = MODE_FREEZE.equals(getIntent().getStringExtra(EXTRA_MODE));
        locked = getIntent().getBooleanExtra(EXTRA_LOCKED, false);
        String pre = getIntent().getStringExtra(EXTRA_PRESELECT);
        if (pre != null) {
            for (String p : pre.split("\n")) {
                if (p.trim().length() > 0) {
                    checked.add(p.trim());
                }
            }
        }
        String poolExtra = getIntent().getStringExtra(EXTRA_POOL);
        if (poolExtra != null) {
            for (String p : poolExtra.split("\n")) {
                if (p.trim().length() > 0) {
                    lockedPool.add(p.trim());
                }
            }
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getResources().getColor(R.color.bg));
        int pad = dp(16);
        root.setPadding(pad, pad, pad, 0);

        search = new EditText(this);
        search.setHint("搜索应用");
        search.setSingleLine(true);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        search.setTextColor(getResources().getColor(R.color.text_primary));
        search.setHintTextColor(getResources().getColor(R.color.text_tertiary));
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                query = s.toString().trim().toLowerCase(Locale.US);
                render();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        root.addView(search, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout scopeRow = new LinearLayout(this);
        scopeRow.setOrientation(LinearLayout.HORIZONTAL);
        if (locked) {
            scopeRow.setVisibility(View.GONE);
        }
        String[] scopes = freezeMode
                ? new String[]{"全部程序", "用户程序", "系统程序"}
                : new String[]{"系统应用"};
        for (int i = 0; i < scopes.length; i++) {
            final int idx = i;
            TextView chip = chip(scopes[i]);
            chip.setGravity(Gravity.CENTER);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    scope = idx;
                    checked.clear();
                    styleChips();
                    render();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) {
                lp.leftMargin = dp(6);
            }
            scopeRow.addView(chip, lp);
            scopeChips.add(chip);
        }
        LinearLayout.LayoutParams scopeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scopeLp.topMargin = dp(8);
        root.addView(scopeRow, scopeLp);

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.addView(bulk("全选", "#6750A4", new Runnable() {
            @Override
            public void run() {
                selectAll();
            }
        }));

        filterChip = bulk("默认 ▾", "#7C3AED", new Runnable() {
            @Override
            public void run() {
                showFilterMenu();
            }
        });
        actionRow.addView(filterChip);
        if (locked) {
            filterChip.setVisibility(View.GONE);
        }

        HorizontalScrollView actionScroll = new HorizontalScrollView(this);
        actionScroll.setHorizontalScrollBarEnabled(false);
        actionScroll.addView(actionRow);
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aLp.topMargin = dp(8);
        root.addView(actionScroll, aLp);

        summary = new TextView(this);
        summary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        summary.setTextColor(getResources().getColor(R.color.text_tertiary));
        LinearLayout.LayoutParams sumLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sumLp.topMargin = dp(6);
        root.addView(summary, sumLp);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lLp.topMargin = dp(6);
        root.addView(scroll, lLp);

        swapBar = new SwapBar(this);
        if (freezeMode) {
            swapBar.setSides(SwapBar.ICON_SUN, 0xFF22C55E,
                    SwapBar.ICON_SNOW, 0xFFEF4444);
        } else {
            swapBar.setSides(SwapBar.ICON_INSTALL, 0xFF22C55E,
                    SwapBar.ICON_UNINSTALL, 0xFFEF4444);
        }
        swapBar.setOnCommit(new SwapBar.OnCommit() {
            @Override
            public void onCommit(boolean left) {
                startRun(left ? greenOp() : redOp());
            }
        });
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(10);
        sLp.bottomMargin = dp(12);
        root.addView(swapBar, sLp);

        setContentView(root);
        styleChips();
        load();
    }

    /** 左侧图标滑到最右：绿色动作（解冻 / 安装）；右侧图标滑到最左：红色动作（冰冻 / 卸载）。 */
    private String greenOp() {
        return freezeMode ? "解冻" : "安装";
    }

    private String redOp() {
        return freezeMode ? "冰冻" : "卸载";
    }

    private TextView chip(String text) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setPadding(dp(6), dp(8), dp(6), dp(8));
        return v;
    }

    private TextView bulk(String text, String color, final Runnable action) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setTextColor(android.graphics.Color.parseColor(color));
        v.setBackgroundResource(R.drawable.btn_ghost);
        v.setPadding(dp(10), dp(6), dp(10), dp(6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(6);
        v.setLayoutParams(lp);
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                action.run();
            }
        });
        return v;
    }

    private void showFilterMenu() {
        String[] names = freezeMode
                ? new String[]{"默认", "已冻", "未冻"}
                : new String[]{"默认", "已卸", "未卸"};
        new AlertDialog.Builder(this)
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        filter = which;
                        filterChip.setText(names[which] + " ▾");
                        checked.clear();
                        render();
                    }
                })
                .show();
    }

    private void startRun(String op) {
        List<String> targets = new ArrayList<String>(checked);
        swapBar.releaseBar();
        if (targets.isEmpty()) {
            Toast.makeText(this, "请先勾选应用（可点全选）", Toast.LENGTH_SHORT).show();
            return;
        }
        // 已处于目标状态的条目直接跳过，只执行需要变化的
        List<String> todo = new ArrayList<String>();
        for (String pkg : targets) {
            boolean done;
            if ("解冻".equals(op)) {
                done = !frozenPkgs.contains(pkg);
            } else if ("冰冻".equals(op)) {
                done = frozenPkgs.contains(pkg);
            } else if ("安装".equals(op)) {
                done = installed.contains(pkg);
            } else {
                done = uninstalled.contains(pkg);
            }
            if (!done) {
                todo.add(pkg);
            }
        }
        int same = targets.size() - todo.size();
        if (todo.isEmpty()) {
            Toast.makeText(this, "所选 " + targets.size() + " 项已全部处于目标状态",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        swapBar.setBusy(true, op + "中 0/" + todo.size());
        swapBar.setVisibility(View.VISIBLE);
        runOp(op, todo, same);
    }

    private void runOp(final String op, final List<String> targets, final int same) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                int ok = 0;
                for (int i = 0; i < targets.size(); i++) {
                    String pkg = targets.get(i);
                    String cmd;
                    if ("解冻".equals(op)) {
                        cmd = "pm unsuspend --user 0 " + pkg + " >/dev/null 2>&1; "
                                + "am set-inactive " + pkg + " false >/dev/null 2>&1; "
                                + "pm enable " + pkg;
                    } else if ("冰冻".equals(op)) {
                        cmd = "pm disable-user --user 0 " + pkg;
                    } else if ("安装".equals(op)) {
                        cmd = "pm install-existing " + pkg;
                    } else {
                        cmd = "pm uninstall --user 0 " + pkg;
                    }
                    if (Shell.su(cmd).code == 0) {
                        ok++;
                    }
                    final int done = i + 1;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            swapBar.setBusy(true, op + "中 " + done + "/" + targets.size());
                            if (done % 5 == 0) {
                                summary.setText("共 " + visiblePackages().size()
                                        + " 项 · 已选 " + checked.size());
                            }
                        }
                    });
                }
                final int success = ok;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        swapBar.setBusy(false, null);
                        String msg = op + "完成：" + success + "/" + targets.size();
                        if (same > 0) {
                            msg += "（跳过已达标 " + same + " 项）";
                        }
                        Toast.makeText(AppOpsListActivity.this, msg,
                                Toast.LENGTH_SHORT).show();
                        checked.clear();
                        load();
                    }
                });
            }
        }, "ops-run").start();
    }

    private void styleChips() {
        for (int i = 0; i < scopeChips.size(); i++) {
            boolean active = i == scope;
            scopeChips.get(i).setTextColor(getResources().getColor(
                    active ? R.color.neon : R.color.text_secondary));
            scopeChips.get(i).setBackgroundResource(
                    active ? R.drawable.chip_bg : R.drawable.card_bg);
        }
    }

    private void load() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                installed.clear();
                frozenPkgs.clear();
                uninstalled.clear();
                labels.clear();
                systemFlags.clear();

                Set<String> all = queryPackages("pm list packages -u --user 0");
                installed.addAll(queryPackages("pm list packages --user 0"));
                frozenPkgs.addAll(queryFrozen3(installed));
                frozenPkgs.retainAll(installed);
                for (String p : all) {
                    if (!installed.contains(p)) {
                        uninstalled.add(p);
                    }
                }

                PackageManager pm = getPackageManager();
                Map<String, String> paths = queryPaths();
                for (String pkg : installed) {
                    try {
                        ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
                        labels.put(pkg, String.valueOf(info.loadLabel(pm)));
                    } catch (Throwable ignored) {
                        labels.put(pkg, pkg);
                    }
                    String path = paths.get(pkg);
                    systemFlags.put(pkg, path == null ? isSystemLike(pkg) : isSystemPath(path));
                }
                for (String pkg : uninstalled) {
                    String path = paths.get(pkg);
                    labels.put(pkg, pkg);
                    systemFlags.put(pkg, path == null ? isSystemLike(pkg) : isSystemPath(path));
                }
                // 锁定模式：池子里可能有已卸载（未安装）的包，也要补上标签。
                for (String pkg : lockedPool) {
                    if (labels.containsKey(pkg)) {
                        continue;
                    }
                    String path = paths.get(pkg);
                    systemFlags.put(pkg, path == null ? isSystemLike(pkg) : isSystemPath(path));
                    try {
                        ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
                        labels.put(pkg, String.valueOf(info.loadLabel(pm)));
                    } catch (Throwable ignored) {
                        labels.put(pkg, pkg);
                    }
                }

                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        render();
                    }
                });
            }
        }, "ops-load").start();
    }

    /** 取 User 0 段 enabled=3 的包，这才是真正的「已冻结」。 */
    private Set<String> queryFrozen3(Set<String> pool) {
        Set<String> result = new HashSet<String>();
        String cur = null;
        boolean user0 = false;
        Shell.Result r = Shell.su("dumpsys package");
        for (String line : r.out.split("\n")) {
            String t = line.trim();
            if (t.startsWith("Package [")) {
                String p = t.substring(9).trim();
                int sp = p.indexOf(']');
                if (sp > 0) {
                    p = p.substring(0, sp);
                }
                cur = p;
                user0 = false;
                continue;
            }
            if (cur == null) {
                continue;
            }
            if (t.startsWith("User 0:")) {
                user0 = true;
            } else if (t.startsWith("User ") && !t.startsWith("User 0:")) {
                user0 = false;
            }
            if (user0 && (t.contains("enabled=3") || t.contains("enabled=2"))) {
                if (pool.contains(cur)) {
                    result.add(cur);
                }
                user0 = false;
            }
        }
        return result;
    }

    private Set<String> queryPackages(String cmd) {
        Set<String> result = new HashSet<String>();
        Shell.Result r = Shell.su(cmd);
        Matcher m = P_PKG.matcher(r.out);
        while (m.find()) {
            result.add(m.group(1));
        }
        return result;
    }

    private Map<String, String> queryPaths() {
        Map<String, String> result = new HashMap<String, String>();
        Shell.Result r = Shell.su("pm list packages -f -u --user 0");
        for (String line : r.out.split("\n")) {
            String t = line.trim();
            if (!t.startsWith("package:")) {
                continue;
            }
            String body = t.substring("package:".length());
            int eq = body.lastIndexOf('=');
            if (eq <= 0) {
                continue;
            }
            result.put(body.substring(eq + 1).trim(), body.substring(0, eq).trim());
        }
        return result;
    }

    private boolean isSystemPath(String path) {
        if (path == null) {
            return false;
        }
        String p = path.startsWith("/data") ? null : path;
        if (p == null) {
            return false;
        }
        return path.startsWith("/system/") || path.startsWith("/system_ext/")
                || path.startsWith("/product/") || path.startsWith("/vendor/")
                || path.startsWith("/odm/") || path.startsWith("/apex/")
                || path.startsWith("/prism/") || path.startsWith("/opt/");
    }

    private boolean isSystemLike(String pkg) {
        return pkg.startsWith("com.android.") || pkg.startsWith("com.google.")
                || pkg.startsWith("com.samsung.") || pkg.startsWith("com.sec.");
    }

    private boolean inScope(String pkg) {
        if (locked) {
            return lockedPool.contains(pkg);
        }
        boolean sys = Boolean.TRUE.equals(systemFlags.get(pkg));
        if (!freezeMode) {
            return sys;
        }
        if (scope == S_ALL) {
            return true;
        }
        return scope == S_SYSTEM ? sys : !sys;
    }

    private boolean matches(String pkg) {
        if (query.isEmpty()) {
            return true;
        }
        String label = labels.containsKey(pkg) ? labels.get(pkg) : pkg;
        return label.toLowerCase(Locale.US).contains(query)
                || pkg.toLowerCase(Locale.US).contains(query);
    }

    private List<String> visiblePackages() {
        List<String> shown = new ArrayList<String>();
        if (freezeMode) {
            if (locked) {
                // 锁定模式：只列外面传进来的那批包，顺序照传入顺序。
                for (String p : lockedPool) {
                    if (matches(p)) {
                        shown.add(p);
                    }
                }
                return shown;
            }
            Set<String> pool = new HashSet<String>(installed);
            pool.addAll(uninstalled);
            for (String p : pool) {
                boolean frozen = frozenPkgs.contains(p);
                boolean removed = uninstalled.contains(p);
                if (!inScope(p) || !matches(p)) {
                    continue;
                }
                if (filter == F_YES && (!frozen || removed)) {
                    continue;
                }
                if (filter == F_NO && (frozen || removed)) {
                    continue;
                }
                shown.add(p);
            }
        } else {
            if (locked) {
                // 锁定模式（手动恢复）：只列备份里的那批包，不再按已装 / 已卸自动铺开。
                for (String p : lockedPool) {
                    if (matches(p)) {
                        shown.add(p);
                    }
                }
            } else if (filter == F_YES || filter == F_DEFAULT) {
                for (String p : uninstalled) {
                    if (matches(p)) {
                        shown.add(p);
                    }
                }
            }
            if (!locked && (filter == F_NO || filter == F_DEFAULT)) {
                for (String p : installed) {
                    if (Boolean.TRUE.equals(systemFlags.get(p)) && matches(p)) {
                        shown.add(p);
                    }
                }
            }
        }
        Collections.sort(shown, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                String la = labels.containsKey(a) ? labels.get(a) : a;
                String lb = labels.containsKey(b) ? labels.get(b) : b;
                return la.compareToIgnoreCase(lb);
            }
        });
        return shown;
    }

    private void render() {
        list.removeAllViews();
        List<String> shown = visiblePackages();
        summary.setText(locked
                ? "恢复目标 · 共 " + shown.size() + " 项 · 已选 " + checked.size()
                : "共 " + shown.size() + " 项 · 已选 " + checked.size());
        if (shown.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("没有匹配的应用");
            empty.setTextColor(getResources().getColor(R.color.text_secondary));
            empty.setPadding(0, dp(20), 0, 0);
            list.addView(empty);
            return;
        }
        int count = 0;
        for (String pkg : shown) {
            if (count++ >= 200) {
                break;
            }
            addRow(pkg);
        }
    }

    private void addRow(final String pkg) {
        boolean frozen = frozenPkgs.contains(pkg);
        boolean removed = uninstalled.contains(pkg);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.card_bg);
        int p = dp(10);
        row.setPadding(p, p, p, p);

        CheckBox box = new CheckBox(this);
        box.setChecked(checked.contains(pkg));
        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (((CheckBox) v).isChecked()) {
                    checked.add(pkg);
                } else {
                    checked.remove(pkg);
                }
                summary.setText("共 " + visiblePackages().size() + " 项 · 已选 " + checked.size());
            }
        });
        row.addView(box);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);

        TextView name = new TextView(this);
        String label = labels.containsKey(pkg) ? labels.get(pkg) : pkg;
        name.setText(label);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        name.setTextColor(getResources().getColor(R.color.text_primary));
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setMaxLines(1);
        texts.addView(name);

        TextView sub = new TextView(this);
        String state;
        int color;
        if (freezeMode) {
            if (removed) {
                state = "已卸载";
                color = 0xFFEF4444;
            } else if (frozen) {
                state = "已冰冻";
                color = 0xFFEF4444;
            } else {
                state = "未冻结";
                color = 0xFF22C55E;
            }
        } else {
            state = removed ? "已卸载" : "已安装";
            color = removed ? 0xFFEF4444 : 0xFF22C55E;
        }
        sub.setText(pkg + " · " + state);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        sub.setTextColor(color);
        sub.setMaxLines(1);
        texts.addView(sub);

        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(8);
        list.addView(row, rowLp);
        row.setAlpha(0f);
        row.setTranslationY(dp(10));
        row.animate().alpha(1f).translationY(0f)
                .setStartDelay(Math.min(list.getChildCount(), 12) * 25L)
                .setDuration(200).start();
    }

    private void selectAll() {
        List<String> shown = visiblePackages();
        if (shown.isEmpty()) {
            return;
        }
        // 已全选则反选（清空），否则补齐全部。
        if (checked.containsAll(shown)) {
            checked.removeAll(shown);
        } else {
            checked.addAll(shown);
        }
        updateSummary();
        render();
    }

    /** 刷新顶部计数文案。 */
    private void updateSummary() {
        summary.setText((locked ? "恢复目标 · 共 " : "共 ") + visiblePackages().size()
                + " 项 · 已选 " + checked.size());
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
