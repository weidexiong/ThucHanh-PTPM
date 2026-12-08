package com.pitchos.th2.booking.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Bean("pitchRestClient")
    public RestClient pitchRestClient(
            @Value("${pitch.service.url}") String pitchServiceUrl,
            @Value("${pitch.service.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${pitch.service.read-timeout-ms:3000}") int readTimeoutMs) {
        return buildClient(pitchServiceUrl, connectTimeoutMs, readTimeoutMs);
    }

    @Bean("paymentRestClient")
    public RestClient paymentRestClient(
            @Value("${payment.service.url:http://localhost:8085}") String paymentServiceUrl,
            @Value("${pitch.service.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${pitch.service.read-timeout-ms:3000}") int readTimeoutMs) {
        return buildClient(paymentServiceUrl, connectTimeoutMs, readTimeoutMs);
    }

    private RestClient buildClient(String baseUrl, int connectTimeoutMs, int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }
}
