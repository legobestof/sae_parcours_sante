package fr.univ.soins.back.solveur;

import java.util.List;
import java.util.Set;

/**
 * Données d'entrée du solveur. Tous les temps sont des minutes entières
 * depuis une origine commune (section 8 de la formulation).
 */
public record InstanceProbleme(
        int horizon,
        List<Patient> patients,
        List<Praticien> praticiens,
        List<Salle> salles,
        List<Equipement> equipements,
        List<TypeRdv> types,
        List<Etape> etapes) {

    /** Intervalle de disponibilité [debut, fin]. */
    public record Creneau(int debut, int fin) {}

    public record Patient(int id, List<Creneau> disponibilites) {}

    public record Praticien(int id, Set<Integer> competences, List<Creneau> disponibilites) {}

    public record Salle(int id, List<Creneau> disponibilites) {}

    public record Equipement(int id, int categorie, List<Creneau> disponibilites) {}

    public record TypeRdv(int id, int duree, int competence,
                          Set<Integer> sallesCompatibles, Set<Integer> categoriesRequises) {}

    /**
     * delaiMin / delaiMax portent sur l'attente entre la fin de l'étape précédente
     * du même parcours et le début de celle-ci. null = pas de borne.
     */
    public record Etape(int id, int parcoursId, int patientId, int ordre, int typeRdvId,
                        Integer delaiMin, Integer delaiMax) {}
}
