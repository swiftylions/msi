package ir.msi;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The title and description shown at the top of Swagger UI. The operations are read from the controllers. */
@Configuration
class OpenApiConfig {

    @Bean
    OpenAPI msiOpenApi() {
        return new OpenAPI().info(new Info()
                .title("MSI API")
                .version("0.1.0")
                .description("""
                        Marketplace for music and audio courses. Sign in through POST /api/auth/login: the session \
                        cookie is shared with this page. Reading (GET) works here directly. Writing (POST, PUT, DELETE) \
                        needs the X-XSRF-TOKEN header (copy the XSRF-TOKEN cookie value), because the API is protected \
                        against CSRF."""));
    }
}
