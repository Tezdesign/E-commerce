package tn.esprit.notification;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Sans broker ni Eureka : le listener RabbitMQ ne doit pas empecher le contexte de demarrer.
@SpringBootTest(properties = {
		"eureka.client.enabled=false",
		"spring.rabbitmq.listener.simple.auto-startup=false"
})
class NotificationServiceApplicationTests {

	@Test
	void contextLoads() {
	}
}
