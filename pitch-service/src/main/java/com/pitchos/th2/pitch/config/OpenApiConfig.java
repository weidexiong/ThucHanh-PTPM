package com.pitchos.th2.pitch.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI pitchServiceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("PitchOS — Pitch Service RESTful API (TH2 + TH3)")
                        .version("v1 / v2")
                        .description("API quan ly san bong chuan RESTful nang cao: CRUD, PATCH, Validation, Search/Filter/Sort/Pagination, Error Handling va API Versioning.")
                        .contact(new Contact().name("Nhom PitchOS").email("pitchos@example.com")));
    }
}
