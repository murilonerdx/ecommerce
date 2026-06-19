package com.study.ecommerce.orders;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Ponto de entrada do serviço ORDERS.
 *
 * <p>{@code @EnableScheduling} liga o agendador usado pelo {@code OutboxRelay}
 * (polling da outbox). O component-scan parte deste pacote, cobrindo as três
 * camadas hexagonais: {@code domain}, {@code application} e {@code infrastructure}.</p>
 */
@SpringBootApplication
@EnableScheduling
public class OrdersApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrdersApplication.class, args);
    }
}
