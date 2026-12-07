package com.admin.module.job.handler;

import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;

@Component
public class DemoJobHandler implements JobHandler {

    @Override
    public String key() {
        return "demo";
    }

    @Override
    public String description() {
        return "示例任务：按分片输出日志，可配置失败率用于测试重试";
    }

    @Override
    public void execute(JobContext context) throws Exception {
        int shard = context.shardIndex() + 1;
        context.log("分片 " + shard + "/" + context.shardTotal() + " 开始执行");
        long sleep = ThreadLocalRandom.current().nextLong(300, 900);
        Thread.sleep(sleep);
        double failRate = context.doubleParam("failRate", 0);
        if (ThreadLocalRandom.current().nextDouble() < failRate) {
            throw new IllegalStateException("模拟分片 " + shard + " 执行失败（failRate=" + failRate + "）");
        }
        context.log("分片 " + shard + "/" + context.shardTotal() + " 执行完成，耗时 " + sleep + "ms");
    }
}