package com.hcode91.pocketrelic;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import java.io.*;

/**
 * Saves a converted game's installed APK as a file, so it can be kept as a backup or installed on
 * another phone without PocketRelic. Android lets any app read another app's installed APK, so no
 * Shizuku is needed. The copy is signed with this phone's own key (see GameSigner), like the
 * installed game.
 */
final class ApkExport {
    private ApkExport() {}

    /** Asks where to save, suggesting "<game>-<version>.apk"; the caller passes the result to {@link #write}. */
    static void choose(Activity activity, String pkg, String label, int request) {
        String version = null;
        try {
            PackageInfo info = activity.getPackageManager().getPackageInfo(pkg, 0);
            version = info.versionName;
        } catch (PackageManager.NameNotFoundException ignored) {}
        String base = (label == null ? pkg : label).replaceAll("[^A-Za-z0-9]+", "-").replaceAll("^-|-$", "");
        if (base.isEmpty()) base = pkg;
        String name = base + (version == null || version.isEmpty() ? "" : "-" + version.replaceAll("[^A-Za-z0-9.]+", "")) + ".apk";
        activity.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/vnd.android.package-archive").putExtra(Intent.EXTRA_TITLE, name), request);
    }

    /** Copies the installed APK into the chosen document off the UI thread, then says how it went. */
    static void write(Activity activity, String pkg, Uri target) {
        new Thread(() -> {
            String error = null; long size = 0; boolean splits = false;
            try {
                ApplicationInfo info = activity.getPackageManager().getApplicationInfo(pkg, 0);
                splits = info.splitSourceDirs != null && info.splitSourceDirs.length > 0;
                try (InputStream in = new FileInputStream(info.sourceDir);
                     OutputStream out = activity.getContentResolver().openOutputStream(target, "wt")) {
                    if (out == null) throw new FileNotFoundException("cannot write the chosen file");
                    byte[] buffer = new byte[1 << 16];
                    for (int n; (n = in.read(buffer)) != -1; size += n) out.write(buffer, 0, n);
                }
            } catch (PackageManager.NameNotFoundException e) {
                error = "The game is no longer installed.";
            } catch (SecurityException | IOException | IllegalArgumentException | IllegalStateException e) {
                error = e.getMessage();
            }
            final String failure = error; final long bytes = size; final boolean split = splits;
            activity.runOnUiThread(() -> {
                if (activity.isFinishing()) return;
                if (failure == null) new AlertDialog.Builder(activity).setTitle("APK exported")
                        .setMessage("Saved " + (bytes / (1024 * 1024) + 1) + " MB. It installs like any APK, without PocketRelic, "
                                + "on this phone or another one.\n\n"
                                + (split ? "This game was installed in several parts; only the main part was saved, so it may not install on its own.\n\n" : "")
                                + "If the game uses an .obb data file, copy that separately. "
                                + "The APK contains the game, so keep it for your own devices.")
                        .setPositiveButton("OK", null).show();
                else {
                    try { android.provider.DocumentsContract.deleteDocument(activity.getContentResolver(), target); } catch (Exception ignored) {}
                    new AlertDialog.Builder(activity).setTitle("Export failed").setMessage(failure).setPositiveButton("OK", null).show();
                }
            });
        }, "export-apk").start();
    }
}
