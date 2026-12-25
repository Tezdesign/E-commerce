package com.ecommerce.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.ReactiveLoadBalancerClientFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URI;

import static org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_REQUEST_URL_ATTR;
import static org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR;

/**
 * Affiche, pour chaque requete, la route choisie et l'instance reellement appelee.
 * Place juste apres le filtre de load balancing : l'URL lb://paiement est deja
 * remplacee par l'adresse de l'instance (ex. http://192.168.1.10:8094).
 * Sert a repondre aux questions 2.b et 3 en observant la console.
 */
@Component
public class InstanceLoggingFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(InstanceLoggingFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        Route route = exchange.getAttribute(GATEWAY_ROUTE_ATTR);
        URI cible = exchange.getAttribute(GATEWAY_REQUEST_URL_ATTR);
        if (route != null && cible != null) {
            log.info("[GATEWAY] {} {} -> route {} -> instance {}:{}",
                    exchange.getRequest().getMethod(), exchange.getRequest().getPath(),
                    route.getId(), cible.getHost(), cible.getPort());
        }
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return ReactiveLoadBalancerClientFilter.LOAD_BALANCER_CLIENT_FILTER_ORDER + 1;
    }
}
