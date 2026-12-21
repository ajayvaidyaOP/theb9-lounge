package com.b9lounge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class TheB9LoungeApplication {

    public static void main(String[] args) {
        SpringApplication.run(TheB9LoungeApplication.class, args);
    }
}
