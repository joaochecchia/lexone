package com.advocacychat.backend.request;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ChatGptRequest(
        String model,
        String instructions,
        List<ChatGptMessageRequest> input,
        List<ChatGptToolRequest> tools,
        @JsonProperty("tool_choice")
        String toolChoice
) {}
