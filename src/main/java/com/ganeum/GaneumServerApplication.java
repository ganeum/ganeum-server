package com.ganeum;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class GaneumServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(GaneumServerApplication.class, args);
    }
}
