package clipclean.android;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import clipclean.bridge.mobile.Mobile;
import clipclean.bridge.mobile.Result;
import clipclean.bridge.mobile.Settings;

public final class ClipboardActions {
    private static final String SENSITIVE = "android.content.extra.IS_SENSITIVE";
    private static final String CLEANED = "net.neomenia.clipclean.CLEANED";
    private static final int MAX_CHARS = 256 * 1024;
    private static final ExecutorService CLEANER = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private ClipboardActions() { }

    public static void cleanFromClipboard(Context context) {
        cleanFromClipboard(context, new LocalSettings(context)::load);
    }

    static void cleanFromClipboard(Context context, Settings settings) {
        cleanFromClipboard(context, () -> settings);
    }

    private static void cleanFromClipboard(Context context, Supplier<Settings> settings) {
        ClipboardManager clipboard = context.getSystemService(ClipboardManager.class);
        ClipData source;
        try {
            source = clipboard.getPrimaryClip();
        } catch (SecurityException e) {
            report(context, "クリップボードを読み取れませんでした", false);
            return;
        }
        cleanClipboard(context, clipboard, source, settings, null, null);
    }

    static void cleanAutomatically(Context context, ClipboardManager clipboard, ClipData source, LocalSettings settings,
                                   BooleanSupplier canWrite, Runnable onFinished) {
        cleanClipboard(context, clipboard, source, settings::load, canWrite, onFinished);
    }

    private static void cleanClipboard(Context context, ClipboardManager clipboard, ClipData source,
                                       Supplier<Settings> settings,
                                       BooleanSupplier canWrite, Runnable onFinished) {
        boolean automatic = canWrite != null;
        CharSequence text = plainText(source);
        if (source == null || text == null) {
            report(context, "クリップボードにテキストがありません", automatic);
            finish(onFinished);
            return;
        }
        if (isSensitive(source)) {
            report(context, "機密としてマークされたクリップボードです", automatic);
            finish(onFinished);
            return;
        }
        if (automatic && hasFlag(source, CLEANED)) {
            finish(onFinished);
            return;
        }
        clean(context, clipboard, text, settings, source, canWrite, onFinished);
    }

    static void copySharedText(Context context, CharSequence text, Settings settings, Runnable onFinished) {
        clean(context, context.getSystemService(ClipboardManager.class), text, () -> settings, null, null, onFinished);
    }

    static CharSequence plainText(ClipData clip) {
        if (clip == null || clip.getItemCount() != 1
                || !clip.getDescription().hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN)) return null;
        ClipData.Item item = clip.getItemAt(0);
        return item.getUri() == null && item.getIntent() == null ? item.getText() : null;
    }

    static boolean isSensitive(ClipData clip) {
        return hasFlag(clip, SENSITIVE);
    }

    private static boolean hasFlag(ClipData clip, String flag) {
        if (clip == null) return false;
        PersistableBundle extras = clip.getDescription().getExtras();
        return extras != null && extras.getBoolean(flag);
    }

    static boolean sameClipboardText(ClipData latestClip, long timestamp, String input) {
        CharSequence latestText = plainText(latestClip);
        return latestText != null && latestClip.getDescription().getTimestamp() == timestamp
                && !isSensitive(latestClip) && input.contentEquals(latestText);
    }

    private static void clean(Context context, ClipboardManager clipboard, CharSequence text,
                              Supplier<Settings> settings, ClipData source, BooleanSupplier canWrite,
                              Runnable onFinished) {
        boolean automatic = canWrite != null;
        if (text == null || text.length() > MAX_CHARS) {
            report(context, "整理できるテキストがありません", automatic);
            finish(onFinished);
            return;
        }
        String input = text.toString();
        CLEANER.execute(() -> {
            if (automatic && !canWrite.getAsBoolean()) {
                MAIN.post(onFinished);
                return;
            }
            Result result = Mobile.clean(input, settings.get());
            MAIN.post(() -> {
                try {
                    if (automatic && !canWrite.getAsBoolean()) return;
                    if (!result.supported()) {
                        report(context, "整理できるURLがありません", automatic);
                        return;
                    }
                    if (source != null) {
                        if (!result.changed()) {
                            report(context, "クリップボードの内容を変更しませんでした", automatic);
                            return;
                        }
                        if (!sameClipboardText(clipboard.getPrimaryClip(), source.getDescription().getTimestamp(), input)) {
                            report(context, "クリップボードの内容が変わりました", automatic);
                            return;
                        }
                    }
                    ClipData cleaned = ClipData.newPlainText("ClipClean", result.text());
                    PersistableBundle extras = new PersistableBundle();
                    extras.putBoolean(CLEANED, true);
                    cleaned.getDescription().setExtras(extras);
                    clipboard.setPrimaryClip(cleaned);
                    if (Build.VERSION.SDK_INT < 33) report(context, "クリップボードにコピーしました", automatic);
                } catch (SecurityException e) {
                    report(context, "クリップボードを更新できませんでした", automatic);
                } finally {
                    finish(onFinished);
                }
            });
        });
    }

    private static void finish(Runnable callback) {
        if (callback != null) callback.run();
    }

    private static void report(Context context, String text, boolean automatic) {
        if (!automatic) Toast.makeText(context, text, Toast.LENGTH_SHORT).show();
    }
}
