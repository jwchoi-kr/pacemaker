#pragma once
#include <array>
#include <cstdint>

// iBeacon manufacturer data: Apple ID (LE), type/length, UUID, major/minor (BE), RSSI.
inline std::array<uint8_t, 25> makeIBeaconPayload(
    const std::array<uint8_t, 16>& uuid, uint16_t major, uint16_t minor,
    int8_t measuredPower) {
    std::array<uint8_t, 25> result{};
    result[0] = 0x4c;
    result[1] = 0x00;
    result[2] = 0x02;
    result[3] = 0x15;
    for (unsigned i = 0; i < uuid.size(); ++i) result[4 + i] = uuid[i];
    result[20] = static_cast<uint8_t>(major >> 8);
    result[21] = static_cast<uint8_t>(major);
    result[22] = static_cast<uint8_t>(minor >> 8);
    result[23] = static_cast<uint8_t>(minor);
    result[24] = static_cast<uint8_t>(measuredPower);
    return result;
}
