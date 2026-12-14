#pragma once
#include <array>
#include <cstdint>
#include <esp_gap_ble_api.h>

namespace config {
// Public, fixed identity. Android must match UUID + major + minor, not the MAC.
constexpr std::array<uint8_t, 16> UUID = {
    0xc7,0xd2,0x2a,0x75,0x0e,0x78,0x4b,0x3a,
    0x94,0xf0,0x11,0x0a,0xa0,0x3a,0xb8,0x1d
};
constexpr uint16_t MAJOR = 1;
constexpr uint16_t MINOR = 1;
constexpr uint16_t INTERVAL_MS = 500;
// Advertising interval units are 0.625ms. Actual events include BLE random delay.
constexpr uint16_t INTERVAL_UNITS = INTERVAL_MS * 8 / 5;
static_assert(INTERVAL_UNITS >= 0x00a0 && INTERVAL_UNITS <= 0x4000,
              "Non-connectable advertising interval outside supported range");
constexpr esp_power_level_t TX_POWER = ESP_PWR_LVL_N0; // 0 dBm; try N3/N6 to reduce.
constexpr int8_t MEASURED_POWER = -59; // Placeholder RSSI at 1m, NOT transmit power.
}
