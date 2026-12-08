package com.pitchos.th2.booking.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * TH7: Su dung @LoadBalanced RestClient.Builder de phan giai Service ID
 * (http://th2-pitch-service, http://th2-payment-service) qua Eureka + Spring Cloud LoadBalancer.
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
        return RestClient.builder().requestFactory(factory);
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
