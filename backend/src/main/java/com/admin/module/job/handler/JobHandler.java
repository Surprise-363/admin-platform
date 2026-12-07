package com.admin.module.job.handler;

public interface JobHandler {

    String key();

    default String description() {
        return key();
    }

    void execute(JobContext context) throws Exception;
}