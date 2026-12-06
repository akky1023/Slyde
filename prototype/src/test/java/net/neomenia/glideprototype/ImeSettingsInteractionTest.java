package net.neomenia.glideprototype;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Looper;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class ImeSettingsInteractionTest {
    private final List<String> events=new ArrayList<>();
    private GlideKeyboardView keyboard(){
        Context context=RuntimeEnvironment.getApplication();
        GlideKeyboardView keyboard=new GlideKeyboardView(context,new GlideKeyboardView.Listener(){
            public void text(String raw,boolean japanese){events.add("text:"+raw);}
            public void action(String action){events.add(action);}
            public void preview(String route,String result){}
        });
        FrameLayout parent=new FrameLayout(context);parent.addView(keyboard);
        parent.measure(View.MeasureSpec.makeMeasureSpec(400,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(240,View.MeasureSpec.EXACTLY));
        parent.layout(0,0,400,240);return keyboard;
    }
    private void touch(GlideKeyboardView keyboard,int action,float x,float y){
        MotionEvent event=MotionEvent.obtain(0,android.os.SystemClock.uptimeMillis(),action,x,y,0);
        keyboard.onTouchEvent(event);event.recycle();
    }
    private void hold(){shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ViewConfiguration.getLongPressTimeout()+1));}
    @Test public void shortTapRequestsAlphabetAndLongPressOpensSettingsOnlyOnce(){
        GlideKeyboardView keyboard=keyboard();
        touch(keyboard,MotionEvent.ACTION_DOWN,30,30);touch(keyboard,MotionEvent.ACTION_UP,30,30);hold();
        assertEquals(List.of("alphabet"),events);events.clear();
        touch(keyboard,MotionEvent.ACTION_DOWN,30,30);hold();assertEquals(List.of("settings"),events);
        hold();touch(keyboard,MotionEvent.ACTION_UP,30,30);assertEquals(List.of("settings"),events);
    }
    @Test public void draggingOrCancellingSettingsDoesNotOpenOrType(){
        GlideKeyboardView keyboard=keyboard();
        touch(keyboard,MotionEvent.ACTION_DOWN,30,30);touch(keyboard,MotionEvent.ACTION_MOVE,200,30);hold();
        touch(keyboard,MotionEvent.ACTION_UP,200,30);assertTrue(events.isEmpty());
        touch(keyboard,MotionEvent.ACTION_DOWN,30,30);touch(keyboard,MotionEvent.ACTION_CANCEL,30,30);hold();
        assertTrue(events.isEmpty());
    }
    @Test public void numberLayoutOffersSettingsAndLatinShiftStillWorks(){
        GlideKeyboardView keyboard=keyboard();keyboard.showNumbers();
        touch(keyboard,MotionEvent.ACTION_DOWN,30,30);hold();touch(keyboard,MotionEvent.ACTION_UP,30,30);
        assertEquals(List.of("settings"),events);events.clear();keyboard.resetMode(true);
        touch(keyboard,MotionEvent.ACTION_DOWN,30,30);hold();touch(keyboard,MotionEvent.ACTION_UP,30,30);
        assertTrue(events.isEmpty());
        touch(keyboard,MotionEvent.ACTION_DOWN,100,30);touch(keyboard,MotionEvent.ACTION_UP,100,30);
        assertEquals(List.of("text:A"),events);
    }
    @Test public void modeToggleUsesBothFormerBottomSidebarRows(){
        GlideKeyboardView keyboard=keyboard();
        // Both halves of the enlarged button switch modes, rather than requesting alphabet conversion.
        touch(keyboard,MotionEvent.ACTION_DOWN,30,125);touch(keyboard,MotionEvent.ACTION_UP,30,125);
        assertFalse(keyboard.isJapanese());assertEquals(List.of("commit"),events);events.clear();
        touch(keyboard,MotionEvent.ACTION_DOWN,30,235);touch(keyboard,MotionEvent.ACTION_UP,30,235);
        assertTrue(keyboard.isJapanese());assertEquals(List.of("commit"),events);events.clear();
        keyboard.showNumbers();
        touch(keyboard,MotionEvent.ACTION_DOWN,30,150);touch(keyboard,MotionEvent.ACTION_UP,30,150);
        assertTrue(keyboard.isJapanese());assertEquals(List.of("commit"),events);
    }
    private <T> T find(View view,Class<T> type){
        if(type.isInstance(view))return type.cast(view);
        if(view instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){
            T found=find(group.getChildAt(i),type);if(found!=null)return found;
        }
        return null;
    }
    private View described(View root,String description){
        if(description.contentEquals(root.getContentDescription()==null?"":root.getContentDescription()))return root;
        if(root instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){View found=described(group.getChildAt(i),description);if(found!=null)return found;}
        return null;
    }
    private void layout(View root){
        root.measure(View.MeasureSpec.makeMeasureSpec(400,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(600,View.MeasureSpec.AT_MOST));
        root.layout(0,0,root.getMeasuredWidth(),root.getMeasuredHeight());
    }
    @Test public void fieldChangesResetShiftOnlyWhenEnabledAndKeepRememberedMode() {
        SharedPreferences prefs = rememberLatinMode();
        prefs.edit().putBoolean(InputPreferences.KEY_RESET_INPUT_MODE_ON_APP_CHANGE, false).apply();
        var controller = Robolectric.buildService(GlideInputMethodService.class).create();
        GlideInputMethodService service = controller.get();
        try {
            EditorInfo first = textEditor("first.app", 1);
            View root = service.onCreateInputView();
            startInput(service, first, false);
            layout(root);
            GlideKeyboardView keyboard = find(root, GlideKeyboardView.class);

            tapShift(keyboard);
            assertTrue(keyboard.visualState().upper());
            assertFalse(keyboard.visualState().caps());
            startInput(service, textEditor("first.app", 1), true);
            assertTrue(keyboard.visualState().upper());
            service.onFinishInputView(false);
            service.onStartInputView(first, false);
            assertTrue(keyboard.visualState().upper());

            EditorInfo second = textEditor("first.app", 2);
            startInput(service, second, false);
            assertFalse(keyboard.visualState().upper());
            assertFalse(keyboard.isJapanese());
            assertFalse(prefs.getBoolean("savedJapaneseInputMode", true));

            tapShift(keyboard);
            tapShift(keyboard);
            assertTrue(keyboard.visualState().caps());
            service.onFinishInputView(true);
            startInput(service, textEditor("second.app", 2), false);
            assertTrue(keyboard.visualState().caps());
            assertFalse(keyboard.isJapanese());

            prefs.edit().putBoolean(InputPreferences.KEY_RESET_SHIFT_ON_EDITOR_CHANGE, false).apply();
            startInput(service, textEditor("second.app", 3), false);
            assertTrue(keyboard.visualState().caps());
            assertFalse(keyboard.isJapanese());
            assertFalse(prefs.getBoolean("savedJapaneseInputMode", true));
        } finally {
            controller.destroy();
        }
    }

    @Test public void appChangesResetRememberedModeAndShiftEvenWithFieldResetDisabled() {
        SharedPreferences prefs = rememberLatinMode();
        prefs.edit().putBoolean(InputPreferences.KEY_RESET_SHIFT_ON_EDITOR_CHANGE, false).apply();
        var controller = Robolectric.buildService(GlideInputMethodService.class).create();
        GlideInputMethodService service = controller.get();
        try {
            View root = service.onCreateInputView();
            startInput(service, textEditor("first.app", 1), false);
            layout(root);
            GlideKeyboardView keyboard = find(root, GlideKeyboardView.class);
            assertFalse(keyboard.isJapanese());
            tapShift(keyboard);
            tapShift(keyboard);
            assertTrue(keyboard.visualState().caps());

            startInput(service, textEditor("second.app", 1), false);
            assertTrue(keyboard.isJapanese());
            assertFalse(keyboard.visualState().upper());
            assertFalse(keyboard.visualState().caps());
            assertTrue(prefs.getBoolean("savedJapaneseInputMode", false));

            touch(keyboard, MotionEvent.ACTION_DOWN, 20, keyboard.getHeight() - 10);
            touch(keyboard, MotionEvent.ACTION_UP, 20, keyboard.getHeight() - 10);
            tapShift(keyboard);
            assertTrue(keyboard.visualState().upper());
            assertFalse(prefs.getBoolean("savedJapaneseInputMode", true));
            EditorInfo email = textEditor("third.app", 1);
            email.inputType |= InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;
            startInput(service, email, true);
            assertFalse(keyboard.isJapanese());
            assertFalse(keyboard.visualState().upper());
            assertTrue(prefs.getBoolean("savedJapaneseInputMode", false));
        } finally {
            controller.destroy();
        }
    }

    @Test public void hidingForThreeMinutesResetsRememberedModeAndShift() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = rememberLatinMode();
        prefs.edit().putBoolean("resetInputModeAfterThreeMinutes", true).apply();
        EditorInfo info = textEditor("first.app", 1);
        BaseInputConnection input = new BaseInputConnection(new View(context), true);
        KeyboardSession session = new KeyboardSession(context, null, null);
        try {
            session.start(input, info);
            View root = session.view();
            layout(root);
            GlideKeyboardView keyboard = find(root, GlideKeyboardView.class);
            assertFalse(keyboard.isJapanese());
            tapShift(keyboard);

            session.finish();
            prefs.edit().putLong("inputModeHiddenAt", System.currentTimeMillis() - 120_000).apply();
            session.start(input, info);
            assertFalse(keyboard.isJapanese());
            assertTrue(keyboard.visualState().upper());
            assertFalse(keyboard.visualState().caps());

            tapShift(keyboard);
            assertTrue(keyboard.visualState().caps());
            session.finish();
            prefs.edit().putLong("inputModeHiddenAt", System.currentTimeMillis() - 180_000).apply();
            session.start(input, info);
            assertTrue(keyboard.isJapanese());
            assertFalse(keyboard.visualState().upper());
            assertFalse(keyboard.visualState().caps());
        } finally {
            session.destroy();
        }
    }

    private static SharedPreferences rememberLatinMode() {
        SharedPreferences prefs = InputPreferences.get(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putBoolean("zenzEnabled", false).putBoolean("rememberInputMode", true)
                .putBoolean("savedJapaneseInputMode", false).apply();
        return prefs;
    }

    private static void startInput(GlideInputMethodService service, EditorInfo info, boolean restarting) {
        service.onStartInput(info, restarting);
        service.onStartInputView(info, restarting);
    }

    private static EditorInfo textEditor(String packageName, int fieldId) {
        EditorInfo info = new EditorInfo();
        info.packageName = packageName;
        info.fieldId = fieldId;
        info.inputType = InputType.TYPE_CLASS_TEXT;
        return info;
    }
    private void tapShift(GlideKeyboardView keyboard){
        touch(keyboard,MotionEvent.ACTION_DOWN,20,20);
        touch(keyboard,MotionEvent.ACTION_UP,20,20);
    }
    @Test public void sessionRemembersTappedModeAcrossRecreationAndExpiresAfterHiding(){
        Context context=RuntimeEnvironment.getApplication();
        android.content.SharedPreferences prefs=InputPreferences.get(context);
        prefs.edit().clear().putBoolean("zenzEnabled",false).putBoolean("rememberInputMode",true)
                .putBoolean("resetInputModeAfterThreeMinutes",true).apply();
        android.view.inputmethod.EditorInfo info=new android.view.inputmethod.EditorInfo();
        info.inputType=android.text.InputType.TYPE_CLASS_TEXT;
        KeyboardSession session=new KeyboardSession(context,null,null);
        try{
            session.start(new android.view.inputmethod.BaseInputConnection(new View(context),true),info);
            View root=session.view();layout(root);GlideKeyboardView keyboard=find(root,GlideKeyboardView.class);
            touch(keyboard,MotionEvent.ACTION_DOWN,20,keyboard.getHeight()-10);
            touch(keyboard,MotionEvent.ACTION_UP,20,keyboard.getHeight()-10);
            assertFalse(keyboard.isJapanese());assertFalse(prefs.getBoolean("savedJapaneseInputMode",true));
            session.finish();
            prefs.edit().putLong("inputModeHiddenAt",1000).apply();
            session.finish();assertEquals(1000,prefs.getLong("inputModeHiddenAt",0));
            prefs.edit().putLong("inputModeHiddenAt",System.currentTimeMillis()).apply();
        }finally{session.destroy();}
        session=new KeyboardSession(context,null,null);
        try{
            session.start(new android.view.inputmethod.BaseInputConnection(new View(context),true),info);
            GlideKeyboardView keyboard=find(session.view(),GlideKeyboardView.class);assertFalse(keyboard.isJapanese());
            session.finish();prefs.edit().putLong("inputModeHiddenAt",System.currentTimeMillis()-180000).apply();
            session.start(new android.view.inputmethod.BaseInputConnection(new View(context),true),info);
            assertTrue(keyboard.isJapanese());
        }finally{session.destroy();}
    }
    @Test public void floatingIconChangesLiveSessionAndRestoresDockedLayout(){
        Context context=RuntimeEnvironment.getApplication();
        InputPreferences.get(context).edit().clear().putBoolean("zenzEnabled",false).apply();
        KeyboardSession session=new KeyboardSession(context,null,null);
        try{
            View root=session.view();layout(root);int height=root.getHeight();
            session.action("settings");
            ImeSettingsMenu menu=find(root,ImeSettingsMenu.class);
            android.widget.ImageButton toggle=(android.widget.ImageButton)described(menu,"フローティングキーボード");
            assertNull(find(menu,androidx.appcompat.widget.SwitchCompat.class));assertFalse(toggle.isSelected());
            assertEquals(ImeColors.from(context).neutralText(),shadowOf((android.graphics.PorterDuffColorFilter)toggle.getColorFilter()).getColor());
            toggle.performClick();layout(root);
            assertTrue(toggle.isSelected());assertEquals(android.graphics.Color.rgb(104,181,255),shadowOf((android.graphics.PorterDuffColorFilter)toggle.getColorFilter()).getColor());
            assertTrue(session.isFloating());assertEquals(View.GONE,menu.getVisibility());
            assertTrue(root.getHeight()>height);assertTrue(InputPreferences.get(context).getBoolean("floatingKeyboard",false));
            session.action("settings");toggle.performClick();layout(root);
            assertFalse(toggle.isSelected());assertEquals(ImeColors.from(context).neutralText(),shadowOf((android.graphics.PorterDuffColorFilter)toggle.getColorFilter()).getColor());
            assertFalse(session.isFloating());assertEquals(height,root.getHeight());
        }finally{session.destroy();}
    }
    @Test public void settingsReplaceEntireKeyboardAndBackRestoresItsSize(){
        Context context=RuntimeEnvironment.getApplication();
        InputPreferences.get(context).edit().putBoolean("zenzEnabled",false).apply();
        KeyboardSession session=new KeyboardSession(context,null,null);
        try{
            View root=session.view();layout(root);
            GlideKeyboardView keyboard=find(root,GlideKeyboardView.class);
            CandidateBarView candidates=find(root,CandidateBarView.class);
            ImeSettingsMenu menu=find(root,ImeSettingsMenu.class);
            int height=root.getHeight(),keysHeight=keyboard.getHeight(),candidateHeight=candidates.getHeight();
            touch(keyboard,MotionEvent.ACTION_DOWN,20,20);hold();layout(root);
            assertEquals(View.VISIBLE,menu.getVisibility());assertEquals(View.GONE,((View)keyboard.getParent()).getVisibility());assertEquals(View.GONE,candidates.getVisibility());
            assertEquals(keysHeight+candidateHeight,menu.getHeight());assertEquals(height,root.getHeight());
            described(menu,"戻る").performClick();layout(root);
            assertEquals(View.GONE,menu.getVisibility());assertEquals(View.VISIBLE,((View)keyboard.getParent()).getVisibility());assertEquals(View.VISIBLE,candidates.getVisibility());
            assertEquals(keysHeight,keyboard.getHeight());assertEquals(height,root.getHeight());
            session.action("settings");assertTrue(session.cancelLayoutEdit());layout(root);
            assertEquals(View.GONE,menu.getVisibility());
            session.action("settings");
            android.widget.ScrollView scroll=(android.widget.ScrollView)menu.getChildAt(1);
            ViewGroup items=(ViewGroup)scroll.getChildAt(0);items.getChildAt(0).performClick();
            assertEquals(View.GONE,menu.getVisibility());assertTrue(((KeyboardDockView)root).isEditing());
            session.cancelLayoutEdit();session.action("settings");items.getChildAt(1).performClick();
            android.content.Intent dictionaryIntent=shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity();
            assertEquals(UserDictionaryActivity.class.getName(),dictionaryIntent.getComponent().getClassName());assertEquals(View.GONE,menu.getVisibility());
            session.action("settings");
            ArrayList<View> settingsButtons=new ArrayList<>();
            menu.findViewsWithText(settingsButtons,"その他の設定",View.FIND_VIEWS_WITH_TEXT);
            assertEquals(1,settingsButtons.size());
            settingsButtons.get(0).performClick();
            android.content.Intent intent=shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity();
            assertEquals(SettingsActivity.class.getName(),intent.getComponent().getClassName());
        }finally{session.destroy();}
    }
}
