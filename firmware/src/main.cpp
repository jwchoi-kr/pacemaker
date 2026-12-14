#include <Arduino.h>
#include <BLEDevice.h>
#include <BLEAdvertising.h>
#include "beacon_config.h"
#include "ibeacon_payload.h"

void setup() {
    Serial.begin(115200);
    // Do not wait for Serial: the beacon must boot on a standalone USB charger.
    BLEDevice::init("");
    BLEDevice::setPower(config::TX_POWER, ESP_BLE_PWR_TYPE_ADV);

    const auto payload = makeIBeaconPayload(
        config::UUID, config::MAJOR, config::MINOR, config::MEASURED_POWER);
    BLEAdvertisementData data;
    data.setFlags(0x06); // General discoverable, BR/EDR not supported.
    data.setManufacturerData(std::string(
        reinterpret_cast<const char*>(payload.data()), payload.size()));

    auto* advertising = BLEDevice::getAdvertising();
    advertising->setAdvertisementType(ADV_TYPE_NONCONN_IND);
    advertising->setScanResponse(false);
    advertising->setMinInterval(config::INTERVAL_UNITS);
    advertising->setMaxInterval(config::INTERVAL_UNITS);
    advertising->setAdvertisementData(data);
    advertising->start();

    Serial.println("Shower Helper: iBeacon advertising requested (check radio with a scanner).");
    Serial.print("UUID: ");
    for (unsigned i = 0; i < config::UUID.size(); ++i) {
        if (i == 4 || i == 6 || i == 8 || i == 10) Serial.print('-');
        Serial.printf("%02x", config::UUID[i]);
    }
    Serial.printf("\nMajor: %u Minor: %u Interval: %u ms\n",
                  config::MAJOR, config::MINOR, config::INTERVAL_MS);
}

void loop() {
    delay(1000); // BLE controller keeps advertising; no Wi-Fi or connection needed.
}
