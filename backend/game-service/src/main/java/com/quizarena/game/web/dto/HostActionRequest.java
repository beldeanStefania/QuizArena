package com.quizarena.game.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record HostActionRequest(@JsonProperty("host_id") String hostId) {
}
