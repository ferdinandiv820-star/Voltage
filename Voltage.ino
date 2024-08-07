#include "Wire.h"             // handling I2C connection
#include "SD.h"               // handling microSD card functioning
#include "SPI.h"              // define the microSD card pins on ESP32
#include "RTClib.h"           // handling DS3231 functioning
#include <DateConvL.h>        // convert date and time to Persian calander
#include <BluetoothSerial.h>  // bluetooth functioning library
#include <WiFi.h>             // wifi functioning library
#include "esp_adc_cal.h"      // adc handling library for voltage reading
#include "stdlib.h"           // handling some mathematical functions
#include "cmath"              // handling some mathematical functions

#define REASSIGN_PINS

BluetoothSerial SerialBT;
RTC_DS3231 rtc;
DateConvL dateC;

int sck = 18; int miso = 13; int mosi = 14; int cs = 5; //define new GPIOs for the microSD
uint16_t current_year, current_month, current_day;
char daysOfTheWeek[7][12] = { "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday" };
char const *date = __DATE__;
char s_month[5];
int _month, _day, _year;
static const char month_names[] = "JanFebMarAprMayJunJulAugSepOctNovDec";
char logFileName[32];
const char *delimiterMessage = "<END_MESSAGE_LOG>";
unsigned long long previousMillis_1 = 0;// Store the last time the function was run
unsigned long long previousMillis_2 = 0;// Store the last time the function was run
const long interval_1 = 10000;          // Interval in milliseconds (10 second 0.5Hz)
const long interval_2 = 125;            // Interval in milliseconds (0.125 second 8Hz)
int counter = 0;                        // loop counter
unsigned long long currentMillis = 0;   // Get the current time
float Voltage = 7.0000f;                // voltage initialising
int AN_In1 = 33;                        // GPIO 33 is Now Analogue Input 1
const float correction_factor = 1;      // the factor obtained from comparison of the read voltage and a precise multimeter (0.9876)
const float stddev_threshold = 0.10;    // Threshold in terms of standard deviations, lower value for higher noise rejection
//   ----------------------------------------------------------------------------------------------------
//  |         About 19.7% of the data falls within ±0.25 standard deviations from the mean.               |
//  |         About 38.3% of the data falls within ±0.50 standard deviations from the mean.               |
//  |         About 68.0% of the data falls within ±1.00 standard deviations from the mean.               |
//  |         About 95.0% of the data falls within ±2.00 standard deviations from the mean.               |
//  |         About 99.7% of the data falls within ±3.00 standard deviations from the mean.               |
//   ----------------------------------------------------------------------------------------------------
const int Vref = 1058;                  // Vref obtained from the ADC efuse value (another program)
const int Avg_Number = 500;             // the number of the readings from the voltage divider
unsigned long long endMillis = 0;
int loopTime = 0;

uint32_t readADC_Cal(int ADC_Raw){
  esp_adc_cal_characteristics_t adc_chars;
  
  esp_adc_cal_characterize(ADC_UNIT_1, ADC_ATTEN_DB_12, ADC_WIDTH_BIT_12, Vref, &adc_chars);
  return(esp_adc_cal_raw_to_voltage(ADC_Raw, &adc_chars));
}

// Comparison function for qsort
int compare(const void *a, const void *b) {
    return (*(int*)a - *(int*)b);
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
  sum = 0; // Reset sum to reuse it for standard deviation calculation
  for (int i = 0; i < len; i++) {
    sum += pow(readings[i] - mean, 2);
  }
  stddev = sqrt((float)sum / len);

  // Exclude readings outside the stddev_threshold
  sum = 0; // Reset sum to reuse it for valid readings sum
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

float vDivCalculator (float Vin){
  float Vout = 0.0f;
  const float R_1 = 9.838; // Resistor R1 in kilo-ohms
  const float R_2 = 1.467; // Resistor R2 in kilo-ohms

  Vout = Vin * ((R_1 + R_2) / (R_2));
  return Vout;
}

// void checkSDCard() {
//   File file = SD.open(logFileName);
//   if (!file) {
//     Serial.println("Failed to open log file");
//     return;
//   }

//   Serial.print("Reading last line of log file:");
//   Serial.println(logFileName);

//   if (file.size() > 0) {           //if the file has any content
//     file.seek(file.size() - 1);    // find the last byte of the file
//     while (file.position() > 0) {  //finding the first content of the last line
//       file.seek(file.position() - 1);
//       if (file.read() == '\n') {
//         break;
//       }
//       file.seek(file.position() - 1);
//     }
//     while (file.available()) {
//       Serial.write(file.read());
//     }
//   } else {
//     Serial.println("Log file is empty");
//   }
//   file.close();
// }

// String readFile(fs::FS &fs, const char *path) {
//   File file = fs.open(path);
//   String data = "";

//   if (!file) {
//     Serial.println("Failed to open log file for reading.");
//     return data;
//   }

//   std::vector<String> lines;

//   // Read the file line by line
//   while (file.available()) {
//     String line = file.readStringUntil('\n');
//     lines.push_back(line);  // Store each line
//   }

//   file.close();

//   // If there are more than MAX_LINES, only keep the last MAX_LINES
//   if (lines.size() > 100) {
//     lines.erase(lines.begin(), lines.end() - 100);
//   }

//   // Reconstruct the data string from the lines
//   for (const auto &line : lines) {
//     data += line + "\n";
//   }

//   return data;
// }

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

// void listDir(fs::FS &fs, const char *dirname, uint8_t levels) {
//   File root = fs.open(dirname);
//   if (!root || !root.isDirectory()) {
//     return;
//   }
//   File file = root.openNextFile();
//   while (file) {
//     if (file.isDirectory()) {
//       if (levels) {
//         listDir(fs, file.path(), levels - 1);
//       }
//     }
//     file = root.openNextFile();
//   }
// }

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

  SerialBT.begin("Voltage");  // Name of your Bluetooth device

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

  char logMessage[128];
  float temperature = rtc.getTemperature(); //get the temperature from DS3231
  Voltage = Average_Read(Avg_Number);       //function for read Avg_number times and return the average value
  Voltage = readADC_Cal(Voltage);           //function for calibrate the value obtaind from previous function
  Voltage = vDivCalculator(Voltage);        //calculate the Vs from the voltage divider Resistors of known values R_1, R_2
  Voltage = (float)Voltage / 1000;          //convert mV to V

    // Get the current date and time from the RTC
    DateTime now = rtc.now();
    current_year = now.year();
    current_month = now.month();
    current_day = now.day();

    //Convert the date to the Shamsi calendar
    dateC.ToShamsi(current_year, current_month, current_day);

    snprintf(logMessage, sizeof(logMessage), "%04d/%02d/%02d %02d:%02d:%02d Temperature: %.2f C Voltage: %.2f V\n",
            dateC.global_year, dateC.global_month, dateC.global_day,
            now.hour(), now.minute(), now.second(), temperature, Voltage);

  if (currentMillis - previousMillis_1 >= interval_1 && counter > 80) {
    // Save the last time the function was run
    previousMillis_1 = currentMillis;

    // Call your function
    appendFile(SD, logFileName, logMessage);
    // checkSDCard();
    Serial.println("");
    Serial.print("the counter is:   ->  ");
    Serial.print(counter);
    Serial.println("");
    counter = 0;
  }

  if (SerialBT.available()){
    String incomingString = SerialBT.readString();
    Serial.print("Received String: ");
    Serial.println(incomingString);
  }

  if(currentMillis - previousMillis_2 >= interval_2 && counter > 20){
    previousMillis_2 = currentMillis;
    //Send the log message over Bluetooth
    SerialBT.write((uint8_t *)logMessage, strlen(logMessage));
    SerialBT.write((uint8_t *)delimiterMessage, strlen(delimiterMessage));
    SerialBT.flush();
    // Serial.println("  ");
    // Serial.print("Voltage:  ->");Serial.print(Voltage);
    // Serial.println("  ");
  }
  counter +=1;
  endMillis = millis();
  loopTime = endMillis - currentMillis;
  
  if((counter % 15) == 0){
    Serial.print(loopTime);
    Serial.println("  ");
  }else{
    Serial.print(loopTime);
    Serial.print("  ");
  }

  Serial.flush();
}