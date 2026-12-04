package net.neomenia.glideprototype;

import android.content.Context;
import android.content.SharedPreferences;

/** Preserve the original preference file across the settings-only migration. */
final class InputPreferences {
    static final String KEY_RESET_SHIFT_ON_EDITOR_CHANGE = "resetShiftOnEditorChange";
    static final boolean DEFAULT_RESET_SHIFT_ON_EDITOR_CHANGE = true;
    static final String KEY_RESET_INPUT_MODE_ON_APP_CHANGE = "resetInputModeOnAppChange";
    static final boolean DEFAULT_RESET_INPUT_MODE_ON_APP_CHANGE = true;

    static SharedPreferences get(Context context){return context.getSharedPreferences("PracticeActivity",Context.MODE_PRIVATE);}
    static boolean halfWidthParentheses(SharedPreferences preferences){
        return preferences.getBoolean("halfWidthParentheses",preferences.getBoolean("openParenStyle",false)||preferences.getBoolean("closeParenStyle",false));
    }

    static boolean isResetShiftOnEditorChangeEnabled(SharedPreferences preferences) {
        return preferences.getBoolean(KEY_RESET_SHIFT_ON_EDITOR_CHANGE, DEFAULT_RESET_SHIFT_ON_EDITOR_CHANGE);
    }

    static boolean isResetInputModeOnAppChangeEnabled(SharedPreferences preferences) {
        return preferences.getBoolean(KEY_RESET_INPUT_MODE_ON_APP_CHANGE, DEFAULT_RESET_INPUT_MODE_ON_APP_CHANGE);
    }
}
