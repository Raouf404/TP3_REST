package fr.umontpellier.hai704i.comparateur;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import fr.umontpellier.hai704i.comparateur.cli.Console;

/** Vérifie que l'application démarre, sans lancer de vraie comparaison (Console est remplacée). */
@SpringBootTest
class ComparateurApplicationTests {

	@MockitoBean
	Console console;

	@Test
	void contextLoads() {
	}
}