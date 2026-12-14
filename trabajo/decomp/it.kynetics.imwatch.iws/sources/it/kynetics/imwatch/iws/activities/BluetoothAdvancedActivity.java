package it.kynetics.imwatch.iws.activities;

import android.os.Bundle;
import android.preference.CheckBoxPreference;
import android.preference.PreferenceActivity;
import it.imwatch.common.util.DevicePropertiesHelper;
import it.kynetics.imwatch.iws.R;

/* loaded from: classes.dex */
public class BluetoothAdvancedActivity extends PreferenceActivity {
    private CheckBoxPreference btBeepEnabled;
    private CheckBoxPreference btSmartTetheringEnabled;
    private CheckBoxPreference callVoiceEnabled;

    @Override // android.preference.PreferenceActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        super.addPreferencesFromResource(R.xml.settings_bluetooth_advanced);
        getWindow().addFlags(128);
        this.btBeepEnabled = (CheckBoxPreference) findPreference(getString(R.string.bt_beep_disconnection_enabled));
        this.btSmartTetheringEnabled = (CheckBoxPreference) findPreference(getString(R.string.bt_smart_tethering));
        this.callVoiceEnabled = (CheckBoxPreference) findPreference(getString(R.string.call_voice_enabled));
        if (DevicePropertiesHelper.isCallVoiceAvailable()) {
            return;
        }
        getPreferenceScreen().removePreference(this.callVoiceEnabled);
    }
}
