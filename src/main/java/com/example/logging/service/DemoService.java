package com.example.logging.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class DemoService {

    public void performRiskyOperation()
    {
        log.debug("Starting the demo risky operation");
        try {
            int result = 10 / 0;
            log.info("Calculated result={}", result);
        } catch (ArithmeticException ex)
        {
            // Keep the stack trace in server logs. Do not expose it to the API caller.
            log.error("Demo operation failed because of an arithmetic error", ex);
            throw new IllegalStateException("The demo operation could not be completed", ex);
        }
    }
}
