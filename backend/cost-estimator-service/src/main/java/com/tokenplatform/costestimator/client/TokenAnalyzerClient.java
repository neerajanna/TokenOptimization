package com.tokenplatform.costestimator.client;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class TokenAnalyzerClient {

    private final RestTemplate restTemplate;

    @Value("${token.analyzer.url:http://localhost:8082}")
    private String tokenAnalyzerUrl;

    @SuppressWarnings("unchecked")
    public int countTokens(String text, String modelKey) {
        try {
            Map<String, Object> request = Map.of("text", text, "modelKey", modelKey);
            Map<String, Object> response = restTemplate.postForObject(
                    tokenAnalyzerUrl + "/internal/tokens/count",
                    request,
                    Map.class
            );
            return response != null ? (Integer) response.get("tokenCount") : estimateFallback(text);
        } catch (Exception e) {
            log.warn("Token analyzer unreachable, using fallback estimate: {}", e.getMessage());
            return estimateFallback(text);
        }
    }

    private int estimateFallback(String text) {
        return (int) Math.ceil(text.length() / 4.0) + 10;
    }
}
