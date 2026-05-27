package com.tokenplatform.costestimator.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class ModelPricingNotFoundException extends RuntimeException {

    public ModelPricingNotFoundException(String modelKey) {
        super("No current pricing found for model: " + modelKey);
    }

    public static ModelPricingNotFoundException forModel(String modelKey) {
        return new ModelPricingNotFoundException(modelKey);
    }
}
