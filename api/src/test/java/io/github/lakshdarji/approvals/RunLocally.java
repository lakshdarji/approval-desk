package io.github.lakshdarji.approvals;

import org.springframework.boot.SpringApplication;

/** Starts the app with demo data and its own database and cache: mvn spring-boot:test-run */
public class RunLocally {
    public static void main(String[] args) {
        SpringApplication.from(ApprovalDeskApplication::main).with(LocalServers.class)
                .withAdditionalProfiles("demo").run(args);
    }
}
