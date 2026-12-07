package io.github.hcode91.pocketouya.bridge;

import android.content.Context;
import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * Called by Unity's Java WWW class (com.unity3d.player.WWW.run, rewritten by PocketRelic's
 * loot.lootnetworking-offline rule) before every web request. A request to lootnetworking.com is
 * answered by LootServer: the XML answer is written to a file in the game's cache and the request
 * is pointed at that file, which WWW already knows how to read. Every other URL is left alone.
 * The player profile is kept in the game's own files folder, so PocketRelic's save backup
 * includes it.
 */
public final class LootNetworking {
    private static final String TAG = "PocketRelicLoot";
    private static final String PROFILE = "pocketrelic-lootnetworking.properties";
    private static LootServer server;
    private static int counter;

    private LootNetworking() {}

    /** The URL WWW should fetch instead of {@code url}: a local file for lootnetworking.com. */
    public static String wwwUrl(String url, byte[] post) {
        String service = LootServer.service(url);
        if (service == null) return url;
        try {
            Context context = application();
            if (context == null) return url;
            String xml;
            int n;
            synchronized (LootNetworking.class) {
                if (server == null) server = new LootServer(load(context));
                xml = server.handle(service, LootServer.form(post));
                if (server.changed()) save(context, server.profile());
                n = counter++ % 32;
            }
            File dir = new File(context.getCacheDir(), "pocketrelic-loot");
            if (!dir.isDirectory() && !dir.mkdirs()) return url;
            File out = new File(dir, "answer" + n + ".xml");
            try (OutputStream o = new FileOutputStream(out)) { o.write(xml.getBytes(StandardCharsets.UTF_8)); }
            Log.i(TAG, "lootnetworking.com/" + service + " answered on the phone");
            return "file://" + out.getAbsolutePath();
        } catch (Throwable error) {
            Log.w(TAG, "lootnetworking.com/" + service + " could not be answered: " + error);
            return url;
        }
    }

    private static Context application() {
        try {
            return (Context) Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
        } catch (Throwable e) {
            return null;
        }
    }

    private static LootServer.Profile load(Context context) {
        File file = new File(context.getFilesDir(), PROFILE);
        Properties p = new Properties();
        if (file.isFile()) {
            try (InputStream in = new FileInputStream(file)) { p.load(in); } catch (Throwable e) { Log.w(TAG, "profile unreadable: " + e); }
        }
        return LootServer.Profile.load(p);
    }

    private static void save(Context context, LootServer.Profile profile) {
        File file = new File(context.getFilesDir(), PROFILE), temp = new File(context.getFilesDir(), PROFILE + ".tmp");
        try (OutputStream out = new FileOutputStream(temp)) {
            profile.save().store(out, "PocketRelic: Forsaken Planet offline profile");
        } catch (Throwable e) {
            Log.w(TAG, "profile not saved: " + e);
            return;
        }
        if (!temp.renameTo(file)) Log.w(TAG, "profile not saved: rename failed");
    }
}
