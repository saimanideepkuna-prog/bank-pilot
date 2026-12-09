package com.bankpilot.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String API_KEY_SCHEME = "ApiKeyAuth";

    @Bean
    public OpenAPI bankPilotOpenApi() {
        return new OpenAPI()
                .info(new Info()                .title("Loan360 AI - Auth API").version("1.0.0")
                                        .description("Issues the API key required by every other Loan360 AI API (x-api-key header)."))
                .addServersItem(new Server().url("/api/v1").description("Local demo server"))
                .components(new Components().addSecuritySchemes(API_KEY_SCHEME,
                        new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER).name("x-api-key")
                                .description("API key issued by POST /auth/signup or POST /auth/login.")))
                .addSecurityItem(new SecurityRequirement().addList(API_KEY_SCHEME));
    }
}
