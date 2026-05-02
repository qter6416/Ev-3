package ca.tanas.remotev3;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import java.io.IOException;
import java.util.UUID;

/**
 * EV3 Bluetooth Connection Handler
 * Handles direct Bluetooth communication with LEGO EV3 brick
 */
public class Ev3Connection {
    
    private static final UUID EV3_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    
    private String address;
    private BluetoothSocket socket;
    private BluetoothDevice device;
    private boolean connected = false;
    
    public Ev3Connection(String address) {
        this.address = address;
    }
    
    public void connect() throws IOException {
        if (connected) return;
        
        device = BluetoothAdapter.getDefaultAdapter().getRemoteDevice(address);
        socket = device.createRfcommSocketToServiceRecord(EV3_UUID);
        
        BluetoothAdapter.getDefaultAdapter().cancelDiscovery();
        socket.connect();
        
        connected = true;
    }
    
    public void disconnect() throws IOException {
        if (!connected) return;
        
        try {
            stopMotors();
            if (socket != null) {
                socket.close();
            }
        } finally {
            connected = false;
            socket = null;
        }
    }
    
    public boolean isConnected() {
        return connected;
    }
    
    /**
     * Set motor power (-100 to 100)
     */
    public void setMotorPower(String port, int power) throws IOException {
        if (!connected || socket == null) return;
        
        // Clamp power value
        power = Math.max(-100, Math.min(100, power));
        
        // EV3 Direct Command for setting motor power
        byte[] command = buildMotorCommand(port, power);
        socket.getOutputStream().write(command);
        socket.getOutputStream().flush();
    }
    
    /**
     * Stop all motors
     */
    public void stopMotors() throws IOException {
        if (!connected || socket == null) return;
        
        // Stop all motors (A, B, C, D)
        setMotorPower("A", 0);
        setMotorPower("B", 0);
        setMotorPower("C", 0);
        setMotorPower("D", 0);
    }
    
    /**
     * Build EV3 Direct Command for motor control
     */
    private byte[] buildMotorCommand(String port, int power) {
        // Convert port letter to bitmask
        int portMask = getPortMask(port);
        
        // EV3 Direct Command format:
        // Header: Command type, message counter
        // Command: OpCode, Output Power, Ports, Mode, Regulation mode
        
        byte[] cmd = new byte[16];
        int idx = 0;
        
        // Message size (little endian)
        cmd[idx++] = (byte)(cmd.length - 2);
        cmd[idx++] = 0;
        
        // Message counter
        cmd[idx++] = 0;
        
        // Direct command no reply
        cmd[idx++] = (byte) 0x00;
        
        // Global and local sizes
        cmd[idx++] = 0;
        cmd[idx++] = 0;
        
        // opOUTPUT_POWER
        cmd[idx++] = (byte) 0xA4;
        
        // Layer (0 = local)
        cmd[idx++] = 0;
        
        // Ports mask
        cmd[idx++] = (byte) portMask;
        
        // Power (signed)
        cmd[idx++] = (byte) power;
        
        // Mode: Turn on power without regulation
        cmd[idx++] = 0x07;
        
        // Regulation mode: Off
        cmd[idx++] = 0x00;
        
        return cmd;
    }
    
    private int getPortMask(String port) {
        switch (port.toUpperCase()) {
            case "A": return 0x01;
            case "B": return 0x02;
            case "C": return 0x04;
            case "D": return 0x08;
            default: return 0x0F; // All ports
        }
    }
}
