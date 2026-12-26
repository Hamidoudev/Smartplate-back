package smart.plate.smartplate.util;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import org.junit.jupiter.api.Test;

class GpsMotionTest {

    @Test
    void lePointDepartEstDansLaZone() {
        Random rnd = new Random(1);
        for (int i = 0; i < 1000; i++) {
            GpsMotion.State s = GpsMotion.randomStart(rnd);
            assertTrue(s.lat() >= GpsMotion.MIN_LAT && s.lat() <= GpsMotion.MAX_LAT);
            assertTrue(s.lon() >= GpsMotion.MIN_LON && s.lon() <= GpsMotion.MAX_LON);
        }
    }

    @Test
    void levehiculeResteDansLaZoneSurDeLongsTrajets() {
        Random rnd = new Random(42);
        GpsMotion.State s = GpsMotion.randomStart(rnd);
        for (int i = 0; i < 20_000; i++) {
            s = GpsMotion.step(s, 10, rnd);
            assertTrue(s.lat() >= GpsMotion.MIN_LAT && s.lat() <= GpsMotion.MAX_LAT);
            assertTrue(s.lon() >= GpsMotion.MIN_LON && s.lon() <= GpsMotion.MAX_LON);
            assertTrue(s.speedKmh() >= 0 && s.speedKmh() <= 80);
        }
    }

    @Test
    void laDistanceParPasEstCoherenteAvecLaVitesse() {
        Random rnd = new Random(7);
        GpsMotion.State s = new GpsMotion.State(12.64, -8.00, 90, 36);   // 36 km/h = 10 m/s
        GpsMotion.State n = GpsMotion.step(s, 10, rnd);
        double dLatM = (n.lat() - s.lat()) * 111_320.0;
        double dLonM = (n.lon() - s.lon()) * 111_320.0 * Math.cos(Math.toRadians(s.lat()));
        double meters = Math.hypot(dLatM, dLonM);
        assertTrue(meters > 20 && meters < 200, "distance = " + meters);
    }
}
