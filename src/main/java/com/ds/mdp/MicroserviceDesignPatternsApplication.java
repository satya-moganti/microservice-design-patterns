package com.ds.mdp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class MicroserviceDesignPatternsApplication {

    public static void main(String[] args) {
        SpringApplication.run(MicroserviceDesignPatternsApplication.class, args);
    }

}
