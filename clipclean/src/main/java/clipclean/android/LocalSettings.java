package clipclean.android;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;

import clipclean.bridge.mobile.Mobile;
import clipclean.bridge.mobile.Settings;

public final class LocalSettings {
    private static final String KEY = "settings";
    private static final String AUTO_CLEAN = "auto_clean_clipboard";
    private final SharedPreferences preferences;
    private final ContentResolver contentResolver;

    public LocalSettings(Context context) {
        preferences = context.getSharedPreferences("clipclean", Context.MODE_PRIVATE);
        contentResolver = context.getContentResolver();
    }

    public boolean automaticallyCleanClipboard() {
        return preferences.getBoolean(AUTO_CLEAN, false);
    }

    public void setAutomaticallyCleanClipboard(boolean enabled) {
        preferences.edit().putBoolean(AUTO_CLEAN, enabled).apply();
    }

    public Settings load() {
        String json = preferences.getString(KEY, null);
        if (json == null) return Mobile.defaults();
        try {
            return Mobile.decode(json);
        } catch (Exception e) {
            return Mobile.defaults();
        }
    }

    public boolean save(Settings settings) {
        String json = settings.encode();
        if (json.getBytes(StandardCharsets.UTF_8).length > Mobile.MaxSettingsBytes) return false;
        return preferences.edit().putString(KEY, json).commit();
    }

    public Settings readSettings(Uri uri) throws IOException {
        try (InputStream stream = contentResolver.openInputStream(uri)) {
            if (stream == null) throw new IOException("ファイルを開けません");
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = stream.read(buffer)) != -1) {
                if (data.size() + count > Mobile.MaxSettingsBytes) {
                    throw new IOException("設定ファイルが大きすぎます");
                }
                data.write(buffer, 0, count);
            }

            final String json;
            try {
                json = StandardCharsets.UTF_8.newDecoder()
                        .decode(ByteBuffer.wrap(data.toByteArray())).toString();
            } catch (CharacterCodingException e) {
                throw new IOException("設定ファイルの文字コードが正しくありません", e);
            }
            try {
                return Mobile.decode(json);
            } catch (Exception e) {
                throw new IOException(e);
            }
        }
    }

    public void writeSettings(Uri uri, Settings settings) throws IOException {
        byte[] data = settings.encode().getBytes(StandardCharsets.UTF_8);
        try (OutputStream stream = contentResolver.openOutputStream(uri, "wt")) {
            if (stream == null) throw new IOException("ファイルを開けません");
            stream.write(data);
        }
    }
}
