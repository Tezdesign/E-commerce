package com.ecommerce.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * API Gateway TuniCraft : point d'entree unique.
 * Elle s'enregistre dans Eureka et retrouve les microservices par leur nom (lb://paiement).
 * @EnableEurekaClient n'existe plus dans les versions recentes : on utilise @EnableDiscoveryClient.
 */
@SpringBootApplication
@EnableDiscoveryClient
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
