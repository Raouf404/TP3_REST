package fr.umontpellier.hai704i.hotel.depot;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Optional;

import org.springframework.core.io.ClassPathResource;

/** Les photos restent des fichiers du classpath, quel que soit le dépôt des offres. */
public final class Photos {

    private Photos() {
    }

    public static Optional<byte[]> lire(String fichier) {
        return Optional.ofNullable(fichier)
                .map(f -> new ClassPathResource("photos/" + f))
                .filter(ClassPathResource::exists)
                .map(ressource -> {
                    try (InputStream in = ressource.getInputStream()) {
                        return in.readAllBytes();
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                });
    }
}
