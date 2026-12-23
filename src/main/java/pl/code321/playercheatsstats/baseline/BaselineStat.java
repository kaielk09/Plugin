package pl.code321.playercheatsstats.baseline;

/** Welford running mean and variance. */
public record BaselineStat(long n, double mean, double m2) {
    public static final BaselineStat EMPTY = new BaselineStat(0, 0, 0);
    public static final int MIN_SAMPLES = 30;

    public BaselineStat add(double value) {
        long count = n + 1;
        double delta = value - mean;
        double newMean = mean + delta / count;
        return new BaselineStat(count, newMean, m2 + delta * (value - newMean));
    }

    /** Zero until enough history exists, so new players are never judged by it. */
    public double zScore(double value) {
        if (n < MIN_SAMPLES) return 0;
        // Floor keeps a very steady history from turning tiny changes into huge scores.
        double deviation = Math.max(Math.sqrt(m2 / (n - 1)), Math.max(1, mean * 0.25));
        return (value - mean) / deviation;
    }
}