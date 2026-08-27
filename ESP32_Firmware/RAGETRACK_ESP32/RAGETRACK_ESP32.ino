// ============================================================
// RAGETRACK_ESP32 - Main Firmware
// Chapter 3.13 - Battery Reading Added
// Cytron Hibiscus Sense ESP32
// Mounting: flat on tank, USB-C facing rear (toward seat)
// Convention: negative signed angle = RIGHT, positive = LEFT
// ============================================================

#include <Wire.h>
#include <MPU6050.h>
#include <Adafruit_GFX.h>
#include <Adafruit_SSD1306.h>
#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <BLE2902.h>

// ---- OLED Configuration ----
#define SCREEN_WIDTH  128
#define SCREEN_HEIGHT 64
#define OLED_RESET    -1
#define OLED_ADDRESS  0x3C

Adafruit_SSD1306 display(SCREEN_WIDTH, SCREEN_HEIGHT, &Wire, OLED_RESET);

// ---- MPU6050 ----
MPU6050 mpu;

// ---- BLE UUIDs ----
#define SERVICE_UUID        "12345678-1234-1234-1234-123456789012"
#define CHAR_UUID_SENSOR    "12345678-1234-1234-1234-123456789013"
#define CHAR_UUID_COMMAND   "12345678-1234-1234-1234-123456789014"

// ---- BLE Objects ----
BLEServer*         pServer      = nullptr;
BLECharacteristic* pSensorChar  = nullptr;
BLECharacteristic* pCommandChar = nullptr;

// ---- System State ----
bool bleConnected   = false;
bool isRecording    = false;
int  batteryPercent = 0;

// ---- Lean Angle ----
float leanAngleSigned  = 0.0;
float leanAngleDisplay = 0.0;

// ---- Battery ADC ----
#define BATTERY_PIN       34     // GPIO34 — input only, safe for ADC
#define BATTERY_SIMULATE  true   // Set to false when voltage divider is physically wired

// ============================================================
// BLE Server Callbacks
// ============================================================
class ServerCallbacks : public BLEServerCallbacks {
  void onConnect(BLEServer* pServer) override {
    bleConnected = true;
    Serial.println("BLE: Phone connected");
  }

  void onDisconnect(BLEServer* pServer) override {
    bleConnected = false;
    isRecording  = false;
    Serial.println("BLE: Phone disconnected — restarting advertising");
    BLEDevice::startAdvertising();
  }
};

// ============================================================
// BLE Command Callbacks
// ============================================================
class CommandCallbacks : public BLECharacteristicCallbacks {
  void onWrite(BLECharacteristic* pCharacteristic) override {
    String value = pCharacteristic->getValue().c_str();

    if (value == "START_RECORDING") {
      isRecording = true;
      Serial.println("Command received: START_RECORDING");
    } else if (value == "STOP_RECORDING") {
      isRecording = false;
      Serial.println("Command received: STOP_RECORDING");
    } else {
      Serial.print("Unknown command: ");
      Serial.println(value);
    }
  }
};

// ============================================================
// Initialize BLE
// ============================================================
void initBLE() {
  BLEDevice::init("RAGETRACK");
  pServer = BLEDevice::createServer();
  pServer->setCallbacks(new ServerCallbacks());

  BLEService* pService = pServer->createService(SERVICE_UUID);

  pSensorChar = pService->createCharacteristic(
    CHAR_UUID_SENSOR,
    BLECharacteristic::PROPERTY_NOTIFY
  );
  pSensorChar->addDescriptor(new BLE2902());

  pCommandChar = pService->createCharacteristic(
    CHAR_UUID_COMMAND,
    BLECharacteristic::PROPERTY_WRITE
  );
  pCommandChar->setCallbacks(new CommandCallbacks());

  pService->start();
  BLEAdvertising* pAdvertising = BLEDevice::getAdvertising();
  pAdvertising->addServiceUUID(SERVICE_UUID);
  pAdvertising->setScanResponse(true);
  BLEDevice::startAdvertising();

  Serial.println("BLE: Advertising as 'RAGETRACK'");
}

// ============================================================
// Read lean angle from MPU6050
// ============================================================
void readLeanAngle() {
  int16_t ax, ay, az, gx, gy, gz;
  mpu.getMotion6(&ax, &ay, &az, &gx, &gy, &gz);

  leanAngleSigned  = atan2((float)ax, (float)az) * 180.0 / PI;
  leanAngleDisplay = abs(leanAngleSigned);
}

// ============================================================
// Read battery percentage
// ============================================================
void readBattery() {
  if (BATTERY_SIMULATE) {
    // Simulation mode: cycle between 100% and 20% slowly for testing
    static int simBat = 100;
    static unsigned long lastBatUpdate = 0;
    if (millis() - lastBatUpdate > 5000) {  // Update every 5 seconds
      simBat -= 1;
      if (simBat < 20) simBat = 100;
      lastBatUpdate = millis();
    }
    batteryPercent = simBat;
  } else {
    // Real mode: read voltage from GPIO34 through voltage divider
    int raw = analogRead(BATTERY_PIN);        // 0–4095 (12-bit ADC)
    float voltage = (raw / 4095.0) * 3.3;    // Convert to voltage (0–3.3V)
    float battVoltage = voltage * 2.0;        // Undo the voltage divider (×2)

    // Map battery voltage to percentage
    // LiPo: 4.2V = 100%, 3.0V = 0%
    batteryPercent = (int)((battVoltage - 3.0) / (4.2 - 3.0) * 100.0);
    batteryPercent = constrain(batteryPercent, 0, 100);  // Clamp to 0–100%
  }
}

// ============================================================
// Send BLE data to Android
// Format: "signedAngle,battery,recording"
// Example: "23.5,87,0"
// ============================================================
void sendBLEData() {
  if (!bleConnected) return;

  String data = String(leanAngleSigned, 1) + "," +
                String(batteryPercent)     + "," +
                String(isRecording ? 1 : 0);

  pSensorChar->setValue(data.c_str());
  pSensorChar->notify();
}

// ============================================================
// Update OLED display
// ============================================================
void updateOLED() {
  display.clearDisplay();
  display.setTextSize(1);
  display.setTextColor(SSD1306_WHITE);

  display.setCursor(0, 0);
  display.println("RAGETRACK");

  display.setCursor(0, 10);
  display.println("ESP32 : OK");

  display.setCursor(0, 20);
  display.println(bleConnected ? "BLE   : OK" : "BLE   : WAIT");

  display.setCursor(0, 30);
  display.print("BAT   : ");
  display.print(batteryPercent);
  display.println("%");

  display.setCursor(0, 40);
  display.println(isRecording ? "REC   : ON" : "REC   : OFF");

  display.setCursor(0, 50);
  display.print("ANGLE : ");
  display.print((int)leanAngleDisplay);
  display.println(" deg");

  display.display();
}

// ============================================================
// Mirror dashboard to Serial Monitor
// ============================================================
void printSerialDashboard() {
  Serial.println("--------------------");
  Serial.println("RAGETRACK");
  Serial.println("ESP32 : OK");
  Serial.print("BLE   : "); Serial.println(bleConnected ? "OK" : "WAIT");
  Serial.print("BAT   : "); Serial.print(batteryPercent); Serial.println("%");
  Serial.print("REC   : "); Serial.println(isRecording ? "ON" : "OFF");
  Serial.print("ANGLE : "); Serial.print((int)leanAngleDisplay); Serial.println(" deg");
  Serial.print("(signed): "); Serial.println(leanAngleSigned, 1);
  Serial.println("--------------------");
}

// ============================================================
void setup() {
  Serial.begin(115200);
  delay(1000);
  Serial.println("RAGETRACK ESP32 - Booting...");

  Wire.begin();

  mpu.initialize();
  Serial.println(mpu.testConnection() ? "MPU6050 OK" : "MPU6050 FAILED");

  if (!display.begin(SSD1306_SWITCHCAPVCC, OLED_ADDRESS)) {
    Serial.println("OLED not connected - Serial Monitor only mode");
  } else {
    Serial.println("OLED OK");
  }

  initBLE();

  Serial.println("RAGETRACK ESP32 - Ready.");
}

// ============================================================
void loop() {
  readLeanAngle();
  readBattery();
  updateOLED();
  printSerialDashboard();
  sendBLEData();

  delay(200);
}
