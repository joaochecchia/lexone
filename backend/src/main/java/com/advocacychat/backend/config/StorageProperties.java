package com.advocacychat.backend.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "storage.s3")
public class StorageProperties {

    private String bucket = "advocacy-chat-attachments";
    private String region = "us-east-1";
    private String endpoint;
    private String accessKey;
    private String secretKey;
    private boolean pathStyleAccess = true;
    private boolean createBucket = true;
    private long maxFileSizeBytes = 10 * 1024 * 1024;
    private int maxFiles = 5;
    private int imageAnalysisTimeoutSeconds = 45;
}
