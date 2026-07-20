package developer.Angel_eye;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;

public class SettingsActivity extends AppCompatActivity {

    // Must match MainActivity's prefs exactly — this is how the two screens
    // communicate (no shared ViewModel/database, just SharedPreferences).
    private static final String PREFS_NAME    = "picedd_prefs";
    private static final String KEY_LANG_CODE = "selected_lang_code";
    private static final String KEY_AUTO_DETECT = "is_auto_detect";
    private static final String KEY_AUTO_PLAY  = "tts_auto_play";
    private static final String KEY_SPEECH_RATE = "tts_speech_rate";
    private static final String KEY_DARK_THEME = "dark_theme_enabled";

    // Same 14-option list as your original languageSpinner.
    private static final String[] LANGUAGE_NAMES = {
            "Auto Detect", "English", "Kannada", "Tamil", "Malayalam",
            "Marathi", "Hindi", "Bengali", "Punjabi", "Telugu", "Gujarati",
            "Assamese", "Odia", "Urdu"
    };
    private static final String[] LANGUAGE_CODES = {
            "eng", "eng", "kan", "tam", "mal",
            "mar", "hin", "ben", "pan", "tel", "guj",
            "asm", "ori", "urd"
    };

    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        Toolbar toolbar = findViewById(R.id.toolbarSettings);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        setupLanguageChips();
        setupTtsControls();
        setupAppearance();
    }

    // ── OCR language ──────────────────────────────────────────────────────────

    private void setupLanguageChips() {
        ChipGroup chipGroup = findViewById(R.id.chipGroupLanguage);
        chipGroup.removeAllViews();

        String savedLangCode = prefs.getString(KEY_LANG_CODE, "eng");
        boolean savedAutoDetect = prefs.getBoolean(KEY_AUTO_DETECT, true);

        for (int i = 0; i < LANGUAGE_NAMES.length; i++) {
            final int index = i;
            final boolean isAutoDetectOption = (i == 0);

            // new Chip(this) already picks up Widget.PicEdd.Chip, since themes.xml
            // sets it as the theme's default chipStyle.
            Chip chip = new Chip(this);
            chip.setText(LANGUAGE_NAMES[index]);
            chip.setCheckable(true);
            chip.setId(View.generateViewId());

            // Auto Detect is index 0. For every other chip, it's checked only
            // when auto-detect is OFF and its code matches the saved one.
            boolean shouldBeChecked = isAutoDetectOption
                    ? savedAutoDetect
                    : (!savedAutoDetect && LANGUAGE_CODES[index].equals(savedLangCode));
            chip.setChecked(shouldBeChecked);

            chip.setOnClickListener(v -> {
                SharedPreferences.Editor editor = prefs.edit();
                editor.putString(KEY_LANG_CODE, LANGUAGE_CODES[index]);
                editor.putBoolean(KEY_AUTO_DETECT, isAutoDetectOption);
                editor.apply();
            });

            chipGroup.addView(chip);
        }
    }

    // ── Text-to-Speech ────────────────────────────────────────────────────────

    private void setupTtsControls() {
        MaterialSwitch switchAutoPlay = findViewById(R.id.switchAutoPlay);
        Slider sliderRate = findViewById(R.id.sliderRate);

        switchAutoPlay.setChecked(prefs.getBoolean(KEY_AUTO_PLAY, false));
        switchAutoPlay.setOnCheckedChangeListener((buttonView, isChecked) ->
                prefs.edit().putBoolean(KEY_AUTO_PLAY, isChecked).apply());

        sliderRate.setValue(prefs.getFloat(KEY_SPEECH_RATE, 1.0f));
        sliderRate.addOnChangeListener((slider, value, fromUser) -> {
            if (fromUser) {
                prefs.edit().putFloat(KEY_SPEECH_RATE, value).apply();
            }
        });
    }

    // ── Appearance ────────────────────────────────────────────────────────────

    private void setupAppearance() {
        MaterialSwitch switchDarkTheme = findViewById(R.id.switchDarkTheme);

        int currentMode = AppCompatDelegate.getDefaultNightMode();
        boolean isDark = currentMode == AppCompatDelegate.MODE_NIGHT_YES;
        switchDarkTheme.setChecked(prefs.getBoolean(KEY_DARK_THEME, isDark));

        switchDarkTheme.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean(KEY_DARK_THEME, isChecked).apply();
            AppCompatDelegate.setDefaultNightMode(isChecked
                    ? AppCompatDelegate.MODE_NIGHT_YES
                    : AppCompatDelegate.MODE_NIGHT_NO);
        });
    }
}
