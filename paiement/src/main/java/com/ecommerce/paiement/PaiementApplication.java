package com.ecommerce.paiement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * Microservice Paiement TuniCraft.
 * @EnableDiscoveryClient : le service s'enregistre dans Eureka sous le nom PAIEMENT
 * (facultatif avec les versions recentes de Spring Cloud, garde pour rendre le role explicite).
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients // active les clients OpenFeign (client/CommandeClient)
public class PaiementApplication {

    public static void main(String[] args) {
        SpringApplication.run(PaiementApplication.class, args);
    }

}
