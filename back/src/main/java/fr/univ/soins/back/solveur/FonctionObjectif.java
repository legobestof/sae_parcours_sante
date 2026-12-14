package fr.univ.soins.back.solveur;

/**
 * min Z = alpha * somme(durée des parcours) + beta * attente - gamma * continuité.
 * Les poids sont entiers car CP-SAT travaille en nombres entiers.
 */
public record FonctionObjectif(int alpha, int beta, int gamma) {
    public FonctionObjectif {
        if (alpha < 0 || beta < 0 || gamma < 0) {
            throw new IllegalArgumentException("Les poids doivent être positifs ou nuls");
        }
    }

    public static FonctionObjectif parDefaut() {
        return new FonctionObjectif(1, 1, 30);
    }
}
