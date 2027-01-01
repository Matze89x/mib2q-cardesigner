package io.github.wrngwrld.mmiobd;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** The last recording, kept in the app until the next one, and handed to the app it is shared with: only to that one, and only to read */
public final class Files extends ContentProvider {
    private static File folder(Context c) { return new File(c.getFilesDir(), "recordings"); }
    static File last(Context c) { File[] all = folder(c).listFiles((d, n) -> n.endsWith(".csv")); return all == null || all.length == 0 ? null : all[0]; }
    static void keep(Context c, String name, String text) throws IOException {
        File d = folder(c), part = new File(d, "part"); if (!d.isDirectory() && !d.mkdirs()) throw new IOException("no folder");
        try (FileOutputStream o = new FileOutputStream(part)) { o.write(text.getBytes(StandardCharsets.UTF_8)); }
        File[] old = d.listFiles((x, n) -> n.endsWith(".csv")); if (!part.renameTo(new File(d, name))) throw new IOException("not kept"); if (old != null) for (File f : old) if (!f.getName().equals(name) && !f.delete()) throw new IOException("old one stays");
    }
    static Intent share(Context c, File f) {
        Uri u = new Uri.Builder().scheme("content").authority(c.getPackageName() + ".files").appendPath(f.getName()).build(); Intent i = new Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM, u).putExtra(Intent.EXTRA_SUBJECT, f.getName()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(android.content.ClipData.newRawUri(f.getName(), u)); return Intent.createChooser(i, null);
    }
    /** only the one that is there; a name with a path in it finds nothing */
    private File file(Uri u) throws FileNotFoundException { Context c = getContext(); File f = c == null ? null : last(c); if (f == null || !f.getName().equals(u.getLastPathSegment())) throw new FileNotFoundException(); return f; }
    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri u) { return "text/csv"; }
    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException { if (!"r".equals(mode)) throw new FileNotFoundException(); return ParcelFileDescriptor.open(file(u), ParcelFileDescriptor.MODE_READ_ONLY); }
    @Override public Cursor query(Uri u, String[] what, String s, String[] a, String o) {
        MatrixCursor c = new MatrixCursor(new String[] { OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE }); try { File f = file(u); c.addRow(new Object[] { f.getName(), f.length() }); } catch (FileNotFoundException e) { /* an empty answer */ } return c;
    }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
