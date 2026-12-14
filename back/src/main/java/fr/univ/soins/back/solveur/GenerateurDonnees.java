package fr.univ.soins.back.solveur;

import fr.univ.soins.back.solveur.InstanceProbleme.*;

import java.util.*;

/**
 * Données synthétiques reproductibles (même graine = même instance) : une semaine de
 * 5 jours, 8h-12h et 14h-18h. Une instance très chargée peut être infaisable.
 */
public class GenerateurDonnees {

    private static final int JOUR = 24 * 60;
    private static final int NB_COMPETENCES = 3;
    private static final int CATEGORIE_ECHOGRAPHE = 1;

    public InstanceProbleme genererInstance(int nbPatients, int nbPraticiens, int nbSalles, long graine) {
        if (nbPatients < 1 || nbPraticiens < NB_COMPETENCES || nbSalles < 1) {
            throw new IllegalArgumentException("Il faut au moins 1 patient, 3 praticiens et 1 salle");
        }
        Random alea = new Random(graine);
        List<Creneau> semaine = new ArrayList<>();
        for (int j = 0; j < 5; j++) {
            semaine.add(new Creneau(j * JOUR + 8 * 60, j * JOUR + 12 * 60));
            semaine.add(new Creneau(j * JOUR + 14 * 60, j * JOUR + 18 * 60));
        }

        List<Patient> patients = new ArrayList<>();
        for (int p = 1; p <= nbPatients; p++) {
            patients.add(new Patient(p, List.copyOf(semaine)));
        }

        List<Praticien> praticiens = new ArrayList<>();
        for (int m = 1; m <= nbPraticiens; m++) {
            Set<Integer> competences = new HashSet<>();
            competences.add((m - 1) % NB_COMPETENCES + 1); // chaque compétence est couverte
            competences.add(alea.nextInt(NB_COMPETENCES) + 1);
            List<Creneau> dispos = new ArrayList<>(semaine);
            dispos.remove(alea.nextInt(dispos.size())); // une demi-journée d'absence
            praticiens.add(new Praticien(m, competences, dispos));
        }

        List<Salle> salles = new ArrayList<>();
        for (int s = 1; s <= nbSalles; s++) {
            salles.add(new Salle(s, List.copyOf(semaine)));
        }

        List<Equipement> equipements = List.of(
                new Equipement(1, CATEGORIE_ECHOGRAPHE, List.copyOf(semaine)),
                new Equipement(2, CATEGORIE_ECHOGRAPHE, List.copyOf(semaine)));

        int[] durees = {30, 45, 20, 60};
        List<TypeRdv> types = new ArrayList<>();
        for (int t = 1; t <= durees.length; t++) {
            Set<Integer> compatibles = new HashSet<>();
            compatibles.add((t - 1) % nbSalles + 1);
            compatibles.add(alea.nextInt(nbSalles) + 1);
            Set<Integer> categories = t == 2 ? Set.of(CATEGORIE_ECHOGRAPHE) : Set.of();
            types.add(new TypeRdv(t, durees[t - 1], (t - 1) % NB_COMPETENCES + 1, compatibles, categories));
        }

        List<Etape> etapes = new ArrayList<>();
        int id = 1;
        for (int p = 1; p <= nbPatients; p++) {
            for (int ordre = 1; ordre <= 3; ordre++) {
                Integer min = ordre > 1 && alea.nextBoolean() ? 30 : null;
                Integer max = ordre > 1 && alea.nextBoolean() ? 3 * JOUR : null;
                etapes.add(new Etape(id++, p, p, ordre, alea.nextInt(types.size()) + 1, min, max));
            }
        }

        return new InstanceProbleme(5 * JOUR, patients, praticiens, salles, equipements, types, etapes);
    }
}
