package com.wj.springbootreference.logging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class LoggingDemoController {

    private static final Logger log = LoggerFactory.getLogger(LoggingDemoController.class);

    @GetMapping("/log-demo")
    public String demo(@RequestParam(defaultValue = "alice") String user) {
        MDC.put("user", user);
        String traceId = UUID.randomUUID().toString().substring(0, 8);
        MDC.put("traceId", traceId);
        try {
            log.debug("debug only visible in dev profile");
            log.info("business op, user={}", user);
            log.warn("low balance for user {}", user);
            try {
                Integer.parseInt("not-a-number");
            } catch (Exception e) {
                log.error("parse failed", e);
            }
        } finally {
            MDC.clear();
        }
        return "check console and logs/demo.log, traceId=" + traceId;
    }
}
