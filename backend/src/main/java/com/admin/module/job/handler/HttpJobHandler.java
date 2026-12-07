package com.admin.module.job.handler;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class HttpJobHandler implements JobHandler {

    @Override
    public String key() {
        return "http";
    }

    @Override
    public String description() {
        return "HTTP 调用：参数 url、method(GET/POST)、body、timeoutSeconds";
    }

    @Override
    public void execute(JobContext context) throws Exception {
        String url = context.param("url", "");
        if (url.isBlank()) {
            throw new IllegalArgumentException("缺少参数 url");
        }
        String method = context.param("method", "GET").toUpperCase();
        String body = context.param("body", null);
        int timeout = context.intParam("timeoutSeconds", 30);

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.min(timeout, 10)))
                .build();
        HttpRequest.BodyPublisher publisher = body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(timeout))
                .method(method, publisher)
                .header("Content-Type", "application/json")
                .build();
        context.log("请求 " + method + " " + url);
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        String responseBody = response.body() == null ? "" : response.body();
        context.log("响应状态 " + response.statusCode() + "，内容：" +
                (responseBody.length() > 300 ? responseBody.substring(0, 300) + "..." : responseBody));
        if (response.statusCode() >= 400) {
            throw new IllegalStateException("HTTP 状态码异常：" + response.statusCode());
        }
    }
}