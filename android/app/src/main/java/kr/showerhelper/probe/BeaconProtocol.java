package kr.showerhelper.probe;

final class BeaconProtocol {
    static final int COMPANY = 0x004c;
    static final String UUID = "c7d22a75-0e78-4b3a-94f0-110aa03ab81d";
    // Android strips the two-byte company identifier from manufacturer data.
    private static final byte[] ID = {
        0x02,0x15,(byte)0xc7,(byte)0xd2,0x2a,0x75,0x0e,0x78,0x4b,0x3a,
        (byte)0x94,(byte)0xf0,0x11,0x0a,(byte)0xa0,0x3a,(byte)0xb8,0x1d,
        0x00,0x01,0x00,0x01
    };
    static byte[] filter() { return ID.clone(); }
    static boolean matches(byte[] data) {
        if (data == null || data.length != 23) return false;
        for (int i = 0; i < ID.length; i++) if (data[i] != ID[i]) return false;
        return true;
    }
}
