package local.studio.light;

import java.util.Arrays;

class Check {
    public static void main(String[] args) {
        assert Light.hueAt(1, 0) == 0;
        assert Light.hueAt(-1, Math.sqrt(3)) == 120;
        assert Light.hueAt(-1, -Math.sqrt(3)) == 240;
        assert Light.hueAt(1, -0.001) == 0;
        assert Light.saturationAt(0, 0) == 0;
        assert Light.saturationAt(.3, .4) == 50;
        assert Light.saturationAt(1.1, 0) == 100;
        byte[] white = Light.broadcast(100, 5, true, false, 20, 5600, 210, 100);
        assert Arrays.equals(white, new byte[]{2,21,-6,-91,0,0,17,17,-85,-51,1,35,-66,-119,
                0,0,0,100,0,5,112,0,20});
        byte[] blue = Light.broadcast(100, 5, true, true, 20, 5600, 210, 100);
        assert Arrays.equals(Arrays.copyOfRange(blue,18,23), new byte[]{-28,5,0,-46,20});
        byte[] off = Light.broadcast(1, 0, false, true, 65, 9000, 359, 4);
        assert Arrays.equals(Arrays.copyOfRange(off,17,23), new byte[]{1,-124,0,1,103,0});
        System.out.println("Wheel and broadcast white, color and off frames passed");
    }
}
