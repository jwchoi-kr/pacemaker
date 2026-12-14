package kr.showerhelper.probe;

public class BeaconProtocolTest {
    public static void main(String[] args) {
        byte[] good = java.util.HexFormat.of().parseHex(
            "0215c7d22a750e784b3a94f0110aa03ab81d00010001c5");
        check(BeaconProtocol.matches(good), "real firmware payload");
        check(!BeaconProtocol.matches(null), "missing data");
        check(!BeaconProtocol.matches(new byte[22]), "truncated");
        good[2] ^= 1;
        check(!BeaconProtocol.matches(good), "different UUID");
        good[2] ^= 1; good[21] = 2;
        check(!BeaconProtocol.matches(good), "different minor");
        good[21] = 1; good[22] = -70;
        check(BeaconProtocol.matches(good), "calibration independent identity");
        System.out.println("Beacon protocol tests passed");
    }
    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }
}
