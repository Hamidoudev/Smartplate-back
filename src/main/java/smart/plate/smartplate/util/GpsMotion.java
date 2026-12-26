package smart.plate.smartplate.util;

import java.util.Random;

/** Déplacement simulé d'un véhicule : marche aléatoire à vitesse réaliste, confinée à une zone autour de Bamako. */
public final class GpsMotion {

    public static final double MIN_LAT = 12.55;
    public static final double MAX_LAT = 12.72;
    public static final double MIN_LON = -8.10;
    public static final double MAX_LON = -7.90;

    private static final double METERS_PER_DEGREE_LAT = 111_320.0;

    public record State(double lat, double lon, double heading, double speedKmh) {}

    private GpsMotion() {}

    public static State randomStart(Random rnd) {
        return new State(
                MIN_LAT + rnd.nextDouble() * (MAX_LAT - MIN_LAT),
                MIN_LON + rnd.nextDouble() * (MAX_LON - MIN_LON),
                rnd.nextDouble() * 360.0,
                15 + rnd.nextDouble() * 40);
    }

    public static State step(State s, double seconds, Random rnd) {
        double heading = ((s.heading() + rnd.nextGaussian() * 12 + 360) % 360 + 360) % 360;
        double speed = Math.max(0, Math.min(80, s.speedKmh() + rnd.nextGaussian() * 4));

        double meters = speed / 3.6 * seconds;
        double rad = Math.toRadians(heading);
        double lat = s.lat() + meters * Math.cos(rad) / METERS_PER_DEGREE_LAT;
        double lon = s.lon() + meters * Math.sin(rad) / (METERS_PER_DEGREE_LAT * Math.cos(Math.toRadians(s.lat())));

        if (lat < MIN_LAT || lat > MAX_LAT || lon < MIN_LON || lon > MAX_LON) {
            heading = (heading + 180) % 360;   // demi-tour à la limite de la zone
            lat = Math.max(MIN_LAT, Math.min(MAX_LAT, lat));
            lon = Math.max(MIN_LON, Math.min(MAX_LON, lon));
        }
        return new State(lat, lon, heading, speed);
    }
}
