package schoolProject.Knicks;

import schoolProject.Knicks.Models.Car;

/** Carries a successful scan result from the scan screen back to the admin table. */
public final class PlateScanSession {

    private static Car pendingCar;

    private PlateScanSession() {
    }

    public static void remember(Car car) {
        pendingCar = car;
    }

    public static Car consume() {
        Car car = pendingCar;
        pendingCar = null;
        return car;
    }
}
