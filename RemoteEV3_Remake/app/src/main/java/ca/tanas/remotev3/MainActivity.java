package ca.tanas.remotev3;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Set;

/**
 * Main Activity - RemoteEV3 Controller with Material Design 3
 * Features:
 * - Multiple control modes (Tank, Car, Joystick, Gyroscope)
 * - Bluetooth LE connection to EV3
 * - Material Design 3 UI components
 */
public class MainActivity extends AppCompatActivity implements 
        ControllerView.PowerChangeListener, 
        SliderView.SliderChangeListener,
        SensorEventListener {
    
    private static final String PREFS_NAME = "RemoteEV3Prefs";
    
    // UI Components
    private ControllerView controllerView;
    private SliderView slider1;
    private SliderView slider2;
    private View connectionIndicator;
    private MaterialButton btnConnect;
    private MaterialButton btnSettings;
    
    // State
    private boolean isConnected = false;
    private ControllerView.ControlMode currentMode = ControllerView.ControlMode.TANK;
    private String selectedBluetoothAddress = null;
    private String leftMotorPort = "B";
    private String rightMotorPort = "C";
    private boolean leftReverse = false;
    private boolean rightReverse = false;
    
    // Bluetooth
    private BluetoothAdapter bluetoothAdapter;
    private Ev3Connection ev3Connection;
    
    // Sensors
    private SensorManager sensorManager;
    private Sensor rotationSensor;
    private float[] rotationMatrix = new float[9];
    private float[] orientationValues = new float[3];
    
    // Permission launcher
    private final ActivityResultLauncher<String[]> permissionLauncher = 
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean btConnect = result.getOrDefault(Manifest.permission.BLUETOOTH_CONNECT, false);
                Boolean btScan = result.getOrDefault(Manifest.permission.BLUETOOTH_SCAN, false);
                Boolean location = result.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                
                if (btConnect && btScan) {
                    scanBluetoothDevices();
                } else {
                    Toast.makeText(this, "Необходимы разрешения для Bluetooth", Toast.LENGTH_LONG).show();
                }
            });
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        // Initialize views
        initViews();
        
        // Initialize Bluetooth
        initBluetooth();
        
        // Initialize sensors
        initSensors();
        
        // Load preferences
        loadPreferences();
        
        // Setup listeners
        setupListeners();
    }
    
    private void initViews() {
        controllerView = findViewById(R.id.controller_view);
        slider1 = findViewById(R.id.slider_1);
        slider2 = findViewById(R.id.slider_2);
        connectionIndicator = findViewById(R.id.connection_indicator);
        btnConnect = findViewById(R.id.btn_connect);
        btnSettings = findViewById(R.id.btn_settings);
        
        // Set mode chips
        Chip chipTank = findViewById(R.id.chip_tank);
        Chip chipCar = findViewById(R.id.chip_car);
        Chip chipJoystick = findViewById(R.id.chip_joystick);
        Chip chipGyro = findViewById(R.id.chip_gyro);
        
        chipTank.setChecked(true);
        
        chipTank.setOnCheckedChangeListener((button, isChecked) -> {
            if (isChecked) setControlMode(ControllerView.ControlMode.TANK);
        });
        
        chipCar.setOnCheckedChangeListener((button, isChecked) -> {
            if (isChecked) setControlMode(ControllerView.ControlMode.CAR);
        });
        
        chipJoystick.setOnCheckedChangeListener((button, isChecked) -> {
            if (isChecked) setControlMode(ControllerView.ControlMode.JOYSTICK);
        });
        
        chipGyro.setOnCheckedChangeListener((button, isChecked) -> {
            if (isChecked) setControlMode(ControllerView.ControlMode.GYRO);
        });
    }
    
    private void initBluetooth() {
        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
        if (bluetoothAdapter == null) {
            Toast.makeText(this, "Bluetooth не поддерживается", Toast.LENGTH_LONG).show();
            return;
        }
        
        if (!bluetoothAdapter.isEnabled()) {
            Intent enableBtIntent = new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) 
                        != PackageManager.PERMISSION_GRANTED) {
                    permissionLauncher.launch(new String[]{
                            Manifest.permission.BLUETOOTH_CONNECT,
                            Manifest.permission.BLUETOOTH_SCAN,
                            Manifest.permission.ACCESS_FINE_LOCATION
                    });
                    return;
                }
            }
            startActivityForResult(enableBtIntent, 1);
        }
    }
    
    private void initSensors() {
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
    }
    
    private void loadPreferences() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        selectedBluetoothAddress = prefs.getString("bt_address", null);
        leftMotorPort = prefs.getString("left_motor", "B");
        rightMotorPort = prefs.getString("right_motor", "C");
        leftReverse = prefs.getBoolean("left_reverse", false);
        rightReverse = prefs.getBoolean("right_reverse", false);
    }
    
    private void setupListeners() {
        controllerView.setPowerChangeListener(this);
        slider1.setChangeListener(this);
        slider2.setChangeListener(this);
        
        btnConnect.setOnClickListener(v -> {
            if (isConnected) {
                disconnect();
            } else {
                showDevicePicker();
            }
        });
        
        btnSettings.setOnClickListener(v -> {
            openSettings();
        });
    }
    
    private void setControlMode(ControllerView.ControlMode mode) {
        currentMode = mode;
        controllerView.setControlMode(mode);
        
        if (mode == ControllerView.ControlMode.GYRO) {
            enableGyroscope(true);
        } else {
            enableGyroscope(false);
        }
    }
    
    private void showDevicePicker() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) 
                    != PackageManager.PERMISSION_GRANTED) {
                permissionLauncher.launch(new String[]{
                        Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.BLUETOOTH_SCAN
                });
                return;
            }
        }
        
        Set<BluetoothDevice> pairedDevices = bluetoothAdapter.getBondedDevices();
        String[] deviceNames = new String[pairedDevices.size() + 1];
        deviceNames[0] = "Выбрать устройство...";
        
        int i = 1;
        for (BluetoothDevice device : pairedDevices) {
            deviceNames[i++] = device.getName() + " (" + device.getAddress() + ")";
        }
        
        new MaterialAlertDialogBuilder(this)
                .setTitle("Выберите Bluetooth устройство")
                .setItems(deviceNames, (dialog, which) -> {
                    if (which > 0) {
                        BluetoothDevice[] devices = pairedDevices.toArray(new BluetoothDevice[0]);
                        selectedBluetoothAddress = devices[which - 1].getAddress();
                        connect();
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }
    
    private void connect() {
        if (selectedBluetoothAddress == null) {
            Toast.makeText(this, "Устройство не выбрано", Toast.LENGTH_SHORT).show();
            return;
        }
        
        try {
            ev3Connection = new Ev3Connection(selectedBluetoothAddress);
            ev3Connection.connect();
            
            isConnected = true;
            updateConnectionUI();
            
            Toast.makeText(this, "Подключено к EV3", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Ошибка подключения: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
    
    private void disconnect() {
        if (ev3Connection != null) {
            try {
                ev3Connection.stopMotors();
                ev3Connection.disconnect();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        
        isConnected = false;
        updateConnectionUI();
        
        Toast.makeText(this, "Отключено", Toast.LENGTH_SHORT).show();
    }
    
    private void updateConnectionUI() {
        if (isConnected) {
            connectionIndicator.setBackgroundResource(R.drawable.circle_green);
            btnConnect.setText(R.string.disconnect);
        } else {
            connectionIndicator.setBackgroundResource(R.drawable.circle_red);
            btnConnect.setText(R.string.connect);
        }
    }
    
    private void openSettings() {
        Intent intent = new Intent(this, SettingsActivity.class);
        startActivity(intent);
    }
    
    private void scanBluetoothDevices() {
        // Implementation for scanning BLE devices
    }
    
    private void enableGyroscope(boolean enable) {
        if (enable) {
            sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_GAME);
        } else {
            sensorManager.unregisterListener(this);
        }
    }
    
    @Override
    public void onPowerChanged(float leftPower, float rightPower) {
        if (!isConnected) return;
        
        // Apply reverse settings
        if (leftReverse) leftPower = -leftPower;
        if (rightReverse) rightPower = -rightPower;
        
        try {
            if (ev3Connection != null) {
                if (leftPower == 0 && rightPower == 0) {
                    ev3Connection.stopMotors();
                } else {
                    ev3Connection.setMotorPower(leftMotorPort, (int)(leftPower * 100));
                    ev3Connection.setMotorPower(rightMotorPort, (int)(rightPower * 100));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @Override
    public void onSliderPositionChanged(SliderView slider) {
        if (!isConnected) return;
        
        int power = (int)(slider.getPosition() * 100);
        
        try {
            if (slider == slider1) {
                ev3Connection.setMotorPower("A", power);
            } else if (slider == slider2) {
                ev3Connection.setMotorPower("D", power);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @Override
    public void onSensorChanged(SensorEvent event) {
        if (currentMode == ControllerView.ControlMode.GYRO && event.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
            SensorManager.getOrientation(rotationMatrix, orientationValues);
            
            float rx = orientationValues[2] * 2f; // Yaw
            float ry = orientationValues[1] * 2f; // Pitch
            
            rx = Math.max(-1f, Math.min(1f, rx));
            ry = Math.max(-1f, Math.min(1f, ry));
            
            controllerView.setPowerFromGyro(rx, ry);
        }
    }
    
    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // Not used
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        if (currentMode == ControllerView.ControlMode.GYRO) {
            enableGyroscope(true);
        }
    }
    
    @Override
    protected void onPause() {
        super.onPause();
        enableGyroscope(false);
        
        // Stop all motors when pausing
        if (isConnected && ev3Connection != null) {
            try {
                ev3Connection.stopMotors();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        disconnect();
    }
}
