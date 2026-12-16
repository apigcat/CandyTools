package com.candy.tools;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 工具箱（Tools）。 */
public class ToolsActivity extends Activity {

    private static final Pattern P_XML_PKG = Pattern.compile(
            "<pkg>(.*?)</pkg>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    private static final String[] PERM_SECTIONS = {"clipboard", "wakelock", "networkwake"};
    private static final String[] PERM_NAMES = {"剪贴板", "唤醒锁", "网络唤醒"};
    private static final String[] PERM_OPS = {
            "READ_CLIPBOARD", "WAKE_LOCK", "RUN_ANY_IN_BACKGROUND"};

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(ThemeHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getResources().getColor(R.color.bg));
        int pad = dp(18);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("CandyTools");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        title.setTextColor(getResources().getColor(R.color.neon));
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setClickable(true);
        title.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                showRestoreDialog();
                return true;
            }
        });
        root.addView(title);

        addCard(root, "权限管理", PermissionHubActivity.class);
        addCard(root, "卸载冰冻", AppControlActivity.class);
        addCard(root, "系统监控", SystemMonitorActivity.class);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(getResources().getColor(R.color.bg));
        scroll.addView(root);
        setContentView(scroll);
    }

    private void addCard(LinearLayout parent, String name, final Class<?> target) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackgroundResource(R.drawable.card_bg);
        int p = dp(20);
        card.setPadding(p, p, p, p);
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(ToolsActivity.this, target));
            }
        });

        TextView t = new TextView(this);
        t.setText(name);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(getResources().getColor(R.color.text_primary));
        t.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(t);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = dp(12);
        parent.addView(card, cardLp);
    }

    /** 长按标题：弹出两个板块各自的一键还原 / 手动还原。 */
    private void showRestoreDialog() {
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int bp = dp(16);
        box.setPadding(bp, bp, bp, bp);

        final TextView appDesc = new TextView(this);
        appDesc.setText("读取中…");
        appDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        appDesc.setTextColor(getResources().getColor(R.color.text_secondary));
        box.addView(sectionHeader("卸载冰冻"), lp(0));
        box.addView(appDesc, lp(6));
        box.addView(buttonRow(
                "一键还原", new Runnable() {
                    @Override
                    public void run() {
                        restoreApp();
                    }
                },
                "手动还原", new Runnable() {
                    @Override
                    public void run() {
                        startActivity(new Intent(ToolsActivity.this, RestoreActivity.class));
                    }
                }), lp(10));

        final TextView permDesc = new TextView(this);
        permDesc.setText("读取中…");
        permDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        permDesc.setTextColor(getResources().getColor(R.color.text_secondary));
        box.addView(sectionHeader("权限管理"), lp(18));
        box.addView(permDesc, lp(6));
        box.addView(buttonRow(
                "一键还原", new Runnable() {
                    @Override
                    public void run() {
                        restorePerm();
                    }
                },
                "手动还原", new Runnable() {
                    @Override
                    public void run() {
                        startActivity(new Intent(ToolsActivity.this, PermRestoreActivity.class));
                    }
                }), lp(10));

        new AlertDialog.Builder(this)
                .setView(box)
                .setNegativeButton("关闭", null)
                .show();

        new Thread(new Runnable() {
            @Override
            public void run() {
                final String appXml = BackupStore.readLatest(
                        ToolsActivity.this, BackupStore.T_APP);
                final List<String> fz = parseBlock(appXml, "frozen");
                final List<String> rm = parseBlock(appXml, "uninstalled");
                final String permXml = BackupStore.readLatest(
                        ToolsActivity.this, BackupStore.T_PERM);
                final List<List<String>> perms = new ArrayList<List<String>>();
                for (String s : PERM_SECTIONS) {
                    perms.add(parseBlock(permXml, s));
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        appDesc.setText(describeApp(fz, rm));
                        permDesc.setText(describePerm(perms));
                    }
                });
            }
        }, "tools-restore-info").start();
    }

    private TextView sectionHeader(String name) {
        TextView t = new TextView(this);
        t.setText(name);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(getResources().getColor(R.color.text_primary));
        return t;
    }

    private LinearLayout buttonRow(String leftText, final Runnable leftAction,
                                   String rightText, final Runnable rightAction) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(dialogButton(leftText, leftAction), rowLp(0));
        row.addView(dialogButton(rightText, rightAction), rowLp(10));
        return row;
    }

    private TextView dialogButton(String text, final Runnable action) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(getResources().getColor(R.color.neon));
        b.setBackgroundResource(R.drawable.chip_bg);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(10), dp(10), dp(10), dp(10));
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        return b;
    }

    private LinearLayout.LayoutParams rowLp(int leftMargin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.leftMargin = dp(leftMargin);
        return p;
    }

    private LinearLayout.LayoutParams lp(int topMargin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(topMargin);
        return p;
    }

    private String describeApp(List<String> fz, List<String> rm) {
        if (fz.isEmpty() && rm.isEmpty()) {
            return "默认目录里没有备份";
        }
        StringBuilder sb = new StringBuilder();
        if (rm.size() > 0) {
            sb.append(rm.size()).append(" 个恢复成已卸载");
        }
        if (fz.size() > 0) {
            if (sb.length() > 0) {
                sb.append("、");
            }
            sb.append(fz.size()).append(" 个恢复成已冰冻");
        }
        return sb.toString();
    }

    private String describePerm(List<List<String>> perms) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < PERM_SECTIONS.length; i++) {
            int n = perms.get(i).size();
            if (i > 0) {
                sb.append("、");
            }
            sb.append(PERM_NAMES[i]).append(" ").append(n);
        }
        if (perms.get(0).isEmpty() && perms.get(1).isEmpty() && perms.get(2).isEmpty()) {
            return "默认目录里没有备份";
        }
        sb.append(" 恢复成已禁用");
        return sb.toString();
    }

    /** 一键还原卸载冰冻：复用恢复模块的语义（全部卸载 / 全部冰冻）。 */
    private void restoreApp() {
        final String appXml = BackupStore.readLatest(
                ToolsActivity.this, BackupStore.T_APP);
        final List<String> fz = parseBlock(appXml, "frozen");
        final List<String> rm = parseBlock(appXml, "uninstalled");
        if (fz.isEmpty() && rm.isEmpty()) {
            Toast.makeText(this, "默认目录里没有卸载冰冻的备份", Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder msg = new StringBuilder();
        if (rm.size() > 0) {
            msg.append("把 ").append(rm.size()).append(" 个恢复成已卸载");
        }
        if (fz.size() > 0) {
            if (msg.length() > 0) {
                msg.append("、");
            }
            msg.append("把 ").append(fz.size()).append(" 个恢复成已冰冻");
        }
        msg.append("，共 ").append(rm.size() + fz.size()).append(" 项。是否开始？");
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("一键还原 · 卸载冰冻")
                .setMessage(msg.toString())
                .setNegativeButton("取消", null)
                .setPositiveButton("开始还原", null);
        final AlertDialog dialog = b.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        if (hasRoot()) {
                            runRestoreApp(rm, fz);
                        } else {
                            Toast.makeText(ToolsActivity.this,
                                    "没有 root 权限，无法还原", Toast.LENGTH_LONG).show();
                        }
                    }
                });
    }

    private void runRestoreApp(final List<String> rm, final List<String> fz) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                int done = 0;
                for (String p : rm) {
                    Shell.su("pm uninstall --user 0 " + p);
                    done++;
                }
                for (String p : fz) {
                    Shell.su("pm disable-user --user 0 " + p);
                    done++;
                }
                final int finished = done;
                final int total = rm.size() + fz.size();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(ToolsActivity.this,
                                "卸载冰冻还原完成：" + finished + "/" + total,
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }, "restore-app").start();
    }

    /** 一键还原权限：把三份权限禁用列表全部设为已禁用。 */
    private void restorePerm() {
        final List<List<String>> perms = new ArrayList<List<String>>();
        for (String s : PERM_SECTIONS) {
            perms.add(parseBlock(BackupStore.readLatest(
                    ToolsActivity.this, BackupStore.T_PERM), s));
        }
        int total = perms.get(0).size() + perms.get(1).size() + perms.get(2).size();
        if (total == 0) {
            Toast.makeText(this, "默认目录里没有权限备份", Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder msg = new StringBuilder();
        for (int i = 0; i < PERM_SECTIONS.length; i++) {
            if (i > 0) {
                msg.append("、");
            }
            msg.append(PERM_NAMES[i]).append(" ").append(perms.get(i).size());
        }
        msg.append("，共 ").append(total).append(" 项恢复成已禁用。是否开始？");
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("一键还原 · 权限管理")
                .setMessage(msg.toString())
                .setNegativeButton("取消", null)
                .setPositiveButton("开始还原", null);
        final AlertDialog dialog = b.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        if (hasRoot()) {
                            runRestorePerm(perms);
                        } else {
                            Toast.makeText(ToolsActivity.this,
                                    "没有 root 权限，无法还原", Toast.LENGTH_LONG).show();
                        }
                    }
                });
    }

    private void runRestorePerm(final List<List<String>> perms) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                int done = 0;
                int total = 0;
                for (int i = 0; i < PERM_SECTIONS.length; i++) {
                    for (String p : perms.get(i)) {
                        Shell.su("cmd appops set " + p + " " + PERM_OPS[i] + " ignore");
                        done++;
                        total++;
                    }
                }
                final int finished = done;
                final int count = total;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(ToolsActivity.this,
                                "权限还原完成：" + finished + "/" + count,
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }, "restore-perm").start();
    }

    private boolean hasRoot() {
        Shell.Result r = Shell.su("id");
        return r != null && r.out != null && r.out.contains("uid=0");
    }

    private static List<String> parseBlock(String source, String section) {
        List<String> out = new ArrayList<String>();
        if (source == null) {
            return out;
        }
        String tag = "frozen".equals(section) ? "(?:frozen|asleep)" : section;
        Pattern block = Pattern.compile(
                "<" + tag + "(?:\\s[^>]*)?>(.*?)</" + tag + "\\s*>",
                Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
        Matcher b = block.matcher(source);
        while (b.find()) {
            Matcher m = P_XML_PKG.matcher(b.group(1));
            while (m.find()) {
                String p = m.group(1).trim();
                if (p.length() > 0 && !out.contains(p)) {
                    out.add(p);
                }
            }
        }
        return out;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
