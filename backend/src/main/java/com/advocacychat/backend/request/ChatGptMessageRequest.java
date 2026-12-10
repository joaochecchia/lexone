package com.advocacychat.backend.request;

public record ChatGptMessageRequest(String role, Object content) {}
