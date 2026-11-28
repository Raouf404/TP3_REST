package fr.umontpellier.hai704i.hotel;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** Démarre l'application complète sur une base H2 en mémoire, pour ne pas écrire dans donnees/. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:hotel-test")
class HotelApplicationTests {

	@Test
	void contextLoads() {
	}

}
