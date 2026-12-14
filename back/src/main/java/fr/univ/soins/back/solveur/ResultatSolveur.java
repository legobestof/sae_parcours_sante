package fr.univ.soins.back.solveur;

import java.util.List;

/** valeurObjectif vaut NaN et rendezVous est vide s'il n'y a pas de solution. */
public record ResultatSolveur(StatutSolution statut, double tempsCalcul,
                              double valeurObjectif, List<RendezVous> rendezVous) {}
