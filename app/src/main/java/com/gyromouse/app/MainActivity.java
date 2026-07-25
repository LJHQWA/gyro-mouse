package com.gyromouse.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.List;
import android.accessibilityservice.AccessibilityServiceInfo;

/** Setup screen: service status, shortcut to Accessibility settings, feel settings, usage help. */
public class MainActivity extends Activity {

    private TextView statusView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad * 2, pad, pad);

        TextView title = new TextView(this);
        title.setText(R.string.main_title);
        title.setTextSize(22);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        statusView = new TextView(this);
        statusView.setTextSize(16);
        statusView.setPadding(0, pad, 0, pad);
        root.addView(statusView);

        Button openSettings = new Button(this);
        openSettings.setText(R.string.btn_open_accessibility);
        openSettings.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(openSettings);

        buildSettingsSection(root, pad);

        TextView help = new TextView(this);
        help.setTextSize(15);
        help.setPadding(0, pad, 0, 0);
        help.setText(R.string.help_text);
        root.addView(help);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
    }

    /** Feel settings: written to device-protected storage; the service observes
     *  the preferences and applies changes instantly. */
    private void buildSettingsSection(LinearLayout root, int pad) {
        SharedPreferences prefs = createDeviceProtectedStorageContext()
                .getSharedPreferences(GyroMouseService.PREFS_NAME, MODE_PRIVATE);

        TextView section = new TextView(this);
        section.setText(R.string.settings_section);
        section.setTextSize(18);
        section.setTypeface(null, Typeface.BOLD);
        section.setPadding(0, pad * 2, 0, 0);
        root.addView(section);

        // Pointer sensitivity, 30% - 300%
        TextView sensLabel = new TextView(this);
        sensLabel.setTextSize(15);
        sensLabel.setPadding(0, pad, 0, 0);
        root.addView(sensLabel);
        SeekBar sens = new SeekBar(this);
        sens.setMin(30);
        sens.setMax(300);
        int sensVal = Math.round(prefs.getFloat(GyroMouseService.PREF_SENSITIVITY, 1f) * 100);
        sens.setProgress(sensVal);
        sensLabel.setText(getString(R.string.sensitivity_label, sensVal));
        sens.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                sensLabel.setText(getString(R.string.sensitivity_label, p));
                prefs.edit().putFloat(GyroMouseService.PREF_SENSITIVITY, p / 100f).apply();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        root.addView(sens);

        // Flick gestures on/off
        Switch flick = new Switch(this);
        flick.setText(R.string.flick_switch);
        flick.setTextSize(15);
        flick.setPadding(0, pad, 0, 0);
        flick.setChecked(prefs.getBoolean(GyroMouseService.PREF_FLICK_ENABLED, true));
        flick.setOnCheckedChangeListener((b, checked) ->
                prefs.edit().putBoolean(GyroMouseService.PREF_FLICK_ENABLED, checked).apply());
        root.addView(flick);

        // Flick trigger force, 50% - 200%
        TextView flickLabel = new TextView(this);
        flickLabel.setTextSize(15);
        flickLabel.setPadding(0, pad, 0, 0);
        root.addView(flickLabel);
        SeekBar flickScale = new SeekBar(this);
        flickScale.setMin(50);
        flickScale.setMax(200);
        int flickVal = Math.round(prefs.getFloat(GyroMouseService.PREF_FLICK_SCALE, 1f) * 100);
        flickScale.setProgress(flickVal);
        flickLabel.setText(getString(R.string.flick_scale_label, flickVal));
        flickScale.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                flickLabel.setText(getString(R.string.flick_scale_label, p));
                prefs.edit().putFloat(GyroMouseService.PREF_FLICK_SCALE, p / 100f).apply();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        root.addView(flickScale);
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean enabled = isServiceEnabled(this);
        statusView.setText(enabled ? R.string.status_enabled : R.string.status_disabled);
        statusView.setTextColor(enabled ? Color.rgb(22, 163, 74) : Color.rgb(220, 38, 38));
    }

    private static boolean isServiceEnabled(Context ctx) {
        AccessibilityManager am =
                (AccessibilityManager) ctx.getSystemService(ACCESSIBILITY_SERVICE);
        List<AccessibilityServiceInfo> list =
                am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
        for (AccessibilityServiceInfo info : list) {
            String id = info.getId();
            if (!TextUtils.isEmpty(id) && id.contains(ctx.getPackageName())) {
                return true;
            }
        }
        return false;
    }
}
