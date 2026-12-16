package com.candy.tools;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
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

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 恢复：选备份文件后，一键恢复或按板块手动恢复。 */
public class RestoreActivity extends Activity {

    private static final int REQ_OPEN = 3001;
    private static final Pattern P_XML_PKG = Pattern.compile(
            "<pkg>(.*?)</pkg>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    private TextView frozenCount;
    private TextView uninstalledCount;
    private TextView status;

    private String xml = "";
    private List<String> frozenPkgs = new ArrayList<String>();
    private List<String> removedPkgs = new ArrayList<String>();

    /** 待恢复：就是备份里的两个列表本身。 */
    private final List<String> toFreeze = new ArrayList<String>();
    /** 待恢复：就是备份里的两个列表本身。 */
    private final List<String> toInstall = new ArrayList<String>();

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
        title.setText("恢复");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(getResources().getColor(R.color.text_primary));
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("选一个备份文件，按其中的冰冻与卸载记录恢复");
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(getResources().getColor(R.color.text_secondary));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(8);
        root.addView(sub, sLp);

        LinearLayout pickRow = new LinearLayout(this);
        pickRow.setOrientation(LinearLayout.HORIZONTAL);
        pickRow.setGravity(Gravity.CENTER_VERTICAL);
        pickRow.setBackgroundResource(R.drawable.card_bg);
        pickRow.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pLp.topMargin = dp(14);
        root.addView(pickRow, pLp);

        pickRow.addView(new GlyphView(this).set(GlyphView.G_OPEN,
                getResources().getColor(R.color.neon)));
        TextView pickText = new TextView(this);
        pickText.setText("选择备份文件");
        pickText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        pickText.setTypeface(Typeface.DEFAULT_BOLD);
        pickText.setTextColor(getResources().getColor(R.color.text_primary));
        LinearLayout.LayoutParams ptLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ptLp.leftMargin = dp(12);
        pickRow.addView(pickText, ptLp);
        TextView pickArrow = new TextView(this);
        pickArrow.setText("›");
        pickArrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        pickArrow.setTextColor(getResources().getColor(R.color.text_tertiary));
        pickRow.addView(pickArrow);
        pickRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pick();
            }
        });

        frozenCount = statCard(root, GlyphView.G_SNOW, 0xFFEF4444, "冰冻的");
        uninstalledCount = statCard(root, GlyphView.G_MINUS, 0xFFEF4444, "卸载的");

        status = new TextView(this);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        status.setTextColor(getResources().getColor(R.color.text_tertiary));
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = dp(12);
        root.addView(status, stLp);

        TextView modeTitle = new TextView(this);
        modeTitle.setText("恢复方式");
        modeTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        modeTitle.setTypeface(Typeface.DEFAULT_BOLD);
        modeTitle.setTextColor(getResources().getColor(R.color.text_tertiary));
        LinearLayout.LayoutParams mTLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mTLp.topMargin = dp(16);
        root.addView(modeTitle, mTLp);

        LinearLayout modes = new LinearLayout(this);
        modes.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(modes);
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        mLp.topMargin = dp(8);
        root.addView(scroll, mLp);

        modeRow(modes, GlyphView.G_CHECK, 0xFF22C55E,
                "一键恢复", "按备份把冰冻与卸载状态一次恢复到位", new Runnable() {
                    @Override
                    public void run() {
                        confirmAll();
                    }
                });
        modeRow(modes, GlyphView.G_SAVE, 0xFF22C55E,
                "手动恢复", "分别进入冰冻的 / 卸载的列表，勾选后执行", new Runnable() {
                    @Override
                    public void run() {
                        confirmManual();
                    }
                });

        setContentView(root);
        setCounts(0, 0);
        status.setText("还没有选择文件");

        // 自动读取默认位置（应用私有目录）里的最新备份。
        new Thread(new Runnable() {
            @Override
            public void run() {
                String latest = BackupStore.readLatest(RestoreActivity.this,
                        BackupStore.T_APP);
                final String content = latest;
                if (content == null || content.length() == 0) {
                    return;
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        status.setText("已读取默认备份");
                        parse(content);
                    }
                });
            }
        }, "restore-auto").start();
    }

    private TextView statCard(LinearLayout root, int glyph, int color, String name) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.card_bg);
        row.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        root.addView(row, lp);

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
        v.setText("—");
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setTextColor(color);
        row.addView(v);
        return v;
    }

    private void modeRow(LinearLayout parent, int glyph, int color, String name,
                         String desc, final Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.btn_green);
        row.setPadding(dp(14), dp(14), dp(14), dp(14));

        Badge badge = new Badge(this, glyph, color);
        row.addView(badge, new LinearLayout.LayoutParams(dp(34), dp(34)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(name);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(getResources().getColor(R.color.text_primary));
        texts.addView(t);
        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        d.setTextColor(getResources().getColor(R.color.text_secondary));
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = dp(2);
        texts.addView(d, dLp);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.leftMargin = dp(12);
        row.addView(texts, tLp);

        TextView arrow = new TextView(this);
        arrow.setText("›");
        arrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        arrow.setTextColor(getResources().getColor(R.color.text_tertiary));
        row.addView(arrow);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        parent.addView(row, lp);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
    }

    private void setCounts(int frozen, int removed) {
        frozenCount.setText(String.valueOf(frozen));
        uninstalledCount.setText(String.valueOf(removed));
    }

    private void pick() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQ_OPEN);
        } catch (Throwable t) {
            Toast.makeText(this, "无法打开文件选择器", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != REQ_OPEN || resultCode != RESULT_OK || data == null) {
            super.onActivityResult(requestCode, resultCode, data);
            return;
        }
        Uri uri = data.getData();
        if (uri == null) {
            return;
        }
        try {
            InputStream is = getContentResolver().openInputStream(uri);
            BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            br.close();
            parse(sb.toString());
        } catch (Throwable t) {
            Toast.makeText(this, "读取失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    /**
     * 解析文件。备份里的两个列表就是「目标状态」：卸载列表里的包全部要处于已卸载，
     * 冰冻列表里的包全部要处于真冰冻，不做差集、不跳过任何一项。
     */
    private void parse(final String content) {
        xml = content;
        status.setText("正在读取备份…");

        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<String> fz = parseBlock(xml, "frozen");
                final List<String> rm = parseBlock(xml, "uninstalled");

                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        frozenPkgs = fz;
                        removedPkgs = rm;
                        toFreeze.clear();
                        toFreeze.addAll(frozenPkgs);
                        toInstall.clear();
                        toInstall.addAll(removedPkgs);
                        if (frozenPkgs.isEmpty() && removedPkgs.isEmpty()) {
                            setCounts(0, 0);
                            status.setText("文件里没有条目");
                            Toast.makeText(RestoreActivity.this, "文件里没有条目",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        setCounts(frozenPkgs.size(), removedPkgs.size());
                        status.setText("备份内 冰冻 " + frozenPkgs.size()
                                + " · 卸载 " + removedPkgs.size()
                                + "；恢复会把它们统一变成已冰冻 / 已卸载");
                    }
                });
            }
        }, "restore-parse").start();
    }

    /** 一键恢复：把备份里的两个列表全部设成对应的状态。 */
    private void confirmAll() {
        if (xml.length() == 0) {
            Toast.makeText(this, "请先选择备份文件", Toast.LENGTH_SHORT).show();
            return;
        }
        if (removedPkgs.isEmpty() && frozenPkgs.isEmpty()) {
            Toast.makeText(this, "备份里没有条目", Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder msg = new StringBuilder("将把 ");
        boolean first = true;
        if (removedPkgs.size() > 0) {
            msg.append(removedPkgs.size()).append(" 个应用恢复成已卸载");
            first = false;
        }
        if (frozenPkgs.size() > 0) {
            if (!first) {
                msg.append("、");
            }
            msg.append(frozenPkgs.size()).append(" 个应用恢复成已冰冻");
        }
        msg.append("。是否开始？");
        new AlertDialog.Builder(this)
                .setTitle("一键恢复")
                .setMessage(msg.toString())
                .setNegativeButton("取消", null)
                .setPositiveButton("开始恢复", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        runLists(new ArrayList<String>(removedPkgs),
                                new ArrayList<String>(frozenPkgs));
                    }
                })
                .show();
    }

    /** 执行恢复：卸载列表全部卸掉，冰冻列表全部冻上，不看当前是什么状态。 */
    private void runLists(final List<String> uninstall, final List<String> freeze) {
        status.setText("恢复中…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                int done = 0;
                final int total = uninstall.size() + freeze.size();
                for (String p : uninstall) {
                    Shell.su("pm uninstall --user 0 " + p);
                    done++;
                }
                for (String p : freeze) {
                    Shell.su("pm disable-user --user 0 " + p);
                    done++;
                }
                final int finished = done;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        status.setText("恢复完成：" + finished + "/" + total);
                        Toast.makeText(RestoreActivity.this,
                                "恢复完成：" + finished + "/" + total,
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }, "restore-run").start();
    }

    /** 手动恢复：两个板块各进一个列表。 */
    private void confirmManual() {
        if (xml.length() == 0) {
            Toast.makeText(this, "请先选择备份文件", Toast.LENGTH_SHORT).show();
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(12), dp(16), dp(4));

        listBtn(box, GlyphView.G_MINUS, 0xFFEF4444, "卸载的", removedPkgs.size(), new Runnable() {
            @Override
            public void run() {
                openList(false);
            }
        });
        listBtn(box, GlyphView.G_SNOW, 0xFFEF4444, "冰冻的", frozenPkgs.size(), new Runnable() {
            @Override
            public void run() {
                openList(true);
            }
        });

        new AlertDialog.Builder(this)
                .setTitle("手动恢复")
                .setView(box)
                .setNegativeButton("取消", null)
                .show();
    }

    private void listBtn(LinearLayout parent, int glyph, int color, String name,
                         int count, final Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.card_bg);
        row.setPadding(dp(14), dp(14), dp(14), dp(14));

        Badge badge = new Badge(this, glyph, color);
        row.addView(badge, new LinearLayout.LayoutParams(dp(34), dp(34)));

        TextView t = new TextView(this);
        t.setText(name);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(getResources().getColor(R.color.text_primary));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.leftMargin = dp(12);
        row.addView(t, tLp);

        TextView v = new TextView(this);
        v.setText(String.valueOf(count));
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setTextColor(color);
        row.addView(v);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        parent.addView(row, lp);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
    }

    /** 打开手动恢复列表：展示备份里的全部条目，由用户自己勾选要恢复的。 */
    private void openList(final boolean frozenSide) {
        final List<String> all = frozenSide ? frozenPkgs : removedPkgs;
        if (all.isEmpty()) {
            Toast.makeText(this, frozenSide ? "备份里没有冰冻应用" : "备份里没有卸载应用",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        final Intent intent = new Intent(this, AppOpsListActivity.class);
        intent.putExtra(AppOpsListActivity.EXTRA_MODE, frozenSide
                ? AppOpsListActivity.MODE_FREEZE : AppOpsListActivity.MODE_UNINSTALL);
        intent.putExtra(AppOpsListActivity.EXTRA_LOCKED, true);
        intent.putExtra(AppOpsListActivity.EXTRA_POOL, join(all));
        startActivity(intent);
    }

    private static String join(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (String p : list) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(p);
        }
        return sb.toString();
    }

    /** 解析备份 XML 里的某个块；frozen 同时兼容旧的 asleep 标签。 */
    private static List<String> parseBlock(String source, String section) {
        List<String> out = new ArrayList<String>();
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
