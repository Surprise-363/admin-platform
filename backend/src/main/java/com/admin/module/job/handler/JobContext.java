package com.admin.module.job.handler;

import java.util.Map;
import java.util.function.Consumer;

public record JobContext(Long jobId, String jobName, Map<String, Object> params,
                         int shardIndex, int shardTotal, Consumer<String> logger) {

    public void log(String message) {
        logger.accept(message);
    }

    public String param(String key, String defaultValue) {
        Object value = params.get(key);
        return value == null ? defaultValue : String.valueOf(value);
    }

    public int intParam(String key, int defaultValue) {
        Object value = params.get(key);
        if (value instanceof Number n) {
            return n.intValue();
        }
        try {
            return value == null ? defaultValue : Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public double doubleParam(String key, double defaultValue) {
        Object value = params.get(key);
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        try {
            return value == null ? defaultValue : Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}