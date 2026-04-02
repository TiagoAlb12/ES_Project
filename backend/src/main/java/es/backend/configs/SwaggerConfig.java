package es.backend.configs;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "VPMS API Documentation",
                version = "1.0.0",
                description = "API Documentation for VPMS",
                contact = @Contact(name = "Support Team", url = "https://github.com/detiuaveiro/group-project-es2526_104"),
                license = @License(name = "Apache 2.0", url = "https://www.apache.org/licenses/LICENSE-2.0.html")
        ),
        servers = {
                @Server(url = "https://deti-engsoft-04", description = "VPMS Server")
        }
)
public class SwaggerConfig {

}