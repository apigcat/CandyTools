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
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 权限备份：导出剪贴板 / 唤醒锁 / 网络唤醒的禁用列表。 */
public class PermBackupActivity extends Activity {

    private static final int REQ_SAVE = 4001;
    private static final int REQ_DIR = 4002;

    private String pendingXml = "";
    private boolean pendingExport;
    private boolean loaded;

    private TextView clipCount;
    private TextView wakeCount;
    private TextView netCount;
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
        sub.setText("把当前的权限禁用列表导出为 XML 文件");
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(getResources().getColor(R.color.text_secondary));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(8);
        root.addView(sub, sLp);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        clipCount = card(content, GlyphView.G_SHIELD, 0xFFEF4444, "剪贴板权限");
        wakeCount = card(content, GlyphView.G_SNOW, 0xFFEF4444, "唤醒锁权限");
        netCount = card(content, GlyphView.G_SHIELD, 0xFFEF4444, "网络唤醒锁");

        TextView oneKey = new TextView(this);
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
    private TextView card(LinearLayout parent, int glyph, int color, String name) {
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
        v.setText("读取中…");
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
                final List<String> clip = queryDenied("READ_CLIPBOARD");
                final List<String> wake = queryDenied("WAKE_LOCK");
                final List<String> net = queryDenied("RUN_ANY_IN_BACKGROUND");
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        clipCount.setText(String.valueOf(clip.size()));
                        wakeCount.setText(String.valueOf(wake.size()));
                        netCount.setText(String.valueOf(net.size()));
                        pendingXml = buildXml(clip, wake, net);
                        loaded = true;
                        if (pendingExport) {
                            pendingExport = false;
                            export();
                        }
                    }
                });
            }
        }, "perm-load").start();
    }

    private List<String> queryDenied(String op) {
        List<String> list = new ArrayList<String>();
        Shell.Result r = Shell.su("appops query-op " + op + " ignore");
        for (String line : r.out.split("\n")) {
            String s = line.trim();
            if (s.contains(".") && !s.contains(" ")) {
                list.add(s);
            }
        }
        Collections.sort(list);
        return list;
    }

    private String buildXml(List<String> clip, List<String> wake, List<String> net) {
        StringBuilder sb = new StringBuilder();
        String date = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n");
        sb.append("<CandyToolsPermissionBackup date=\"").append(date).append("\">\n");
        sb.append("  <clipboard>\n");
        for (String p : clip) {
            sb.append("    <pkg>").append(p).append("</pkg>\n");
        }
        sb.append("  </clipboard>\n");
        sb.append("  <wakelock>\n");
        for (String p : wake) {
            sb.append("    <pkg>").append(p).append("</pkg>\n");
        }
        sb.append("  </wakelock>\n");
        sb.append("  <networkwake>\n");
        for (String p : net) {
            sb.append("    <pkg>").append(p).append("</pkg>\n");
        }
        sb.append("  </networkwake>\n");
        sb.append("</CandyToolsPermissionBackup>\n");
        return sb.toString();
    }

    /**
     * 一键备份：写一份固定的到应用私有目录（恢复页自动读它），
     * 如果用户选过导出文件夹，再写一份带日期的 XML 到那里；没选过就提示选。
     */
    private void oneKeyBackup() {
        if (!loaded || pendingXml.isEmpty()) {
            Toast.makeText(this, "正在读取权限列表，请稍候", Toast.LENGTH_SHORT).show();
            pendingExport = true;
            return;
        }
        BackupStore.writeLocal(this, BackupStore.PFX_PERM, pendingXml);
        if (BackupStore.hasExportDir(this)) {
            String exported = BackupStore.writeExportCopy(this, BackupStore.PFX_PERM, pendingXml);
            if (exported == null) {
                Toast.makeText(this, "导出文件夹写入失败，只保留了应用私有目录的备份",
                        Toast.LENGTH_LONG).show();
                return;
            }
            Toast.makeText(this, "已备份到应用私有目录，并导出到 " + BackupStore.dirLabel(this),
                    Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "已备份到应用私有目录（点下方可选择导出文件夹）",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void export() {
        if (pendingXml.isEmpty()) {
            Toast.makeText(this, "还没有读取完成", Toast.LENGTH_SHORT).show();
            return;
        }
        String name = "CandyTools_perm_"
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
