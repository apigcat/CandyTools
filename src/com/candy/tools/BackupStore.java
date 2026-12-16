package com.candy.tools;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 备份文件的统一读写。
 * <ul>
 * <li>默认位置：应用私有目录 files/backup/。每次备份写一份带日期的固定前缀文件
 * （candy_app_20261216_214500.xml / candy_perm_20261216_214500.xml），
 * 恢复页与长按弹出的一键还原都自动读取这里面最新的一份。</li>
 * <li>导出文件夹：用户手动选一个文件夹后持久授权，每次备份额外写一份同格式备份到那里；
 * 恢复页也可以从那里读取，甚至把最新的一份设为默认备份。</li>
 * </ul>
 */
final class BackupStore {

    private static final String PREFS = "candy_backup_store";
    private static final String KEY_TREE = "tree_uri";
    private static final String DIR = "backup";

    static final String PFX_APP = "candy_app_";
    static final String PFX_PERM = "candy_perm_";

    /** XML 里的板块标签，用来区分 app 与 perm 两种备份。 */
    static final String T_APP = "frozen";
    static final String T_PERM = "clipboard";

    private BackupStore() {
    }

    // ---------- 导出文件夹 ----------

    static boolean hasExportDir(Context c) {
        String s = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_TREE, "");
        return s != null && s.length() > 0;
    }

    private static Uri treeUri(Context c) {
        if (!hasExportDir(c)) {
            return null;
        }
        return Uri.parse(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_TREE, ""));
    }

    static String dirLabel(Context c) {
        if (!hasExportDir(c)) {
            return "";
        }
        String name = null;
        try {
            Uri u = treeUri(c);
            String docId = DocumentsContract.getTreeDocumentId(u);
            int idx = docId.lastIndexOf(':');
            name = idx >= 0 ? docId.substring(idx + 1) : docId;
        } catch (Throwable ignore) {
        }
        if (name == null || name.length() == 0) {
            name = "已选文件夹";
        }
        return name;
    }

    /** 用户选了一个导出文件夹，持久授权并记下来。 */
    static void setExportDir(Activity act, Uri uri) {
        try {
            act.getContentResolver().takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (Throwable ignore) {
        }
        act.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_TREE, uri.toString()).apply();
    }

    // ---------- 文件名 ----------

    /** 带日期前缀的文件名，例如 candy_app_20261216_214500.xml。 */
    static String datedName(String prefix) {
        return prefix + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
                .format(new Date()) + ".xml";
    }

    // ---------- 写 ----------

    /** 写一份带日期的新文件到应用私有目录，返回文件名。 */
    static String writeLocal(Context c, String prefix, String xml) {
        String name = datedName(prefix);
        writeFiles(c, name, xml);
        return name;
    }

    /** 写一份同格式（也是带日期前缀）到用户选的导出文件夹；没有选文件夹时返回 null。 */
    static String writeExportCopy(Context c, String prefix, String xml) {
        if (!hasExportDir(c)) {
            return null;
        }
        String name = datedName(prefix);
        try {
            Uri doc = childUri(c, treeUri(c), name);
            writeUri(c, doc, xml);
            return name;
        } catch (Throwable ignore) {
            return null;
        }
    }

    private static void writeFiles(Context c, String name, String xml) {
        try {
            File dir = new File(c.getFilesDir(), DIR);
            if (!dir.exists()) {
                dir.mkdirs();
            }
            File f = new File(dir, name);
            FileOutputStream out = new FileOutputStream(f);
            out.write(xml.getBytes("UTF-8"));
            out.flush();
            out.close();
        } catch (Throwable ignore) {
        }
    }

    private static void writeUri(Context c, Uri uri, String xml) {
        try {
            OutputStream os = c.getContentResolver().openOutputStream(uri);
            if (os == null) {
                throw new java.io.IOException("无法写入");
            }
            os.write(xml.getBytes("UTF-8"));
            os.flush();
            os.close();
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    // ---------- 读 ----------

    /** 读应用私有目录里最新的一份该模板的备份（按修改时间倒序）。 */
    static String readLatest(Context c, String tag) {
        File dir = new File(c.getFilesDir(), DIR);
        if (!dir.exists()) {
            return null;
        }
        File[] files = dir.listFiles();
        if (files == null) {
            return null;
        }
        List<File> list = new ArrayList<File>();
        Collections.addAll(list, files);
        Collections.sort(list, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                long x = a.lastModified();
                long y = b.lastModified();
                return x < y ? 1 : (x > y ? -1 : 0);
            }
        });
        for (File f : list) {
            String name = f.getName();
            if (!name.endsWith(".xml")) {
                continue;
            }
            String s = readFiles(c, name);
            if (s == null) {
                continue;
            }
            if (tag == null || s.contains("<" + tag)) {
                return s;
            }
        }
        return null;
    }

    private static String readFiles(Context c, String name) {
        try {
            File f = new File(new File(c.getFilesDir(), DIR), name);
            if (!f.exists()) {
                return null;
            }
            FileInputStream in = new FileInputStream(f);
            String s = readStream(in);
            in.close();
            return s;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String readUri(Context c, Uri uri) {
        try {
            InputStream in = c.getContentResolver().openInputStream(uri);
            if (in == null) {
                return null;
            }
            String s = readStream(in);
            in.close();
            return s;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String readStream(InputStream in) throws java.io.IOException {
        BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) {
            sb.append(line).append('\n');
        }
        return sb.toString();
    }

    // ---------- DocumentsContract 辅助（不依赖 androidx） ----------

    private static Uri childUri(Context c, Uri tree, String name) {
        try {
            Uri existing = findChild(c, tree, name);
            if (existing != null) {
                return existing;
            }
            String docId = DocumentsContract.getTreeDocumentId(tree);
            Uri parent = DocumentsContract.buildDocumentUriUsingTree(tree, docId);
            Uri created = DocumentsContract.createDocument(
                    c.getContentResolver(), parent, "text/xml", name);
            if (created == null) {
                throw new java.io.IOException("无法创建文件");
            }
            return created;
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    private static Uri findChild(Context c, Uri tree, String name) {
        try {
            String docId = DocumentsContract.getTreeDocumentId(tree);
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId);
            Cursor cur = c.getContentResolver().query(children,
                    new String[]{
                            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME},
                    null, null, null);
            if (cur == null) {
                return null;
            }
            while (cur.moveToNext()) {
                String id = cur.getString(0);
                String dname = cur.getString(1);
                if (name.equals(dname)) {
                    cur.close();
                    return DocumentsContract.buildDocumentUriUsingTree(tree, id);
                }
            }
            cur.close();
        } catch (Throwable ignore) {
        }
        return null;
    }
}
