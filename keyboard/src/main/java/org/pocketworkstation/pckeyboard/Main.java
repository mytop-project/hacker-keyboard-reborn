/*
 * Copyright (C) 2011 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */

package org.pocketworkstation.pckeyboard;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.database.ContentObserver;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.Html;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodInfo;
import android.widget.Button;
import android.widget.TextView;
import android.widget.TextView.BufferType;

public class Main extends Activity {
    private static final String STATE_SETTINGS_UNAVAILABLE = "inputSettingsUnavailable";
    private static final String STATE_PICKER_UNAVAILABLE = "inputPickerUnavailable";
    private boolean inputSettingsUnavailable;
    private boolean inputPickerUnavailable;
    private final ContentObserver inputMethodObserver = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            refreshSetupStatus();
        }
    };

    @Override
    protected void onResume() {
        super.onResume();
        getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.DEFAULT_INPUT_METHOD), false, inputMethodObserver);
        getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.ENABLED_INPUT_METHODS), false, inputMethodObserver);
        refreshSetupStatus();
    }

    @Override
    protected void onPause() {
        getContentResolver().unregisterContentObserver(inputMethodObserver);
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) refreshSetupStatus();
    }

    private void refreshSetupStatus() {
        ComponentName keyboard = new ComponentName(this, LatinIME.class);
        InputMethodManager manager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        boolean enabled = false;
        if (manager != null) {
            for (InputMethodInfo method : manager.getEnabledInputMethodList()) {
                if (keyboard.equals(ComponentName.unflattenFromString(method.getId()))) {
                    enabled = true;
                    break;
                }
            }
        }
        String currentId = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        boolean selected = enabled && currentId != null
                && keyboard.equals(ComponentName.unflattenFromString(currentId));
        TextView status = findViewById(R.id.main_setup_status);
        if (enabled) inputSettingsUnavailable = false;
        if (selected || !enabled) inputPickerUnavailable = false;
        CharSequence message = getText(selected ? R.string.main_setup_status_ready
                : inputPickerUnavailable ? R.string.main_setup_picker_unavailable
                : enabled ? R.string.main_setup_status_choose
                : inputSettingsUnavailable ? R.string.main_setup_settings_unavailable
                : R.string.main_setup_status_enable);
        if (!android.text.TextUtils.equals(status.getText(), message)) status.setText(message);
        View picker = findViewById(R.id.main_setup_btn_set_ime);
        View enable = findViewById(R.id.main_setup_btn_configure_imes);
        TextView testField = findViewById(R.id.main_setup_edit_test);
        boolean pickerJustEnabled = enabled && !picker.isEnabled();
        boolean practiceJustEnabled = selected && !testField.isEnabled();
        if (!enabled && !picker.isInTouchMode() && picker.hasFocus()) {
            enable.requestFocus();
        }
        picker.setEnabled(enabled);
        if (pickerJustEnabled && !selected && !enable.isInTouchMode() && enable.hasFocus()) {
            picker.requestFocus();
        }
        if (!selected && !testField.isInTouchMode() && testField.hasFocus()) {
            (enabled ? picker : enable).requestFocus();
        }
        testField.setEnabled(selected);
        if (practiceJustEnabled && !picker.isInTouchMode() && picker.hasFocus()) {
            testField.requestFocus();
        }
        if (!selected && testField.length() > 0) testField.setText("");
        updateSetupFocusOrder();
    }

    private void updateSetupFocusOrder() {
        View enable = findViewById(R.id.main_setup_btn_configure_imes);
        View picker = findViewById(R.id.main_setup_btn_set_ime);
        View sample = findViewById(R.id.main_setup_edit_test);
        View clear = findViewById(R.id.main_setup_btn_clear_test);
        View languages = findViewById(R.id.main_setup_btn_input_lang);
        View previous = enable;
        for (View next : new View[] {picker, sample, clear, languages}) {
            if (!next.isEnabled()) continue;
            previous.setNextFocusDownId(next.getId());
            next.setNextFocusUpId(previous.getId());
            previous = next;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_SETTINGS_UNAVAILABLE, inputSettingsUnavailable);
        outState.putBoolean(STATE_PICKER_UNAVAILABLE, inputPickerUnavailable);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            inputSettingsUnavailable = savedInstanceState.getBoolean(STATE_SETTINGS_UNAVAILABLE);
            inputPickerUnavailable = savedInstanceState.getBoolean(STATE_PICKER_UNAVAILABLE);
        }
        setContentView(R.layout.main);
        String html = getString(R.string.main_body);
        TextView version = findViewById(R.id.main_version);
        version.setText(getString(R.string.main_version_label, getString(R.string.auto_version)));
        Spanned content = Html.fromHtml(html);
        TextView description = (TextView) findViewById(R.id.main_description);
        description.setMovementMethod(LinkMovementMethod.getInstance());
        description.setText(content, BufferType.SPANNABLE);


        final Button setup1 = (Button) findViewById(R.id.main_setup_btn_configure_imes);
        setup1.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
                    inputSettingsUnavailable = false;
                } catch (ActivityNotFoundException | SecurityException error) {
                    inputSettingsUnavailable = true;
                    refreshSetupStatus();
                    try {
                        startActivity(new Intent(Settings.ACTION_SETTINGS));
                    } catch (ActivityNotFoundException | SecurityException ignored) {
                        // The setup status still explains how to enable the keyboard.
                    }
                }
            }
        });

        final Button setup2 = (Button) findViewById(R.id.main_setup_btn_set_ime);
        setup2.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                InputMethodManager mgr = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                try {
                    if (mgr != null) {
                        mgr.showInputMethodPicker();
                        inputPickerUnavailable = false;
                    } else {
                        inputPickerUnavailable = true;
                    }
                } catch (SecurityException error) {
                    inputPickerUnavailable = true;
                }
                refreshSetupStatus();
            }
        });
        
        TextView testField = findViewById(R.id.main_setup_edit_test);
        View clearTest = findViewById(R.id.main_setup_btn_clear_test);
        clearTest.setEnabled(testField.length() > 0);
        clearTest.setOnClickListener(v -> testField.setText(""));
        testField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                boolean hasText = text.length() > 0;
                if (!hasText && !clearTest.isInTouchMode() && clearTest.hasFocus()) {
                    View picker = findViewById(R.id.main_setup_btn_set_ime);
                    View target = testField.isEnabled() ? testField
                            : picker.isEnabled() ? picker : findViewById(R.id.main_setup_btn_configure_imes);
                    target.requestFocus();
                }
                clearTest.setEnabled(hasText);
                updateSetupFocusOrder();
            }

            @Override
            public void afterTextChanged(Editable text) {}
        });

        final Activity that = this;

        final Button setup4 = (Button) findViewById(R.id.main_setup_btn_input_lang);
        setup4.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivityForResult(new Intent(that, InputLanguageSelection.class), 0);
            }
        });

        final Button setup3 = (Button) findViewById(R.id.main_setup_btn_get_dicts);
        setup3.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(that, LatinIMESettings.class)
                        .putExtra(LatinIMESettings.EXTRA_OPEN_DICTIONARIES, true));
            }
        });
        // PluginManager.getPluginDictionaries(getApplicationContext()); // why?

        final Button setup5 = (Button) findViewById(R.id.main_setup_btn_settings);
        setup5.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivityForResult(new Intent(that, LatinIMESettings.class), 0);
            }
        });
    }    
}

