package ca.maajala.transitpulse.delay;

/**
 * How a delay compares to the on-time window. Uses the common transit definition of
 * "on time": no more than 1 minute early and no more than 5 minutes late.
 */
public enum Punctuality {
    EARLY,
    ON_TIME,
    LATE;

    /** Most seconds early a vehicle can be and still count as on time. */
    public static final int MAX_EARLY_SECONDS = 60;

    /** Most seconds late a vehicle can be and still count as on time. */
    public static final int MAX_LATE_SECONDS = 300;

    public static Punctuality of(int delaySeconds) {
        if (delaySeconds < -MAX_EARLY_SECONDS) {
            return EARLY;
        }
        if (delaySeconds > MAX_LATE_SECONDS) {
            return LATE;
        }
        return ON_TIME;
    }
}
