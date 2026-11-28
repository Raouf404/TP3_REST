package fr.umontpellier.hai704i.hotel.api;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;

/**
 * Bonus C : la description OpenAPI est engendrée depuis les contrôleurs (/v3/api-docs, /swagger-ui.html).
 * Les codes sont déclarés à la main sur chaque opération : déduits, ils étaient faux (200 partout).
 */
@Configuration
@OpenAPIDefinition(info = @Info(title = "API d'un hôtel", version = "v1",
        description = "Offres publiques ; réservations réservées aux agences authentifiées."))
@SecurityScheme(name = DocumentationApi.AGENCE, type = SecuritySchemeType.HTTP, scheme = "bearer",
        description = "Le secret de l'agence : Authorization: Bearer <secret>")
public class DocumentationApi {

    static final String AGENCE = "agence";

    /** Toute réponse 4xx/5xx est un problem+json (RFC 9457) : on le dit une fois, pour toutes. Un 304 n'a pas de corps. */
    @Bean
    OpenApiCustomizer erreursEnProblemJson() {
        return api -> {
            Schema<?> probleme = new Schema<>().$ref("#/components/schemas/ProblemDetail");
            api.getComponents().addSchemas("ProblemDetail", new Schema<>().type("object")
                    .addProperty("type", new Schema<>().type("string").format("uri"))
                    .addProperty("title", new Schema<>().type("string"))
                    .addProperty("status", new Schema<>().type("integer"))
                    .addProperty("detail", new Schema<>().type("string"))
                    .addProperty("instance", new Schema<>().type("string")));
            api.getPaths().values().forEach(chemin -> chemin.readOperations().forEach(op ->
                    op.getResponses().forEach((code, reponse) -> {
                        if (code.equals("304")) {
                            reponse.setContent(null);   // un 304 n'a jamais de corps
                        } else if (code.charAt(0) >= '4') {
                            reponse.setContent(new Content().addMediaType("application/problem+json",
                                    new MediaType().schema(probleme)));
                        }
                    })));
        };
    }
}
