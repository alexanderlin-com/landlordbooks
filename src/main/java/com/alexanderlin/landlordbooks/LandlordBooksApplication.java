package com.alexanderlin.landlordbooks;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class LandlordBooksApplication {

    public static void main(String[] args) {
        SpringApplication.run(LandlordBooksApplication.class, args);
    }
}
