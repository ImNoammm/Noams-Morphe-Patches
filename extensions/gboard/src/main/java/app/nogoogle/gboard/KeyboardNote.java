package app.nogoogle.gboard;

import android.graphics.drawable.GradientDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.PopupWindow;
import android.widget.TextView;

import java.lang.ref.WeakReference;

/**
 * A note on the keyboard, in place of a toast: Android drops a keyboard's toasts while its notifications
 * are off (as they are until allowed).
 */
@SuppressWarnings("unused")
public final class KeyboardNote {
    private static final String TAG = "NoGoogleNote";
    private static volatile WeakReference<InputMethodService> keyboard = new WeakReference<>(null);
    private static String waiting; // main thread only: a note for when the keyboard shows
    private static PopupWindow shown; // main thread only

    private KeyboardNote() {
    }

    /** Patched in at the start of Gboard's onStartInputView: a note that came while it was hidden shows now. */
    public static void keyboardShown(InputMethodService ime) {
        keyboard = new WeakReference<>(ime);
        Calculator.hide(); // an answer from the text field before
        if (waiting != null) main().postDelayed(KeyboardNote::showWaiting, 500); // once it is on screen
    }

    /** The app's text field the keyboard was last shown for, or null. */
    public static EditorInfo field() {
        InputMethodService ime = keyboard.get();
        return ime == null ? null : ime.getCurrentInputEditorInfo();
    }

    public static void show(String message) {
        Log.i(TAG, message);
        main().post(() -> {
            waiting = message;
            showWaiting();
        });
    }

    private static Handler main() {
        return new Handler(Looper.getMainLooper());
    }

    private static void showWaiting() {
        InputMethodService ime = keyboard.get();
        Window w = ime == null || ime.getWindow() == null ? null : ime.getWindow().getWindow();
        View parent = w == null ? null : w.getDecorView();
        if (waiting == null || parent == null || !ime.isInputViewShown() || parent.getWindowToken() == null) return;
        float dp = ime.getResources().getDisplayMetrics().density;
        TextView note = new TextView(ime);
        note.setText(waiting);
        waiting = null;
        note.setTextColor(0xFFFFFFFF);
        note.setTextSize(14);
        note.setMaxWidth((int) (ime.getResources().getDisplayMetrics().widthPixels * 0.9f));
        note.setPadding((int) (16 * dp), (int) (10 * dp), (int) (16 * dp), (int) (10 * dp));
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xF0303134);
        background.setCornerRadius(18 * dp);
        note.setBackground(background);
        PopupWindow popup = new PopupWindow(note, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        note.setOnClickListener(v -> dismiss(popup));
        dismiss(shown);
        shown = popup;
        try {
            popup.showAtLocation(parent, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, (int) (8 * dp));
            main().postDelayed(() -> dismiss(popup), 7000);
        } catch (RuntimeException e) {
            Log.w(TAG, "cannot show the note", e);
        }
    }

    private static void dismiss(PopupWindow note) {
        try {
            if (note != null) note.dismiss();
        } catch (RuntimeException ignored) { // the keyboard went away meanwhile
        }
    }
}
