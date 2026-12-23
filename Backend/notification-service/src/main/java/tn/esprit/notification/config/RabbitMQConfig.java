package tn.esprit.notification.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Le consommateur declare SA file et la lie a l'echange du Catalogue
@Configuration
public class RabbitMQConfig {

	public static final String STOCK_BAS_QUEUE = "notifications.stock-bas";

	@Bean
	TopicExchange catalogueEvents() {
		return new TopicExchange("catalogue.events");
	}

	@Bean
	Queue stockBasQueue() {
		return new Queue(STOCK_BAS_QUEUE, true);
	}

	@Bean
	Binding stockBasBinding() {
		return BindingBuilder.bind(stockBasQueue()).to(catalogueEvents()).with("stock.bas");
	}

	@Bean
	MessageConverter jsonMessageConverter(ObjectMapper mapper) {
		return new Jackson2JsonMessageConverter(mapper);
	}
}
