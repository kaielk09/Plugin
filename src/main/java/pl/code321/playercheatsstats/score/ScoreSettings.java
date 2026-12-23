package pl.code321.playercheatsstats.score;

public record ScoreSettings(double halfLifeDays, double saturation, double repeatFactor,
                            double confidenceObservations) {
}