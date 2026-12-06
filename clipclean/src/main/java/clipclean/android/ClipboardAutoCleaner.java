package clipclean.android;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.inputmethodservice.InputMethodService;
import android.provider.Settings;
import android.text.TextUtils;

/** Watches for copies while the input method service is running. */
public final class ClipboardAutoCleaner implements AutoCloseable {
    private final InputMethodService service;
    private final LocalSettings settings;
    private final ClipboardManager clipboard;
    private final ComponentName component;
    private final ClipboardManager.OnPrimaryClipChangedListener listener = this::clipboardChanged;
    private volatile boolean closed;
    private boolean cleaning;
    private boolean pending;
    private long lastTimestamp = Long.MIN_VALUE;
    private int lastTextHash;

    public ClipboardAutoCleaner(InputMethodService service) {
        this.service = service;
        settings = new LocalSettings(service);
        component = new ComponentName(service, service.getClass());
        clipboard = service.getSystemService(ClipboardManager.class);
        clipboard.addPrimaryClipChangedListener(listener);
    }

    private boolean isEnabled() {
        if (closed || !settings.automaticallyCleanClipboard()) return false;
        String selected = Settings.Secure.getString(service.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        return selected != null && component.equals(ComponentName.unflattenFromString(selected));
    }

    private void clipboardChanged() {
        if (!isEnabled()) return;
        if (cleaning) {
            pending = true;
            return;
        }
        ClipData clip;
        try {
            clip = clipboard.getPrimaryClip();
        } catch (SecurityException e) {
            return;
        }
        CharSequence text = ClipboardActions.plainText(clip);
        if (text == null || ClipboardActions.isSensitive(clip) || TextUtils.indexOf(text, "://") < 0) return;
        long timestamp = clip.getDescription().getTimestamp();
        int textHash = text.toString().hashCode();
        // Android also reports changes when it classifies the existing clipboard item.
        if (timestamp == lastTimestamp && textHash == lastTextHash) return;
        lastTimestamp = timestamp;
        lastTextHash = textHash;

        cleaning = true;
        ClipboardActions.cleanAutomatically(service, clipboard, clip, settings, this::isEnabled, () -> {
            cleaning = false;
            if (pending) {
                pending = false;
                clipboardChanged();
            }
        });
    }

    @Override public void close() {
        closed = true;
        pending = false;
        clipboard.removePrimaryClipChangedListener(listener);
    }
}
