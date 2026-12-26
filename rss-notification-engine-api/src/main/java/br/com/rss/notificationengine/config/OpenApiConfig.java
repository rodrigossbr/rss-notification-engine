package br.com.rss.notificationengine.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI notificationEngineOpenApi() {
        String schemeName = "ApiKeyAuth";
        return new OpenAPI()
                .info(new Info()
                        .title("RSS Notification Engine API")
                        .version("v1")
                        .description("Motor assíncrono multi-canal (Email, SMS, WhatsApp e Push) e multi-provedor "
                                + "com RabbitMQ, retry com backoff, DLQ, fallback automático e provedores "
                                + "gerenciados no MongoDB com criptografia de segredos.")
                        .contact(new Contact()
                                .name("Rodrigo S. Santos")
                                .email("rodrigoss.br@gmail.com")
                                .url("https://github.com/rodrigossbr/rss-notification-engine"))
                        .license(new License()
                                .name("MIT")
                                .url("https://github.com/rodrigossbr/rss-notification-engine/blob/master/LICENSE")))
                .components(new Components().addSecuritySchemes(schemeName, new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.HEADER)
                        .name("X-API-Key")
                        .description("Chave de API opcional (habilitada via notification.security.api-key-enabled)")))
                .addSecurityItem(new SecurityRequirement().addList(schemeName));
    }
}
