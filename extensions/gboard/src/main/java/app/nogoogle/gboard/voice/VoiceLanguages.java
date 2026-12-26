package app.nogoogle.gboard.voice;

import android.content.Context;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;

import app.nogoogle.gboard.NoGoogleSettings;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * An engine or a Whisper model of its own for each keyboard language (No-Google settings → Voice typing → Languages).
 * A language's setting is empty for the main one, or an engine, for Whisper with the model after it.
 */
public final class VoiceLanguages {
    public static final String WHISPER = "whisper:"; // "auto" or the model's file name after it

    private VoiceLanguages() {
    }

    /** The languages of the installed keyboards, by their code: English (US) and English (UK) are one. */
    public static Map<String, Locale> installed(Context c) {
        Map<String, Locale> found = new LinkedHashMap<>();
        InputMethodManager imm = c.getSystemService(InputMethodManager.class);
        for (InputMethodInfo keyboard : imm.getEnabledInputMethodList()) {
            if (!keyboard.getPackageName().equals(c.getPackageName())) continue;
            for (InputMethodSubtype s : imm.getEnabledInputMethodSubtypeList(keyboard, true)) {
                if (!"keyboard".equals(s.getMode())) continue;
                String tag = s.getLanguageTag();
                String code = code(Locale.forLanguageTag(tag.isEmpty() ? s.getLocale().replace('_', '-') : tag));
                if (!code.isEmpty()) found.putIfAbsent(code, new Locale(code));
            }
        }
        return found;
    }

    public static String setting(String code) {
        return NoGoogleSettings.VOICE_LANGUAGE_PREFIX + code;
    }

    /** Hebrew, Indonesian and Yiddish have an old and a new code. */
    static String code(Locale language) {
        String code = language == null ? "" : language.getLanguage();
        switch (code) {
            case "iw": return "he";
            case "in": return "id";
            case "ji": return "yi";
            default: return code;
        }
    }

    /** "whisper" | "google" | "futo" | "stock" */
    static String engine(Locale language) {
        String own = own(language);
        if (own.isEmpty()) return NoGoogleSettings.str(NoGoogleSettings.VOICE_ENGINE);
        return own.startsWith(WHISPER) ? "whisper" : own;
    }

    /** The Whisper model for this language, or null when none is installed. */
    static File model(Locale language) {
        String own = own(language);
        if (!own.startsWith(WHISPER)) return Models.mainModel();
        File chosen = Models.byName(own.substring(WHISPER.length()));
        return chosen != null ? chosen : Models.automatic();
    }

    /** The language's own setting, or "" when it follows the main one, as it does once its model is gone. */
    private static String own(Locale language) {
        String own = NoGoogleSettings.str(setting(code(language)));
        String model = own.startsWith(WHISPER) ? own.substring(WHISPER.length()) : "auto";
        return model.equals("auto") || Models.byName(model) != null ? own : "";
    }
}
