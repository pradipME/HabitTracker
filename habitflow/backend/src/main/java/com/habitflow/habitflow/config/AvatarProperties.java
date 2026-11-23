package com.habitflow.habitflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Filesystem storage settings for profile pictures. */
@ConfigurationProperties(prefix = "app.avatar")
public record AvatarProperties(String storageDir, long maxSizeBytes) {
}
