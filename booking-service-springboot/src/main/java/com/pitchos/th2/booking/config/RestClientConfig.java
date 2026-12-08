package com.pitchos.th2.booking.config;

import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * TH7 + TH9-10: @LoadBalanced RestClient.Builder phan giai Service ID qua Eureka
 * va tu dong chuyen tiep header X-Correlation-ID tu Booking sang Pitch & Payment (Kich ban 7).
 */
@Configuration
public class RestClientConfig {

    @Bean
    @LoadBalanced
    public RestClient.Builder loadBalancedRestClientBuilder(
            @Value("${pitch.service.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${pitch.service.read-timeout-ms:3000}") int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);

        ClientHttpRequestInterceptor correlationInterceptor = (request, body, execution) -> {
            String cid = MDC.get("correlationId");
            if (cid != null && !cid.isBlank()) {
                request.getHeaders().set(CorrelationIdFilter.HEADER, cid);
            }
            return execution.execute(request, body);
        };

        return RestClient.builder()
                .requestFactory(factory)
                .requestInterceptor(correlationInterceptor);
    }

    @Bean("pitchRestClient")
    public RestClient pitchRestClient(
            RestClient.Builder loadBalancedBuilder,
            @Value("${pitch.service.url:http://th2-pitch-service}") String pitchServiceUrl) {
        return loadBalancedBuilder.clone().baseUrl(pitchServiceUrl).build();
    }

    @Bean("paymentRestClient")
    public RestClient paymentRestClient(
            RestClient.Builder loadBalancedBuilder,
            @Value("${payment.service.url:http://th2-payment-service}") String paymentServiceUrl) {
        return loadBalancedBuilder.clone().baseUrl(paymentServiceUrl).build();
    }
}
