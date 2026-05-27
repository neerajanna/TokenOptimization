package com.tokenplatform.costestimator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class CostEstimatorApplication {
    public static void main(String[] args) {
        SpringApplication.run(CostEstimatorApplication.class, args);
    }
}
