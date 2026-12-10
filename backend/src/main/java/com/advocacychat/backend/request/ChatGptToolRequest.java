package com.advocacychat.backend.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ChatGptToolRequest(
        String type,
        @JsonProperty("search_context_size")
        String searchContextSize
) {}
