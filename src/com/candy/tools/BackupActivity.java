package com.candy.tools;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 备份：导出全部冰冻与卸载记录。 */
public class BackupActivity extends Activity {

    private static final int REQ_SAVE = 2001;
    private static final int REQ_DIR = 2002;
    private static final Pattern P_PKG = Pattern.compile("package:(\\S+)");

    private final Set<String> installed = new HashSet<String>();
    private final Set<String> frozen = new HashSet<String>();
    private final Set<String> uninstalled = new HashSet<String>();
    private String pendingXml = "";
    private boolean pendingExport;

    private TextView frozenCount;
    private TextView uninstalledCount;
    private TextView oneKey;
    private TextView saveBtn;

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
        root.setPadding(pad, pad, pad, 0);

        TextView title = new TextView(this);
        title.setText("备份");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(getResources().getColor(R.color.text_primary));
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("把当前的冰冻与卸载状态导出为 XML 文件");
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(getResources().getColor(R.color.text_secondary));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(8);
        root.addView(sub, sLp);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        frozenCount = card(content, GlyphView.G_SNOW, 0xFFEF4444,
                "冰冻应用", "读取中…");
        uninstalledCount = card(content, GlyphView.G_MINUS, 0xFFEF4444,
                "已卸载应用", "读取中…");

        oneKey = new TextView(this);
        oneKey.setText("一键备份");
        oneKey.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        oneKey.setTypeface(Typeface.DEFAULT_BOLD);
        oneKey.setTextColor(getResources().getColor(R.color.neon));
        oneKey.setBackgroundResource(R.drawable.chip_bg);
        oneKey.setGravity(Gravity.CENTER);
        oneKey.setPadding(dp(20), dp(14), dp(20), dp(14));
        LinearLayout.LayoutParams oLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        oLp.topMargin = dp(14);
        content.addView(oneKey, oLp);
        oneKey.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                oneKeyBackup();
            }
        });

        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        cLp.topMargin = dp(14);
        root.addView(scroll, cLp);

        saveBtn = new TextView(this);
        saveBtn.setText("选择导出位置…");
        saveBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        saveBtn.setTypeface(Typeface.DEFAULT_BOLD);
        saveBtn.setTextColor(getResources().getColor(R.color.neon));
        saveBtn.setBackgroundResource(R.drawable.btn_ghost);
        saveBtn.setGravity(Gravity.CENTER);
        saveBtn.setPadding(dp(20), dp(14), dp(20), dp(14));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.topMargin = dp(10);
        bLp.bottomMargin = dp(18);
        root.addView(saveBtn, bLp);
        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickDir();
            }
        });
        updateDirLabel();

        setContentView(root);
        load();
    }

    /** 一张统计卡：圆底图标 + 名称 + 右侧数字。 */
    private TextView card(LinearLayout parent, int glyph, int color,
                          String name, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.card_bg);
        row.setPadding(dp(14), dp(14), dp(14), dp(14));

        Badge badge = new Badge(this, glyph, color);
        row.addView(badge, new LinearLayout.LayoutParams(dp(36), dp(36)));

        TextView t = new TextView(this);
        t.setText(name);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        t.setTextColor(getResources().getColor(R.color.text_primary));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.leftMargin = dp(12);
        row.addView(t, tLp);

        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setTextColor(color);
        row.addView(v);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        parent.addView(row, lp);
        return v;
    }

    private void load() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                installed.clear();
                frozen.clear();
                uninstalled.clear();

                Set<String> installedSet = new HashSet<String>(
                        query("pm list packages --user 0"));
                installed.addAll(installedSet);
                for (String p : query("pm list packages -u --user 0")) {
                    if (!installedSet.contains(p)) {
                        uninstalled.add(p);
                    }
                }
                frozen.addAll(queryFrozen3(installedSet));
                frozen.retainAll(installedSet);

                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        frozenCount.setText(String.valueOf(frozen.size()));
                        uninstalledCount.setText(String.valueOf(uninstalled.size()));
                        if (pendingExport) {
                            pendingExport = false;
                            oneKeyBackup();
                        }
                    }
                });
            }
        }, "backup-load").start();
    }

    /**
     * 一键备份：写一份固定的到应用私有目录（恢复页自动读它），
     * 如果用户选过导出文件夹，再写一份带日期的 XML 到那里；没选过就提示选。
     */
    private void oneKeyBackup() {
        if (frozen.isEmpty() && uninstalled.isEmpty()) {
            Toast.makeText(this, "正在读取应用状态，请稍候", Toast.LENGTH_SHORT).show();
            pendingExport = true;
            return;
        }
        String xml = buildXml();
        BackupStore.writeLocal(this, BackupStore.PFX_APP, xml);
        if (BackupStore.hasExportDir(this)) {
            String exported = BackupStore.writeExportCopy(this, BackupStore.PFX_APP, xml);
            if (exported == null) {
                Toast.makeText(this, "导出文件夹写入失败，只保留了应用私有目录的备份",
                        Toast.LENGTH_LONG).show();
                return;
            }
            Toast.makeText(this, "已备份到应用私有目录，并导出到 " + BackupStore.dirLabel(this),
                    Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "已备份到应用私有目录（点下方可选择导出文件夹，"
                            + "之后每次备份会额外写一份到那里）",
                    Toast.LENGTH_LONG).show();
        }
    }

    private Set<String> query(String cmd) {
        Set<String> result = new HashSet<String>();
        Shell.Result r = Shell.su(cmd);
        Matcher m = P_PKG.matcher(r.out);
        while (m.find()) {
            result.add(m.group(1));
        }
        return result;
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

    private String buildXml() {
        List<String> fz = new ArrayList<String>(frozen);
        List<String> un = new ArrayList<String>(uninstalled);
        java.util.Collections.sort(fz);
        java.util.Collections.sort(un);

        StringBuilder sb = new StringBuilder();
        String date = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                .format(new Date());
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n");
        sb.append("<CandyToolsBackup date=\"").append(date).append("\">\n");
        sb.append("  <frozen>\n");
        for (String p : fz) {
            sb.append("    <pkg>").append(p).append("</pkg>\n");
        }
        sb.append("  </frozen>\n");
        sb.append("  <uninstalled>\n");
        for (String p : un) {
            sb.append("    <pkg>").append(p).append("</pkg>\n");
        }
        sb.append("  </uninstalled>\n");
        sb.append("</CandyToolsBackup>\n");
        return sb.toString();
    }

    /** 导出：弹系统保存框，手工选位置。 */
    private void export() {
        pendingXml = buildXml();

        String name = "CandyTools_backup_"
                + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date())
                + ".xml";
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/xml");
        intent.putExtra(Intent.EXTRA_TITLE, name);
        try {
            startActivityForResult(intent, REQ_SAVE);
        } catch (Throwable t) {
            Toast.makeText(this, "无法打开保存对话框", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_DIR) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                BackupStore.setExportDir(this, data.getData());
                updateDirLabel();
                Toast.makeText(this, "已选择导出文件夹：" + BackupStore.dirLabel(this),
                        Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (requestCode != REQ_SAVE || resultCode != RESULT_OK || data == null) {
            super.onActivityResult(requestCode, resultCode, data);
            return;
        }
        Uri uri = data.getData();
        if (uri == null) {
            return;
        }
        try {
            java.io.OutputStream os = getContentResolver().openOutputStream(uri);
            os.write(pendingXml.getBytes("UTF-8"));
            os.flush();
            os.close();
            Toast.makeText(this, "备份已保存", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "保存失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void updateDirLabel() {
        if (saveBtn == null) {
            return;
        }
        if (BackupStore.hasExportDir(this)) {
            saveBtn.setText("导出位置：" + BackupStore.dirLabel(this) + "（点击更换）");
        } else {
            saveBtn.setText("选择导出位置…");
        }
    }

    private void pickDir() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        try {
            startActivityForResult(intent, REQ_DIR);
        } catch (Throwable t) {
            Toast.makeText(this, "无法打开文件夹选择器", Toast.LENGTH_SHORT).show();
        }
    }

    /** 圆形浅底 + 描边图标。 */
    private static class Badge extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final int glyph;
        private final int color;

        Badge(Context c, int glyph, int color) {
            super(c);
            this.glyph = glyph;
            this.color = color;
        }

        @Override
        protected void onDraw(android.graphics.Canvas canvas) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float r = Math.min(getWidth(), getHeight()) / 2f;
            p.setStyle(android.graphics.Paint.Style.FILL);
            p.setColor(0x1A000000 | (color & 0x00FFFFFF));
            canvas.drawCircle(cx, cy, r, p);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
            p.setColor(color);
            p.setStrokeWidth(r * 0.13f);
            GlyphView.draw(canvas, glyph, cx, cy, r * 0.56f, p);
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
