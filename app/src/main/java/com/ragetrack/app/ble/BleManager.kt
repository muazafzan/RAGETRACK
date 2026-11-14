package com.ragetrack.app.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

// BLE UUIDs — must match exactly what's in the ESP32 firmware
private val SERVICE_UUID     = UUID.fromString("12345678-1234-1234-1234-123456789012")
private val SENSOR_CHAR_UUID = UUID.fromString("12345678-1234-1234-1234-123456789013")
private val COMMAND_CHAR_UUID= UUID.fromString("12345678-1234-1234-1234-123456789014")
private val CCCD_UUID        = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

// Where the calibration offset is saved on the phone
private const val PREFS_NAME = "ragetrack_prefs"
private const val KEY_LEAN_OFFSET = "lean_offset"
private const val KEY_LEAN_INVERTED = "lean_inverted"

// Depends on which way the ESP32 is mounted in the casing.
// true  = flip left/right
// false = use the angle exactly as the ESP32 sends it (current setup)
private const val INVERT_LEAN_DIRECTION = false

// Data class holding the latest parsed sensor values from ESP32
data class SensorData(
    val leanAngleSigned: Float = 0.0f,  // Internal signed value (negative=RIGHT, positive=LEFT), calibrated
    val leanAngleDisplay: Float = 0.0f, // Absolute value for display
    val batteryPercent: Int = 0,
    val isRecording: Boolean = false
)

@SuppressLint("MissingPermission")
class BleManager(private val context: Context) {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val bluetoothAdapter = bluetoothManager.adapter
    private var bluetoothGatt: BluetoothGatt? = null
    private var commandCharacteristic: BluetoothGattCharacteristic? = null

    // Saved calibration offset (survives closing the app)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // If the direction setting changed since the offset was saved, that old offset no longer
    // matches the angles, so clear it once. The user just needs to calibrate again.
    init {
        if (prefs.getBoolean(KEY_LEAN_INVERTED, false) != INVERT_LEAN_DIRECTION) {
            prefs.edit()
                .putFloat(KEY_LEAN_OFFSET, 0f)
                .putBoolean(KEY_LEAN_INVERTED, INVERT_LEAN_DIRECTION)
                .apply()
        }
    }

    // Latest raw angle straight from the ESP32 (after the direction flip, before calibration)
    @Volatile private var lastRawSigned = 0f
    @Volatile private var hasRawReading = false

    // Observable state flows — the UI observes these
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected

    private val _sensorData = MutableStateFlow(SensorData())
    val sensorData: StateFlow<SensorData> = _sensorData

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning

    // Calibration offset in degrees. 0 = not calibrated.
    private val _calibrationOffset = MutableStateFlow(prefs.getFloat(KEY_LEAN_OFFSET, 0f))
    val calibrationOffset: StateFlow<Float> = _calibrationOffset

    // BLE scan callback — finds the ESP32 by name
    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device
            if (device.name == "RAGETRACK") {
                stopScan()
                connectToDevice(device)
            }
        }
    }

    // Start scanning for RAGETRACK BLE device
    fun startScan() {
        if (_isScanning.value) return
        _isScanning.value = true
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        bluetoothAdapter.bluetoothLeScanner?.startScan(null, settings, scanCallback)
    }

    // Stop scanning
    fun stopScan() {
        _isScanning.value = false
        bluetoothAdapter.bluetoothLeScanner?.stopScan(scanCallback)
    }

    // Connect to the ESP32
    private fun connectToDevice(device: BluetoothDevice) {
        bluetoothGatt = device.connectGatt(context, false, gattCallback)
    }

    // Disconnect from ESP32
    fun disconnect() {
        bluetoothGatt?.disconnect()
        bluetoothGatt?.close()
        bluetoothGatt = null
        _isConnected.value = false
        commandCharacteristic = null
        hasRawReading = false
    }

    // Send START_RECORDING or STOP_RECORDING command to ESP32
    fun sendCommand(command: String) {
        val char = commandCharacteristic ?: return
        char.value = command.toByteArray()
        bluetoothGatt?.writeCharacteristic(char)
    }

    // Take the current raw angle as the new "zero". Returns false if no reading has arrived yet.
    fun calibrate(): Boolean {
        if (!hasRawReading) return false
        val offset = lastRawSigned
        _calibrationOffset.value = offset
        prefs.edit().putFloat(KEY_LEAN_OFFSET, offset).apply()
        // Update the displayed value right away instead of waiting for the next packet
        _sensorData.value = _sensorData.value.copy(
            leanAngleSigned = 0f,
            leanAngleDisplay = 0f
        )
        return true
    }

    // Remove calibration and go back to raw angles
    fun resetCalibration() {
        _calibrationOffset.value = 0f
        prefs.edit().putFloat(KEY_LEAN_OFFSET, 0f).apply()
        if (hasRawReading) {
            _sensorData.value = _sensorData.value.copy(
                leanAngleSigned = lastRawSigned,
                leanAngleDisplay = Math.abs(lastRawSigned)
            )
        }
    }

    // GATT callbacks — handles connection events and incoming data
    private val gattCallback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    _isConnected.value = true
                    gatt.discoverServices()
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    _isConnected.value = false
                    commandCharacteristic = null
                    hasRawReading = false
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) return

            val service = gatt.getService(SERVICE_UUID) ?: return

            // Get command characteristic (for sending commands TO ESP32)
            commandCharacteristic = service.getCharacteristic(COMMAND_CHAR_UUID)

            // Enable notifications on sensor characteristic (for receiving data FROM ESP32)
            val sensorChar = service.getCharacteristic(SENSOR_CHAR_UUID) ?: return
            gatt.setCharacteristicNotification(sensorChar, true)
            val descriptor = sensorChar.getDescriptor(CCCD_UUID)
            descriptor?.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            gatt.writeDescriptor(descriptor)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (characteristic.uuid == SENSOR_CHAR_UUID) {
                val raw = characteristic.value?.toString(Charsets.UTF_8) ?: return
                parseSensorData(raw)
            }
        }
    }

    // Parse the incoming BLE data string from ESP32
    // Format: "signedAngle,battery,recording"
    // Example: "-23.5,87,0"
    private fun parseSensorData(raw: String) {
        try {
            val parts = raw.split(",")
            if (parts.size < 3) return

            // Flip left/right if the device is mounted the other way around
            val sign = if (INVERT_LEAN_DIRECTION) -1f else 1f
            val rawSigned = parts[0].trim().toFloat() * sign
            val battery   = parts[1].trim().toInt()
            val rec       = parts[2].trim() == "1"

            // Remember the raw value so calibrate() can use it
            lastRawSigned = rawSigned
            hasRawReading = true

            // Apply the calibration offset before the UI ever sees the angle
            val adjusted = rawSigned - _calibrationOffset.value

            _sensorData.value = SensorData(
                leanAngleSigned  = adjusted,
                leanAngleDisplay = Math.abs(adjusted),
                batteryPercent   = battery,
                isRecording      = rec
            )
        } catch (e: Exception) {
            // Ignore malformed packets
        }
    }
}