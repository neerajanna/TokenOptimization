package com.tokenplatform.tokenanalyzer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class TokenAnalyzerApplication {
    public static void main(String[] args) {
        SpringApplication.run(TokenAnalyzerApplication.class, args);
    }
}
