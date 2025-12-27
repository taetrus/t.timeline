package com.kk.timeline.config;

import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;

public class OpenRouterHeaderInterceptor implements ClientHttpRequestInterceptor {

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body,
                                         ClientHttpRequestExecution execution) throws IOException {
        // Add OpenRouter-specific headers
        request.getHeaders().set("HTTP-Referer", "https://github.com/timeline-viewer");
        request.getHeaders().set("X-Title", "Timeline Viewer");

        return execution.execute(request, body);
    }
}
