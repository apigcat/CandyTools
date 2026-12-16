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
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 通用 appops 权限页：剪贴板 / 唤醒锁 / 网络唤醒 / 身体传感器。 */
public class ClipboardActivity extends Activity {

    private static final int S_ALL = 0;
    private static final int S_USER = 1;
    private static final int S_SYSTEM = 2;

    private static final int F_DEFAULT = 0;
    private static final int F_DENIED = 1;
    private static final int F_ALLOWED = 2;

    private final List<AppEntry> userApps = new ArrayList<AppEntry>();
    private final List<AppEntry> sysApps = new ArrayList<AppEntry>();
    private final Set<String> allowSet = new HashSet<String>();
    private final Set<String> ignoreSet = new HashSet<String>();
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

    private static final class AppEntry {
        String label;
        String pkg;
    }

    protected String[] ops() {
        if (extraOps != null && extraOps.length() > 0) {
            return new String[]{extraOps};
        }
        return new String[]{"READ_CLIPBOARD"};
    }

    /** 可选：覆盖 ops() 返回的 AppOps（逗号分隔）。 */
    public static final String EXTRA_OPS = "ops";
    /** 可选：进入后自动勾选的包（换行分隔）。 */
    public static final String EXTRA_PRESELECT = "preselect";
    /** 可选：true 时隐藏范围与筛选，只列 pool 里的包。 */
    public static final String EXTRA_LOCKED = "locked";
    /** 可选：锁定模式下要展示的全部包（换行分隔）。 */
    public static final String EXTRA_POOL = "pool";

    private String extraOps;
    private boolean locked;
    /** 锁定模式下要展示的固定包列表。 */
    private final java.util.Set<String> lockedPool = new java.util.LinkedHashSet<String>();

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(ThemeHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        extraOps = getIntent().getStringExtra(EXTRA_OPS);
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
                renderList();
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
        String[] scopes = new String[]{"全部程序", "用户程序", "系统程序"};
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
                    renderList();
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
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aLp.topMargin = dp(8);
        root.addView(actionRow, aLp);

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
        swapBar.setSides(iconAllow(), 0xFF22C55E, iconDeny(), 0xFFEF4444);
        swapBar.setOnCommit(new SwapBar.OnCommit() {
            @Override
            public void onCommit(boolean left) {
                startRun(left ? "allow" : "ignore");
            }
        });
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(10);
        sLp.bottomMargin = dp(12);
        root.addView(swapBar, sLp);

        setContentView(root);
        styleChips();
        loadApps();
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

    private void styleChips() {
        for (int i = 0; i < scopeChips.size(); i++) {
            boolean active = i == scope;
            scopeChips.get(i).setTextColor(getResources().getColor(
                    active ? R.color.neon : R.color.text_secondary));
            scopeChips.get(i).setBackgroundResource(
                    active ? R.drawable.chip_bg : R.drawable.card_bg);
        }
    }

    private void showFilterMenu() {
        String[] names = {"默认", "已禁用", "已允许"};
        new AlertDialog.Builder(this)
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        filter = which;
                        filterChip.setText(names[which] + " ▾");
                        checked.clear();
                        renderList();
                    }
                })
                .show();
    }

    /** 左滑：允许；右滑：禁用。已处于目标状态的先剔除。 */
    /** 「允许」用的图标，子类按权限类型覆盖。 */
    protected int iconAllow() {
        return SwapBar.ICON_CLIPBOARD;
    }

    /** 「禁止」用的图标，子类按权限类型覆盖。 */
    protected int iconDeny() {
        return SwapBar.ICON_CLIPBOARD;
    }

    private void startRun(String mode) {
        final List<String> targets = new ArrayList<String>(checked);
        // 无论后面走哪条 return，都先把滑块还原，否则图标停在半路，下次拖不动。
        swapBar.releaseBar();
        if (targets.isEmpty()) {
            Toast.makeText(this, "请先勾选应用（可点全选）", Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> todo = new ArrayList<String>();
        for (String pkg : targets) {
            boolean denied = ignoreSet.contains(pkg);
            boolean already = "ignore".equals(mode) ? denied : !denied;
            if (!already) {
                todo.add(pkg);
            }
        }
        int same = targets.size() - todo.size();
        if (todo.isEmpty()) {
            Toast.makeText(this, "所选 " + targets.size() + " 项已全部处于目标状态",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        String op = "ignore".equals(mode) ? "禁用" : "允许";
        swapBar.setBusy(true, op + "中 0/" + todo.size());
        runBatch(mode, todo, op, same);
    }

    private void runBatch(final String mode, final List<String> targets,
                          final String op, final int same) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                int ok = 0;
                for (int i = 0; i < targets.size(); i++) {
                    StringBuilder cmd = new StringBuilder();
                    for (String o : ops()) {
                        cmd.append("cmd appops set ").append(targets.get(i)).append(' ')
                                .append(o).append(' ').append(mode).append("; ");
                    }
                    if (Shell.su(cmd.toString()).code == 0) {
                        ok++;
                    }
                    final int done = i + 1;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            swapBar.setBusy(true, op + "中 " + done + "/" + targets.size());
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
                        Toast.makeText(ClipboardActivity.this, msg,
                                Toast.LENGTH_SHORT).show();
                        checked.clear();
                        loadApps();
                    }
                });
            }
        }, "ops-batch").start();
    }

    private void loadApps() {
        final PackageManager pm = getPackageManager();
        new Thread(new Runnable() {
            @Override
            public void run() {
                userApps.clear();
                sysApps.clear();
                allowSet.clear();
                ignoreSet.clear();

                List<ApplicationInfo> infos = pm.getInstalledApplications(0);
                for (ApplicationInfo info : infos) {
                    AppEntry e = new AppEntry();
                    e.pkg = info.packageName;
                    e.label = String.valueOf(info.loadLabel(pm));
                    boolean system = (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                    if (system) {
                        sysApps.add(e);
                    } else {
                        userApps.add(e);
                    }
                }
                Comparator<AppEntry> byLabel = new Comparator<AppEntry>() {
                    @Override
                    public int compare(AppEntry a, AppEntry b) {
                        return a.label.compareToIgnoreCase(b.label);
                    }
                };
                Collections.sort(userApps, byLabel);
                Collections.sort(sysApps, byLabel);

                for (String o : ops()) {
                    allowSet.addAll(queryOp(o, "allow"));
                    ignoreSet.addAll(queryOp(o, "ignore"));
                }
                if (locked) {
                    addMissingPoolEntries(pm);
                }

                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        String name = getIntent().getStringExtra("label");
                        if (name != null) {
                            setTitle(name);
                        }
                        renderList();
                    }
                });
            }
        }, "ops-load").start();
    }

    /** 锁定模式：补上池子里没装的应用，保证列表条数与备份一致。 */
    private void addMissingPoolEntries(final PackageManager pm) {
        for (String pkg : lockedPool) {
            boolean known = false;
            for (AppEntry e : userApps) {
                if (e.pkg.equals(pkg)) {
                    known = true;
                    break;
                }
            }
            if (!known) {
                for (AppEntry e : sysApps) {
                    if (e.pkg.equals(pkg)) {
                        known = true;
                        break;
                    }
                }
            }
            if (known) {
                continue;
            }
            AppEntry e = new AppEntry();
            e.pkg = pkg;
            e.label = pkg;
            sysApps.add(e);
        }
    }

    private List<String> queryOp(String op, String mode) {
        List<String> result = new ArrayList<String>();
        Shell.Result r = Shell.su("appops query-op " + op + " " + mode);
        for (String line : r.out.split("\n")) {
            String s = line.trim();
            if (s.contains(".") && !s.contains(" ")) {
                result.add(s);
            }
        }
        return result;
    }

    private void selectAll() {
        List<AppEntry> src = visibleEntries();
        if (checked.size() >= src.size()) {
            checked.clear();
        } else {
            checked.clear();
            for (AppEntry e : src) {
                checked.add(e.pkg);
            }
        }
        renderList();
    }

    private boolean inScope(AppEntry e) {
        if (locked) {
            return lockedPool.contains(e.pkg);
        }
        boolean system = sysApps.contains(e);
        if (scope == S_ALL) {
            return true;
        }
        return scope == S_SYSTEM ? system : !system;
    }

    private List<AppEntry> visibleEntries() {
        List<AppEntry> pool = new ArrayList<AppEntry>();
        pool.addAll(userApps);
        pool.addAll(sysApps);
        List<AppEntry> out = new ArrayList<AppEntry>();
        for (AppEntry e : pool) {
            boolean allow = allowSet.contains(e.pkg);
            boolean ignore = ignoreSet.contains(e.pkg);
            if (!inScope(e)) {
                continue;
            }
            if (!query.isEmpty()) {
                String label = e.label == null ? "" : e.label.toLowerCase(Locale.US);
                if (!label.contains(query) && !e.pkg.toLowerCase(Locale.US).contains(query)) {
                    continue;
                }
            }
            if (locked) {
                out.add(e);
                continue;
            }
            if (filter == F_DENIED && !ignore) {
                continue;
            }
            if (filter == F_ALLOWED && !allow) {
                continue;
            }
            out.add(e);
        }
        Collections.sort(out, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                if (locked) {
                    int ia = lockedIndex(a.pkg);
                    int ib = lockedIndex(b.pkg);
                    return ia < ib ? -1 : (ia > ib ? 1 : 0);
                }
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return out;
    }

    private int lockedIndex(String pkg) {
        int i = 0;
        for (String p : lockedPool) {
            if (p.equals(pkg)) {
                return i;
            }
            i++;
        }
        return Integer.MAX_VALUE;
    }

    private void renderList() {
        list.removeAllViews();
        List<AppEntry> shown = visibleEntries();
        summary.setText("共 " + shown.size() + " 项 · 已选 " + checked.size());
        if (shown.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("没有匹配的应用");
            empty.setTextColor(getResources().getColor(R.color.text_secondary));
            empty.setPadding(0, dp(20), 0, 0);
            list.addView(empty);
            return;
        }
        int count = 0;
        for (AppEntry e : shown) {
            if (count++ >= 200) {
                break;
            }
            addRow(e, allowSet.contains(e.pkg), ignoreSet.contains(e.pkg));
        }
    }

    private void addRow(final AppEntry entry, boolean allow, boolean ignore) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.card_bg);
        int p = dp(10);
        row.setPadding(p, p, p, p);

        CheckBox box = new CheckBox(this);
        box.setChecked(checked.contains(entry.pkg));
        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (((CheckBox) v).isChecked()) {
                    checked.add(entry.pkg);
                } else {
                    checked.remove(entry.pkg);
                }
                summary.setText("共 " + visibleEntries().size()
                        + " 项 · 已选 " + checked.size());
            }
        });
        row.addView(box);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);

        TextView name = new TextView(this);
        name.setText(entry.label);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        name.setTextColor(getResources().getColor(R.color.text_primary));
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setMaxLines(1);
        texts.addView(name);

        String state = ignore ? "已禁用" : (allow ? "已允许" : "默认");
        TextView pkg = new TextView(this);
        pkg.setText(entry.pkg + " · " + state);
        pkg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        pkg.setTextColor(ignore ? 0xFFEF4444 : (allow ? 0xFF22C55E : 0xFF6B7280));
        pkg.setMaxLines(1);
        texts.addView(pkg);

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

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
