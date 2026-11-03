package com.tntask;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@SpringBootApplication
@EnableJpaAuditing
@org.springframework.scheduling.annotation.EnableScheduling
public class TnTaskApplication {

    public static void main(String[] args) {
        loadDotenv();
        SpringApplication.run(TnTaskApplication.class, args);
    }

    private static void loadDotenv() {
        java.nio.file.Path[] candidates = new java.nio.file.Path[] {
            java.nio.file.Path.of(".env"),
            java.nio.file.Path.of("tntask-backend", ".env"),
            java.nio.file.Path.of("..", ".env")
        };

        for (java.nio.file.Path path : candidates) {
            if (java.nio.file.Files.exists(path)) {
                try {
                    java.util.List<String> lines = java.nio.file.Files.readAllLines(path);
                    for (String line : lines) {
                        line = line.trim();
                        if (line.isEmpty() || line.startsWith("#")) {
                            continue;
                        }
                        int eqIndex = line.indexOf('=');
                        if (eqIndex > 0) {
                            String key = line.substring(0, eqIndex).trim();
                            String value = line.substring(eqIndex + 1).trim();
                            if ((value.startsWith("\"") && value.endsWith("\"")) ||
                                (value.startsWith("'") && value.endsWith("'"))) {
                                value = value.substring(1, value.length() - 1);
                            }
                            if (System.getProperty(key) == null && System.getenv(key) == null) {
                                System.setProperty(key, value);
                            }
                        }
                    }
                    System.out.println("[TnTask] Loaded environment variables from: " + path.toAbsolutePath());
                    break;
                } catch (java.io.IOException e) {
                    System.err.println("[TnTask] Warning: Could not read " + path + ": " + e.getMessage());
                }
            }
        }
    }
}
