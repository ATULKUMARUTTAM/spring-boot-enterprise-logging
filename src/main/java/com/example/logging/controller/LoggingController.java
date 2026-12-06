package com.example.logging.controller;

import com.example.logging.service.DemoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class LoggingController {

    private final DemoService demoService;

    @GetMapping("/health")
    public Map<String, String> health() {
        log.info("Health endpoint called");
        return Map.of("status", "UP", "application", "enterprise-logging");
    }

    @GetMapping("/logging/levels")
    public Map<String, String> showLevels() {
        log.trace("TRACE: very detailed diagnostic message");
        log.debug("DEBUG: useful developer diagnostic message");
        log.info("INFO: normal application event");
        log.warn("WARN: something unexpected but recoverable");
        log.error("ERROR: sample error-level message (no exception)");
        return Map.of(
                "message", "Wrote TRACE, DEBUG, INFO, WARN and ERROR messages",
                "requestId", MDC.get("requestId") == null ? "not available" : MDC.get("requestId")
        );
    }

    @GetMapping("/orders/{orderId}")
    public ResponseEntity<Map<String, Object>> getOrder(@PathVariable String orderId) {
        log.info("Looking up orderId={}", orderId);
        return ResponseEntity.ok(Map.of(
                "orderId", orderId,
                "status", "PROCESSING",
                "message", "Demo order returned successfully"
        ));
    }

    @GetMapping("/demo/error")
    public Map<String, String> generateError() {
        demoService.performRiskyOperation();
        return Map.of("message", "This line is not reached");
    }

    @PostMapping("/demo/business-event")
    public Map<String, String> businessEvent(@RequestBody Map<String, String> request) {
        // Deliberately do not log the complete request body: it may contain secrets or PII.
        String eventType = request.getOrDefault("eventType", "unspecified");
        log.info("Business event received; eventType={}", eventType);
        return Map.of("status", "accepted", "eventType", eventType);
    }
}
