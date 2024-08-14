#include "Wire.h"             // handling I2C connection
#include "SD.h"               // handling microSD card functioning
#include "SPI.h"              // define the microSD card pins on ESP32
#include "RTClib.h"           // handling DS3231 functioning
#include <DateConvL.h>        // convert date and time to Persian calander
#include <BluetoothSerial.h>  // bluetooth functioning library
#include <WiFi.h>             // wifi functioning library
#include "esp_adc_cal.h"      // adc handling library for Voltage_current reading
#include "stdlib.h"           // handling some mathematical functions
#include "cmath"              // handling some mathematical functions

#define REASSIGN_PINS

BluetoothSerial SerialBT;
RTC_DS3231 rtc;
DateConvL dateC;

// <-----Define new GPIOs for the microSD----->
int sck = 18; int miso = 13;  int mosi = 14;  int cs = 5;

// <-----------Global Declarations.----------->
uint16_t current_year, current_month, current_day;
char daysOfTheWeek[7][12] = { "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday" };
char const *date = __DATE__;
char s_month[5];
int _month, _day, _year;
static const char month_names[] = "JanFebMarAprMayJunJulAugSepOctNovDec";
char logFileName[32];
const char *delimiterMessage = "<END_MESSAGE_LOG>";
unsigned long long previousMillis_SD = 0;  // Store the last time the SD function was run       -------------------------------------------------------------------------------------------------
unsigned long long previousMillis_BL = 0;  // Store the last time the BL function was run      |         About 19.7% of the data falls within ±0.25 standard deviations from the mean.           |
const long interval_SD = 10000;            // SD Interval in milliseconds (10 second 0.5Hz)    |         About 38.3% of the data falls within ±0.50 standard deviations from the mean.           |
const long interval_BL = 125;              // BL Interval in milliseconds (0.125 second 8Hz)   |         About 68.0% of the data falls within ±1.00 standard deviations from the mean.           |
int counter = 0;                           // loop counter                                     |         About 95.0% of the data falls within ±2.00 standard deviations from the mean.           |
unsigned long long currentMillis = 0;      // Get the current time                             |         About 99.7% of the data falls within ±3.00 standard deviations from the mean.           |
float Voltage_current = 7.0000f;           // Voltage_current initialising                      -------------------------------------------------------------------------------------------------
float Voltage_history = 7.0000f;           // Voltage_history initialising
float first_derivative = 0.0000f;
float second_derivative = 0.0000f;
int AN_In1 = 33;                           // GPIO 33 is Now Analogue Input 1
const float correction_factor = 1;         // the factor obtained from comparison of the read Voltage_current and a precise multimeter (0.9876)
const float stddev_threshold = 0.15;       // Threshold in terms of standard deviations, lower value for higher noise rejection
const int Vref = 1058;                     // Vref obtained from the ADC efuse value (another program)
const int Avg_Number = 500;                // the number of the readings from the Voltage_current divider
unsigned long long endMillis = 0;       
int loopTime = 0;
const float R_1 = 9.838;                   // Resistor R1 in kilo-Ohms
const float R_2 = 1.467;                   // Resistor R2 in kilo-Ohms
const float Voltage_threshold = 0.05;      // The acceptable threshold for difference in voltage so the device doesn't send it via Bluetooth
const int logBufferSize = 128;             // The size of the log buffer
char logMessage[logBufferSize];            // The logMessage to store data in it, usefull for SD and BL both

void firstDerivative(float currentVoltage, float historyVoltage, time currentVoltageTime, time historyVoltageTime){
  currentVoltageTime = currentVoltageTime.toUnixTime();
  historyVoltageTime = historyVoltageTime.toUnixTime();
  float first_derivative = (float)(currentVoltage - historyVoltage) / (currentVoltageTime - historyVoltageTime);
  Serial.print("first derivative is:  ");
  Serial.println(first_derivative);
}

void log_Message(float voltage, char* buffer, size_t bufferSize) {
    // Get temperature from DS3231
    float temperature = rtc.getTemperature();

    // Get the current date and time from the RTC
    DateTime now = rtc.now();
    int current_year = now.year();
    int current_month = now.month();
    int current_day = now.day();

    // Convert the date to the Shamsi calendar
    dateC.ToShamsi(current_year, current_month, current_day);

    // Format the log message
    snprintf(buffer, bufferSize, "%04d/%02d/%02d %02d:%02d:%02d Temperature: %.2f C Voltage: %.2f V\n",
             dateC.global_year, dateC.global_month, dateC.global_day,
             now.hour(), now.minute(), now.second(), temperature, voltage);
}

void Voltage_differentiator(){
  if (Voltage_history == 0) {
    Voltage_history = Voltage_current;
    log_Message(Voltage_current, logMessage, sizeof(logMessage));
  } else {
    if (abs(Voltage_history - Voltage_current) >= Voltage_threshold) {
      Voltage_history = Voltage_current;
      Serial.println("some changes in Voltage has detected");
      log_Message(Voltage_current, logMessage, sizeof(logMessage));
    } else {
      // Serial.println("No changes in Voltage has detected");
      log_Message(Voltage_history, logMessage, sizeof(logMessage));
    }
  }
}

void BLSend() {
  SerialBT.write((uint8_t *)logMessage, strlen(logMessage));
  SerialBT.write((uint8_t *)delimiterMessage, strlen(delimiterMessage));
  SerialBT.flush();
}

uint32_t readADC_Cal(int ADC_Raw) {
  esp_adc_cal_characteristics_t adc_chars;

  esp_adc_cal_characterize(ADC_UNIT_1, ADC_ATTEN_DB_12, ADC_WIDTH_BIT_12, Vref, &adc_chars);
  return (esp_adc_cal_raw_to_voltage(ADC_Raw, &adc_chars));
}

int compare(const void *a, const void *b) {
  return (*(int *)a - *(int *)b);
}

float Average_Read(int len) {
  int readings[len];
  int sum = 0;
  float mean = 0.0f;
  float stddev = 0.0f;
  float result = 0.0f;
  int valid_count = 0;

  // Serial.println("Readings are:"); // Read the sensor values
  for (int i = 0; i < len; i++) {
    readings[i] = analogRead(AN_In1);
    // Serial.print("  -");
    // Serial.print(i);
    // Serial.print("  -");
    // Serial.println(readings[i]);
  }

  // Calculate the mean of the readings
  for (int i = 0; i < len; i++) {
    sum += readings[i];
  }
  mean = (float)sum / len;

  // Calculate the standard deviation
  sum = 0;  // Reset sum to reuse it for standard deviation calculation
  for (int i = 0; i < len; i++) {
    sum += pow(readings[i] - mean, 2);
  }
  stddev = sqrt((float)sum / len);

  // Exclude readings outside the stddev_threshold
  sum = 0;  // Reset sum to reuse it for valid readings sum
  // Serial.println("Valid readings are:");
  for (int i = 0; i < len; i++) {
    if (fabs(readings[i] - mean) <= stddev_threshold * stddev) {
      sum += readings[i];
      valid_count++;
      // Serial.print("  -");
      // Serial.print(i);
      // Serial.print("  -");
      // Serial.println(readings[i]);
    }
  }

  // Calculate the average of valid readings
  if (valid_count > 0) {
    result = (float)sum / valid_count;
    result *= correction_factor;
  }

  return result;
}

float vDivCalculator(float Vin) {
  float Vout = 0.0f;
  Vout = Vin * ((R_1 + R_2) / (R_2));
  return Vout;
}

void writeFile(fs::FS &fs, const char *path, const char *message) {
  File file = fs.open(path, FILE_WRITE);
  if (!file) {
    return;
  }
  file.print(message);
  file.close();
}

void appendFile(fs::FS &fs, const char *path, const char *message) {
  File file = fs.open(path, FILE_APPEND);
  if (!file) {
    return;
  }
  file.print(message);
  file.close();
}

void setup() {
  Serial.begin(115200);
  while (!Serial)
    ;  // wait until serial comes up on Arduino Leonardo or MKR WiFi 1010
  Wire.begin();
  if (!rtc.begin()) {
    while (1) delay(10);
  }

  if (rtc.lostPower()) {
    rtc.adjust(DateTime(F(__DATE__), F(__TIME__)));
  }

  #ifdef REASSIGN_PINS
    SPI.begin(sck, miso, mosi, cs);
    if (!SD.begin(cs)) {
  #else
    if (!SD.begin()) {
  #endif
      return;
    }
  uint8_t cardType = SD.cardType();
  if (cardType == CARD_NONE) {
    return;
  }

  // Get the current date and time from the RTC
  DateTime now = rtc.now();
  current_year = now.year();
  current_month = now.month();
  current_day = now.day();

  //current_month = ((strstr(month_names, s_month) - month_names) / 3) + 1;
  dateC.ToShamsi(current_year, current_month, current_day);

  snprintf(logFileName, sizeof(logFileName), "/log_%04d%02d%02d_%02d%02d%02d.txt",
           dateC.global_year, dateC.global_month, dateC.global_day,
           now.hour(), now.minute(), now.second());

  writeFile(SD, logFileName, "Log Start\n");

  SerialBT.begin("Voltage_current");  // Name of your Bluetooth device

  // Disconnect from any connected Wi-Fi networks
  WiFi.disconnect(true);

  // Disable the Wi-Fi module
  WiFi.mode(WIFI_OFF);

  // Confirm Wi-Fi is off
  if (WiFi.getMode() == WIFI_OFF) {
    Serial.println("Wi-Fi is now disabled.");
  } else {
    Serial.println("Failed to disable Wi-Fi.");
  }
}

void loop() {

  currentMillis = millis();

  Voltage_current = Average_Read(Avg_Number);         //function for read Avg_number times and return the average value
  Voltage_current = readADC_Cal(Voltage_current);     //function for calibrate the value obtaind from previous function
  Voltage_current = vDivCalculator(Voltage_current);  //calculate the Vs from the Voltage_current divider Resistors of known values R_1, R_2
  Voltage_current = (float)Voltage_current / 1000;    //convert mV to V

  if (currentMillis - previousMillis_SD >= interval_SD && counter > 80) {
    // Save the last time the function was run
    previousMillis_SD = currentMillis;

    // Call your function
    appendFile(SD, logFileName, logMessage);
    // checkSDCard();
    Serial.println("");
    Serial.print("the counter is:   ->  ");
    Serial.print(counter);
    Serial.println("");
    counter = 0;
  }

  if (SerialBT.available()) {
    uint8_t buffer[2048];
    int bytesRead = SerialBT.readBytesUntil('\n', buffer, sizeof(buffer));
    if (bytesRead > 0) {
      buffer[bytesRead] = '\0';  // Null terminate the string
      String incomingString = String((char *)buffer);
      Serial.print("Received String: ");
      Serial.println(incomingString);
    } else {
      Serial.print("No data read  ");
    }
  }

  Voltage_differentiator();                           // Finds if the Voltage changes or not

  if(currentMillis - previousMillis_BL >= interval_BL && counter > 20){
    previousMillis_BL = currentMillis;
    BLSend();
    Serial.print("the log is: ");
    Serial.println(logMessage);
  }

  counter += 1;
}