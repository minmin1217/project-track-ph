package com.projecttrackph.documentation_compliance;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DocumentationComplianceApplication {
    public static void main(String[] args) {
        SpringApplication.run(DocumentationComplianceApplication.class, args);
    }
}
