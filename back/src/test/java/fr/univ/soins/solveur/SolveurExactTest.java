package fr.univ.soins.solveur;

import fr.univ.soins.back.solveur.InstanceProbleme.*;
import fr.univ.soins.back.solveur.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class SolveurExactTest {

    private static final List<Creneau> LIBRE = List.of(new Creneau(0, 1000));

    private final Solveur solveur = new SolveurExact(20, FonctionObjectif.parDefaut());
    private final VerificateurContraintes verificateur = new VerificateurContraintes();

    // ---------- Affectations ----------

    @Test
    void planifieUneEtapeAvecLaBonneDuree() {
        RendezVous r = resoudre(new Cas().etape(1, 1, 1, 1)).get(1);

        assertEquals(30, r.fin() - r.debut());
        assertNull(r.equipementId());
    }

    @Test
    void choisitLePraticienCompetentEtLaSalleCompatible() {
        Cas cas = new Cas().etape(1, 1, 1, 1);
        cas.praticiens = List.of(new Praticien(1, Set.of(99), LIBRE), new Praticien(2, Set.of(1), LIBRE));
        cas.salles = List.of(new Salle(1, LIBRE), new Salle(2, LIBRE));
        cas.types = List.of(new TypeRdv(1, 30, 1, Set.of(2), Set.of()));

        RendezVous r = resoudre(cas).get(1);

        assertEquals(2, r.praticienId());
        assertEquals(2, r.salleId());
    }

    @Test
    void unEquipementUniqueNEstPasPartageEnMemeTemps() {
        Cas cas = new Cas().deuxDeTout().etape(1, 1, 1, 1).etape(2, 2, 2, 1);
        cas.types = List.of(new TypeRdv(1, 30, 1, Set.of(1, 2), Set.of(7)));
        cas.equipements = List.of(new Equipement(5, 7, LIBRE));

        Map<Integer, RendezVous> r = resoudre(cas);

        assertEquals(5, r.get(1).equipementId());
        assertEquals(5, r.get(2).equipementId());
        assertFalse(seChevauchent(r.get(1), r.get(2)));
    }

    // ---------- Disponibilités et non-chevauchement ----------

    @Test
    void unRendezVousNeDepassePasSurDeuxCreneaux() {
        Cas cas = new Cas().etape(1, 1, 1, 1);
        cas.dispoPatient = List.of(new Creneau(0, 20), new Creneau(20, 40), new Creneau(100, 130));

        assertEquals(100, resoudre(cas).get(1).debut());
    }

    @Test
    void respecteLaDisponibiliteDeToutesLesRessources() {
        Cas cas = new Cas().etape(1, 1, 1, 1);
        cas.dispoPatient = List.of(new Creneau(0, 300));
        cas.praticiens = List.of(new Praticien(1, Set.of(1), List.of(new Creneau(100, 400))));
        cas.salles = List.of(new Salle(1, List.of(new Creneau(200, 500))));

        RendezVous r = resoudre(cas).get(1);

        assertTrue(r.debut() >= 200 && r.fin() <= 300);
    }

    @Test
    void unPraticienNeRecoitQuUnPatientALaFois() {
        Cas cas = new Cas().deuxDeTout().etape(1, 1, 1, 1).etape(2, 2, 2, 1);
        cas.praticiens = List.of(new Praticien(1, Set.of(1), LIBRE));

        Map<Integer, RendezVous> r = resoudre(cas);

        assertFalse(seChevauchent(r.get(1), r.get(2)));
    }

    @Test
    void uneSalleNAccueilleQuUnRendezVousALaFois() {
        Cas cas = new Cas().deuxDeTout().etape(1, 1, 1, 1).etape(2, 2, 2, 1);
        cas.salles = List.of(new Salle(1, LIBRE));

        Map<Integer, RendezVous> r = resoudre(cas);

        assertFalse(seChevauchent(r.get(1), r.get(2)));
    }

    @Test
    void unPatientNAPasDeuxRendezVousSimultanes() {
        // Même patient, deux parcours différents
        Cas cas = new Cas().deuxDeTout().etape(1, 1, 1, 1).etape(2, 1, 2, 1);

        Map<Integer, RendezVous> r = resoudre(cas);

        assertFalse(seChevauchent(r.get(1), r.get(2)));
    }

    // ---------- Parcours et délais ----------

    @Test
    void respecteLOrdreSansDelai() {
        Cas cas = new Cas().etape(2, 1, 1, 2).etape(1, 1, 1, 1); // saisies à l'envers

        Map<Integer, RendezVous> r = resoudre(cas);

        assertEquals(r.get(1).fin(), r.get(2).debut()); // attente minimisée
    }

    @Test
    void respecteLeDelaiMinimal() {
        Cas cas = new Cas().etape(1, 1, 1, 1).etape(2, 1, 1, 2, 60, null);

        Map<Integer, RendezVous> r = resoudre(cas);

        assertEquals(60, r.get(2).debut() - r.get(1).fin());
    }

    @Test
    void delaiMaximalImpossibleDonneInfaisable() {
        Cas cas = new Cas().etape(1, 1, 1, 1).etape(2, 1, 1, 2, null, 60);
        cas.dispoPatient = List.of(new Creneau(0, 30), new Creneau(500, 530));

        assertInfaisable(cas);
    }

    // ---------- Objectif ----------

    @Test
    void favoriseLeMemePraticien() {
        Cas cas = new Cas().etape(1, 1, 1, 1).etape(2, 1, 1, 2);
        cas.praticiens = List.of(new Praticien(1, Set.of(1), LIBRE), new Praticien(2, Set.of(1), LIBRE));

        ResultatSolveur resultat = solveur.lancerCalcul(cas.instance());

        assertEquals(StatutSolution.OPTIMALE, resultat.statut());
        assertEquals(resultat.rendezVous().get(0).praticienId(), resultat.rendezVous().get(1).praticienId());
        // alpha * 60 + beta * 0 - gamma * 1 = 60 - 30
        assertEquals(30, resultat.valeurObjectif());
    }

    // ---------- Cas impossibles ----------

    @Test
    void aucunPraticienCompetentDonneInfaisable() {
        Cas cas = new Cas().etape(1, 1, 1, 1);
        cas.praticiens = List.of(new Praticien(1, Set.of(99), LIBRE));

        assertInfaisable(cas);
    }

    @Test
    void equipementRequisMaisAbsentDonneInfaisable() {
        Cas cas = new Cas().etape(1, 1, 1, 1);
        cas.types = List.of(new TypeRdv(1, 30, 1, Set.of(1), Set.of(7)));

        assertInfaisable(cas);
    }

    @Test
    void horizonTropCourtDonneInfaisable() {
        Cas cas = new Cas().etape(1, 1, 1, 1);
        cas.horizon = 20;

        assertInfaisable(cas);
    }

    @Test
    void refusePlusieursCategoriesDEquipement() {
        Cas cas = new Cas().etape(1, 1, 1, 1);
        cas.types = List.of(new TypeRdv(1, 30, 1, Set.of(1), Set.of(7, 8)));

        assertThrows(IllegalArgumentException.class, () -> solveur.lancerCalcul(cas.instance()));
    }

    @Test
    void refuseUnParcoursPartageEntreDeuxPatients() {
        Cas cas = new Cas().etape(1, 1, 1, 1).etape(2, 2, 1, 2);

        assertThrows(IllegalArgumentException.class, () -> solveur.lancerCalcul(cas.instance()));
    }

    // ---------- Données synthétiques ----------

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 42, 2026})
    void lePlanningGenereRespecteToutesLesContraintes(long graine) {
        InstanceProbleme instance = new GenerateurDonnees().genererInstance(8, 4, 3, graine);

        ResultatSolveur resultat = solveur.lancerCalcul(instance);

        assertTrue(resultat.statut() == StatutSolution.OPTIMALE
                || resultat.statut() == StatutSolution.REALISABLE, "statut " + resultat.statut());
        assertEquals(List.of(), verificateur.verifier(instance, resultat.rendezVous()));
    }

    @Test
    void leVerificateurDetecteUnPlanningFaux() {
        Cas cas = new Cas().deuxDeTout().etape(1, 1, 1, 1).etape(2, 2, 2, 1);
        List<RendezVous> faux = List.of(
                new RendezVous(1, 1, 1, 1, null, 0, 30),
                new RendezVous(2, 2, 1, 2, null, 10, 40)); // même praticien en même temps

        assertEquals(List.of("Chevauchement entre les étapes 1 et 2"),
                verificateur.verifier(cas.instance(), faux));
    }

    // ---------- Outils ----------

    private Map<Integer, RendezVous> resoudre(Cas cas) {
        InstanceProbleme instance = cas.instance();
        ResultatSolveur resultat = solveur.lancerCalcul(instance);
        assertEquals(StatutSolution.OPTIMALE, resultat.statut());
        assertEquals(List.of(), verificateur.verifier(instance, resultat.rendezVous()));
        Map<Integer, RendezVous> parEtape = new HashMap<>();
        resultat.rendezVous().forEach(r -> parEtape.put(r.etapeId(), r));
        return parEtape;
    }

    private void assertInfaisable(Cas cas) {
        ResultatSolveur resultat = solveur.lancerCalcul(cas.instance());
        assertEquals(StatutSolution.INFAISABLE, resultat.statut());
        assertTrue(resultat.rendezVous().isEmpty());
    }

    private static boolean seChevauchent(RendezVous a, RendezVous b) {
        return a.debut() < b.fin() && b.debut() < a.fin();
    }

    /** Petite instance modifiable : par défaut 2 patients, 1 praticien, 1 salle, 1 type de 30 min. */
    private static class Cas {
        int horizon = 1000;
        List<Creneau> dispoPatient = LIBRE;
        List<Praticien> praticiens = List.of(new Praticien(1, Set.of(1), LIBRE));
        List<Salle> salles = List.of(new Salle(1, LIBRE));
        List<Equipement> equipements = List.of();
        List<TypeRdv> types = List.of(new TypeRdv(1, 30, 1, Set.of(1), Set.of()));
        final List<Etape> etapes = new ArrayList<>();

        Cas deuxDeTout() {
            praticiens = List.of(new Praticien(1, Set.of(1), LIBRE), new Praticien(2, Set.of(1), LIBRE));
            salles = List.of(new Salle(1, LIBRE), new Salle(2, LIBRE));
            types = List.of(new TypeRdv(1, 30, 1, Set.of(1, 2), Set.of()));
            return this;
        }

        Cas etape(int id, int patient, int parcours, int ordre) {
            return etape(id, patient, parcours, ordre, null, null);
        }

        Cas etape(int id, int patient, int parcours, int ordre, Integer min, Integer max) {
            etapes.add(new Etape(id, parcours, patient, ordre, 1, min, max));
            return this;
        }

        InstanceProbleme instance() {
            return new InstanceProbleme(horizon,
                    List.of(new Patient(1, dispoPatient), new Patient(2, dispoPatient)),
                    praticiens, salles, equipements, types, etapes);
        }
    }
}
