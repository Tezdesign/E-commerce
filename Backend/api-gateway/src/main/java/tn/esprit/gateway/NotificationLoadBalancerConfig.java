package tn.esprit.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.RoundRobinLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * Atelier Gateway, partie 3, question 3 : algorithme Random applique uniquement a notification-service.
 * Les autres services gardent l'algorithme par defaut (Round Robin).
 *
 * Pas de @Configuration : sinon cette regle s'appliquerait a tous les services.
 */
public class NotificationLoadBalancerConfig {

	@Bean
	public ReactorLoadBalancer<ServiceInstance> notificationLoadBalancer(Environment environment,
			LoadBalancerClientFactory factory,
			@Value("${app.loadbalancer.notification:random}") String algorithme) {
		String service = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
		var instances = factory.getLazyProvider(service, ServiceInstanceListSupplier.class);
		return "round-robin".equals(algorithme)
				? new RoundRobinLoadBalancer(instances, service)
				: new RandomLoadBalancer(instances, service);
	}
}
