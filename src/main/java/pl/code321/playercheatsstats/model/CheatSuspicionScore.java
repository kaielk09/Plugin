package pl.code321.playercheatsstats.model;

import java.util.Map;

public record CheatSuspicionScore(int score, int confidence, long observations, long calculatedAt,
                                  Map<Category, CategoryScore> categories) {
}