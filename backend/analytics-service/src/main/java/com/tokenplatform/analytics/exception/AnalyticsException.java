package com.tokenplatform.analytics.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class AnalyticsException extends RuntimeException {

    public AnalyticsException(String message) {
        super(message);
    }

    public static AnalyticsException invalidDateRange(String start, String end) {
        return new AnalyticsException(
                "Invalid date range: start '" + start + "' must be before end '" + end + "'");
    }

    public static AnalyticsException periodTooLarge(int maxDays) {
        return new AnalyticsException(
                "Requested period exceeds the maximum allowed range of " + maxDays + " days");
    }
}
