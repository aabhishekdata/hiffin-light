package local.studio.light;

import java.nio.ByteBuffer;

final class Light {
    static final int MANUFACTURER = 0xffff;

    static byte[] broadcast(int channel, int group, boolean on, boolean color,
                            int power, int kelvin, int hue, int saturation) {
        if (channel < 1 || channel > 100 || group < 0 || group > 5)
            throw new IllegalArgumentException("Invalid light address");
        // Group A is zero. The top bit selects HSI. CCT occupies bits 9–15.
        int major = group;
        if (color) major |= 0x8000 | (saturation << 8);
        int minor = color ? hue : (kelvin / 100) << 9;
        return ByteBuffer.allocate(23)
                .putShort((short) 0x0215)
                .putLong(0xfaa500001111abcdL)
                .putInt(0x0123be89)
                .putInt(channel)
                .putShort((short) major)
                .putShort((short) minor)
                .put((byte) (on ? power : 0))
                .array();
    }

    static int hueAt(double x, double y) {
        return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(y, x))), 360);
    }

    static int saturationAt(double x, double y) {
        return (int) Math.round(100 * Math.min(1, Math.hypot(x, y)));
    }
}
