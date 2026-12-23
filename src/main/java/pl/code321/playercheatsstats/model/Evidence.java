package pl.code321.playercheatsstats.model;

import java.util.UUID;

public record Evidence(long id, UUID uuid, long time, AnomalyType type, double severity, double quality,
                       String context, double impact) {
    public Category category() {
        return type.category();
    }
}