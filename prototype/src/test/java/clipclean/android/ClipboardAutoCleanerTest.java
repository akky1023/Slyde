package clipclean.android;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.PersistableBundle;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class ClipboardAutoCleanerTest {
    @Test public void automaticCleaningIsOptInAndPersists() {
        Context context = RuntimeEnvironment.getApplication();
        LocalSettings settings = new LocalSettings(context);
        assertFalse(settings.automaticallyCleanClipboard());
        settings.setAutomaticallyCleanClipboard(true);
        assertTrue(new LocalSettings(context).automaticallyCleanClipboard());
    }

    @Test public void automaticCleaningSkipsSensitiveAndPreviouslyCleanedClips() {
        Context context = RuntimeEnvironment.getApplication();
        ClipboardManager clipboard = context.getSystemService(ClipboardManager.class);
        for (String flag : new String[]{ClipDescription.EXTRA_IS_SENSITIVE, "net.neomenia.clipclean.CLEANED"}) {
            String url = "https://www.youtube.com/watch?v=example&si=tracking";
            ClipData clip = ClipData.newPlainText("URL", url);
            PersistableBundle extras = new PersistableBundle();
            extras.putBoolean(flag, true);
            clip.getDescription().setExtras(extras);
            clipboard.setPrimaryClip(clip);

            AtomicBoolean finished = new AtomicBoolean();
            ClipboardActions.cleanAutomatically(context, clipboard, clipboard.getPrimaryClip(),
                    new LocalSettings(context), () -> true,
                    () -> finished.set(true));

            assertTrue(finished.get());
            assertEquals(url, clipboard.getPrimaryClip().getItemAt(0).getText());
        }
    }

    @Test public void staleResultCannotReplaceDifferentOrSensitiveText() {
        String copied = "https://www.youtube.com/watch?v=example&si=tracking";
        ClipData clip = ClipData.newPlainText("URL", copied);
        long timestamp = clip.getDescription().getTimestamp();
        assertTrue(ClipboardActions.sameClipboardText(clip, timestamp, copied));
        assertFalse(ClipboardActions.sameClipboardText(clip, timestamp + 1, copied));
        assertFalse(ClipboardActions.sameClipboardText(clip, timestamp, "https://example.com/"));

        PersistableBundle extras = new PersistableBundle();
        extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
        clip.getDescription().setExtras(extras);
        assertFalse(ClipboardActions.sameClipboardText(clip, timestamp, copied));
    }
}
