package fr.umontpellier.hai704i.comparateur;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import fr.umontpellier.hai704i.comparateur.cli.AffichageTemporaire;

@SpringBootTest
class ComparateurApplicationTests {

	// Remplacé par un mock : sinon le test interrogerait les vraies agences (qui peuvent être éteintes).
	@MockitoBean
	AffichageTemporaire affichage;

	@Test
	void contextLoads() {
	}

}
