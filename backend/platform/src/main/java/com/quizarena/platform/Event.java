package com.quizarena.platform;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;

public record Event(String eventId, String type, String gameId, JsonNode data) {
    public static Event of(String type, String gameId, Object data) {
        return new Event(UUID.randomUUID().toString(), type, gameId, Json.MAPPER.valueToTree(data));
    }

    public static Event parse(String json) {
        JsonNode node = Json.read(json);
        if (!node.hasNonNull("eventId") || !node.hasNonNull("type") || !node.hasNonNull("gameId")
                || !node.has("data")) {
            throw new IllegalArgumentException("Invalid event envelope");
        }
        return new Event(node.get("eventId").asText(), node.get("type").asText(),
                node.get("gameId").asText(), node.get("data"));
    }
}
