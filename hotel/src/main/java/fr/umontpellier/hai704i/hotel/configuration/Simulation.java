package fr.umontpellier.hai704i.hotel.configuration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Pannes simulées pour éprouver l'agence (A4, A6) :
 * --hotel.latence-ms=5000 rend l'hôtel lent, --hotel.panne=true le fait répondre 500.
 */
@Configuration
public class Simulation implements WebMvcConfigurer {

    private final long latenceMs;
    private final boolean panne;

    Simulation(@Value("${hotel.latence-ms:0}") long latenceMs,
               @Value("${hotel.panne:false}") boolean panne) {
        this.latenceMs = latenceMs;
        this.panne = panne;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        if (latenceMs == 0 && !panne) {
            return;
        }
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest requete,
                                     HttpServletResponse reponse,
                                     Object handler) throws Exception {
                if (latenceMs > 0) {
                    Thread.sleep(latenceMs);
                }
                if (panne) {
                    throw new IllegalStateException("panne simulée (hotel.panne=true)");
                }
                return true;
            }
        }).addPathPatterns("/api/**");
    }
}
