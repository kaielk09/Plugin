package pl.code321.playercheatsstats.model;

public record CategoryScore(Category category, int score, int confidence, long observations, int evidenceCount) {
}