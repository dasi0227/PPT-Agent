package com.dasi.ppt.agent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class PptAgentApplication {

    public static void main(String[] args) {
        if (!System.getProperty("os.name").startsWith("Mac")) {
            System.err.println("PPT-Agent 仅支持 macOS");
            System.exit(1);
        }
        SpringApplication.run(PptAgentApplication.class, args);
    }

}
