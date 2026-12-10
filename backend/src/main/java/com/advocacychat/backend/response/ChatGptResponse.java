package com.advocacychat.backend.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record ChatGptResponse(
        String id,
        String object,
        long created,
        String model,
        @JsonProperty("output_text")
        String outputText,
        List<Output> output
) {

    public record Output(
            String type,
            String role,
            List<Content> content
    ) {}

    public record Content(
            String type,
            String text,
            List<Annotation> annotations
    ) {}

    public record Annotation(
            String type,
            String url,
            String title,
            @JsonProperty("start_index")
            Integer startIndex,
            @JsonProperty("end_index")
            Integer endIndex
    ) {}
}
