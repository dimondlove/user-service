package ru.rudnev.userservice.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Настройка OpenAPI-спецификации, которую отображает Swagger UI. */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI userServiceOpenApi() {
        return new OpenAPI().info(new Info()
                .title("User Service API")
                .version("1.0")
                .description("REST API для управления пользователями. "
                        + "Ответы содержат ссылки HATEOAS (формат HAL): "
                        + "начать навигацию можно с корневого ресурса GET /api."));
    }
}