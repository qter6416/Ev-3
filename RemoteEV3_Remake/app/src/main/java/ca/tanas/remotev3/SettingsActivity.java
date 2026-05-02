package ca.tanas.remotev3;

import android.bluetooth.BluetoothAdapter;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CheckBox;
import android.widget.Spinner;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Settings Activity - Material Design 3
 * Configure Bluetooth connection and motor settings
 */
public class SettingsActivity extends AppCompatActivity {
    
    private static final String PREFS_NAME = "RemoteEV3Prefs";
    
    private AutoCompleteTextView btDeviceDropdown;
    private Spinner leftMotorSpinner;
    private Spinner rightMotorSpinner;
    private CheckBox leftReverseCheckbox;
    private CheckBox rightReverseCheckbox;
    private CheckBox slider1StickyCheckbox;
    private CheckBox slider2StickyCheckbox;
    
    private String selectedBtAddress;
    private String leftMotorPort = "B";
    private String rightMotorPort = "C";
    private boolean leftReverse = false;
    private boolean rightReverse = false;
    private boolean slider1Sticky = false;
    private boolean slider2Sticky = false;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        
        loadPreferences();
        initViews();
        setupListeners();
    }
    
    private void loadPreferences() {
        android.content.SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        selectedBtAddress = prefs.getString("bt_address", null);
        leftMotorPort = prefs.getString("left_motor", "B");
        rightMotorPort = prefs.getString("right_motor", "C");
        leftReverse = prefs.getBoolean("left_reverse", false);
        rightReverse = prefs.getBoolean("right_reverse", false);
        slider1Sticky = prefs.getBoolean("slider1_sticky", false);
        slider2Sticky = prefs.getBoolean("slider2_sticky", false);
    }
    
    private void initViews() {
        btDeviceDropdown = findViewById(R.id.bt_device_dropdown);
        leftMotorSpinner = findViewById(R.id.left_motor_spinner);
        rightMotorSpinner = findViewById(R.id.right_motor_spinner);
        leftReverseCheckbox = findViewById(R.id.left_reverse_checkbox);
        rightReverseCheckbox = findViewById(R.id.right_reverse_checkbox);
        slider1StickyCheckbox = findViewById(R.id.slider1_sticky_checkbox);
        slider2StickyCheckbox = findViewById(R.id.slider2_sticky_checkbox);
        
        // Setup motor port spinners
        String[] ports = {"None", "A", "B", "C", "D"};
        
        ArrayAdapter<String> leftAdapter = new ArrayAdapter<>(this, 
                android.R.layout.simple_spinner_item, ports);
        leftAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        leftMotorSpinner.setAdapter(leftAdapter);
        leftMotorSpinner.setSelection(java.util.Arrays.asList(ports).indexOf(leftMotorPort));
        
        ArrayAdapter<String> rightAdapter = new ArrayAdapter<>(this, 
                android.R.layout.simple_spinner_item, ports);
        rightAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        rightMotorSpinner.setAdapter(rightAdapter);
        rightMotorSpinner.setSelection(java.util.Arrays.asList(ports).indexOf(rightMotorPort));
        
        // Set checkbox states
        leftReverseCheckbox.setChecked(leftReverse);
        rightReverseCheckbox.setChecked(rightReverse);
        slider1StickyCheckbox.setChecked(slider1Sticky);
        slider2StickyCheckbox.setChecked(slider2Sticky);
        
        // Load paired Bluetooth devices
        loadBluetoothDevices();
    }
    
    private void loadBluetoothDevices() {
        BluetoothAdapter btAdapter = BluetoothAdapter.getDefaultAdapter();
        java.util.Set<android.bluetooth.BluetoothDevice> pairedDevices = 
                btAdapter == null ? java.util.Collections.emptySet() : btAdapter.getBondedDevices();
        
        String[] deviceNames = new String[pairedDevices.size() + 1];
        deviceNames[0] = "Выберите устройство";
        
        int i = 1;
        for (android.bluetooth.BluetoothDevice device : pairedDevices) {
            deviceNames[i++] = device.getName() + " (" + device.getAddress() + ")";
        }
        
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, deviceNames);
        btDeviceDropdown.setAdapter(adapter);
        
        // Select current device if found
        if (selectedBtAddress != null) {
            for (int j = 0; j < deviceNames.length; j++) {
                if (deviceNames[j].contains(selectedBtAddress)) {
                    btDeviceDropdown.setText(deviceNames[j], false);
                    break;
                }
            }
        }
    }
    
    private void setupListeners() {
        MaterialButton btnSave = findViewById(R.id.btn_save_settings);
        MaterialButton btnCancel = findViewById(R.id.btn_cancel_settings);
        
        btnSave.setOnClickListener(v -> saveSettings());
        btnCancel.setOnClickListener(v -> finish());
    }
    
    private void saveSettings() {
        // Get selected Bluetooth device
        String selectedText = btDeviceDropdown.getText().toString();
        if (selectedText.contains("(") && selectedText.contains(")")) {
            int start = selectedText.lastIndexOf('(') + 1;
            int end = selectedText.lastIndexOf(')');
            selectedBtAddress = selectedText.substring(start, end);
        } else {
            selectedBtAddress = null;
        }
        
        // Get motor ports
        leftMotorPort = leftMotorSpinner.getSelectedItem().toString();
        if ("None".equals(leftMotorPort)) leftMotorPort = null;
        
        rightMotorPort = rightMotorSpinner.getSelectedItem().toString();
        if ("None".equals(rightMotorPort)) rightMotorPort = null;
        
        // Get reverse settings
        leftReverse = leftReverseCheckbox.isChecked();
        rightReverse = rightReverseCheckbox.isChecked();
        slider1Sticky = slider1StickyCheckbox.isChecked();
        slider2Sticky = slider2StickyCheckbox.isChecked();
        
        // Save to preferences
        android.content.SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        android.content.SharedPreferences.Editor editor = prefs.edit();
        
        if (selectedBtAddress != null) {
            editor.putString("bt_address", selectedBtAddress);
        } else {
            editor.remove("bt_address");
        }
        
        if (leftMotorPort != null) {
            editor.putString("left_motor", leftMotorPort);
        } else {
            editor.remove("left_motor");
        }
        
        if (rightMotorPort != null) {
            editor.putString("right_motor", rightMotorPort);
        } else {
            editor.remove("right_motor");
        }
        
        editor.putBoolean("left_reverse", leftReverse);
        editor.putBoolean("right_reverse", rightReverse);
        editor.putBoolean("slider1_sticky", slider1Sticky);
        editor.putBoolean("slider2_sticky", slider2Sticky);
        
        editor.apply();
        
        new MaterialAlertDialogBuilder(this)
                .setTitle("Настройки сохранены")
                .setMessage("Настройки успешно сохранены")
                .setPositiveButton("OK", (dialog, which) -> finish())
                .show();
    }
}
