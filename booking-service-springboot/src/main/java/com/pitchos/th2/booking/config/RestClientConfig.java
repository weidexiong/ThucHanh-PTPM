package com.pitchos.th2.booking.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient pitchRestClient(
            @Value("${pitch.service.url}") String pitchServiceUrl,
            @Value("${pitch.service.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${pitch.service.read-timeout-ms:3000}") int readTimeoutMs) {

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);

        return RestClient.builder()
                .baseUrl(pitchServiceUrl)
                .requestFactory(factory)
                .build();
    }
}
