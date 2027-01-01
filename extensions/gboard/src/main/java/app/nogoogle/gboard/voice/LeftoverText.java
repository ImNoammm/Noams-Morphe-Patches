package app.nogoogle.gboard.voice;

import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.InputConnection;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import app.nogoogle.gboard.Fonts;
import app.nogoogle.gboard.Look;

/**
 * What was said when the keyboard closed before it was typed. A button over the suggestions types it once the keyboard
 * is open again: not by itself, since that can be another chat. Everything here runs on the main thread.
 */
public final class LeftoverText {
    private static final long OPENING_MS = 500; // until the keyboard is on screen
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static String text;
    private static boolean spaceless; // its language has no spaces between words
    private static PopupWindow shown;

    private LeftoverText() {
    }

    /** From KeyboardNote, each time the keyboard opens or goes to another text field. */
    public static void keyboardShown(InputMethodService ime) {
        hide();
        MAIN.postDelayed(() -> show(ime), OPENING_MS);
    }

    /** Keeps it until it's typed or thrown away, together with what is still there from before. */
    static void keep(String more, boolean withoutSpaces) {
        text = text == null ? more : text + (withoutSpaces ? "" : " ") + more;
        spaceless = withoutSpaces;
    }

    static void hide() {
        MAIN.removeCallbacksAndMessages(null);
        PopupWindow p = shown;
        shown = null;
        try {
            if (p != null) p.dismiss();
        } catch (RuntimeException ignored) { // the keyboard went away meanwhile
        }
    }

    /** Shows the button, or that it's still transcribing. Nothing when there is no text, or while voice typing is open. */
    static void show(InputMethodService ime) {
        hide();
        boolean transcribing = VoiceController.transcribingClosed();
        if (VoiceController.isOpen() || text == null && !transcribing || !ime.isInputViewShown()) return;
        Window w = ime.getWindow() == null ? null : ime.getWindow().getWindow();
        View keyboard = w == null ? null : w.getDecorView();
        if (keyboard == null || keyboard.getWindowToken() == null) return;

        LinearLayout bar = new LinearLayout(ime);
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xFF303134);
        background.setCornerRadius(Look.dp(ime, 20));
        bar.setBackground(background);
        TextView insert = part(bar, text == null ? "Transcribing…" : "Insert voice text", 20, 4);
        if (text != null) insert.setOnClickListener(v -> type(ime));
        TextView close = part(bar, "✕", 12, 16);
        close.setContentDescription("Delete voice text");
        close.setOnClickListener(v -> {
            if (text == null) VoiceController.cancelClosed();
            text = null;
            hide();
        });

        int height = Look.dp(ime, 40);
        bar.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        // Where Android is told the keyboard is; a floating one covers only the touchable part.
        InputMethodService.Insets insets = new InputMethodService.Insets();
        ime.onComputeInsets(insets);
        Rect place = insets.touchableInsets == InputMethodService.Insets.TOUCHABLE_INSETS_REGION
                && !insets.touchableRegion.isEmpty() ? insets.touchableRegion.getBounds()
                : new Rect(0, insets.contentTopInsets, keyboard.getWidth(), keyboard.getHeight());
        shown = new PopupWindow(bar, ViewGroup.LayoutParams.WRAP_CONTENT, height);
        shown.setAnimationStyle(android.R.style.Animation_Dialog);
        try {
            shown.showAtLocation(keyboard, Gravity.TOP | Gravity.LEFT, place.centerX() - bar.getMeasuredWidth() / 2,
                    place.top + Look.dp(ime, 4));
        } catch (RuntimeException e) {
            Log.w("NoGoogleVoice", "cannot show the voice text button", e);
        }
    }

    private static void type(InputMethodService ime) {
        InputConnection ic = ime.getCurrentInputConnection();
        if (ic == null || text == null) return;
        ic.commitText(spaceless ? text : VoiceController.withLeadingSpace(ic, text), 1);
        text = null;
        hide();
    }

    private static TextView part(LinearLayout bar, String label, int start, int end) {
        TextView t = new TextView(bar.getContext());
        t.setText(label);
        t.setTextColor(Color.WHITE);
        t.setTextSize(16);
        Fonts.applyLikeKeys(t);
        t.setGravity(Gravity.CENTER);
        t.setPaddingRelative(Look.dp(t.getContext(), start), 0, Look.dp(t.getContext(), end), 0);
        bar.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return t;
    }
}
