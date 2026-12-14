package fr.univ.soins.back.solveur;

public enum StatutSolution {
    OPTIMALE,
    REALISABLE,
    INFAISABLE,
    /** Temps limite atteint sans solution ni preuve d'infaisabilité. */
    INCONNU
}
