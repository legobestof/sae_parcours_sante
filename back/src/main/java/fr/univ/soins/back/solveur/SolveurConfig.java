package fr.univ.soins.back.solveur;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Seul point de contact avec Spring : le reste du solveur est du Java pur. */
@Configuration
public class SolveurConfig {
    @Bean
    public Solveur solveur() {
        return new SolveurExact(30, FonctionObjectif.parDefaut());
    }
}
