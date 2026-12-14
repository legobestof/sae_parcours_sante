package fr.univ.soins.back.solveur;

import fr.univ.soins.back.solveur.InstanceProbleme.*;

import java.util.*;

/** Contrôle un planning sans utiliser OR-Tools. Une liste vide signifie un planning valide. */
public class VerificateurContraintes {

    public List<String> verifier(InstanceProbleme inst, List<RendezVous> rdvs) {
        List<String> erreurs = new ArrayList<>();
        Map<Integer, RendezVous> parEtape = new HashMap<>();
        for (RendezVous r : rdvs) {
            if (parEtape.put(r.etapeId(), r) != null) {
                erreurs.add("Étape planifiée deux fois : " + r.etapeId());
            }
        }
        if (rdvs.size() != inst.etapes().size()) {
            erreurs.add("Nombre de rendez-vous différent du nombre d'étapes");
        }

        for (Etape e : inst.etapes()) {
            RendezVous r = parEtape.get(e.id());
            if (r == null) {
                erreurs.add("Étape non planifiée : " + e.id());
                continue;
            }
            TypeRdv type = inst.types().stream().filter(t -> t.id() == e.typeRdvId()).findFirst().orElseThrow();
            String ctx = "Étape " + e.id() + " : ";

            if (r.fin() - r.debut() != type.duree()) erreurs.add(ctx + "durée incorrecte");
            if (r.debut() < 0 || r.fin() > inst.horizon()) erreurs.add(ctx + "hors horizon");
            if (r.patientId() != e.patientId()) erreurs.add(ctx + "mauvais patient");

            inst.patients().stream().filter(p -> p.id() == r.patientId()).findFirst()
                    .filter(p -> disponible(p.disponibilites(), r))
                    .ifPresentOrElse(p -> {}, () -> erreurs.add(ctx + "patient indisponible"));

            inst.praticiens().stream().filter(m -> m.id() == r.praticienId()).findFirst()
                    .filter(m -> m.competences().contains(type.competence()) && disponible(m.disponibilites(), r))
                    .ifPresentOrElse(m -> {}, () -> erreurs.add(ctx + "praticien incompétent ou indisponible"));

            inst.salles().stream().filter(s -> s.id() == r.salleId()).findFirst()
                    .filter(s -> type.sallesCompatibles().contains(s.id()) && disponible(s.disponibilites(), r))
                    .ifPresentOrElse(s -> {}, () -> erreurs.add(ctx + "salle incompatible ou indisponible"));

            if (type.categoriesRequises().isEmpty()) {
                if (r.equipementId() != null) erreurs.add(ctx + "équipement inutile");
            } else {
                inst.equipements().stream()
                        .filter(q -> r.equipementId() != null && q.id() == r.equipementId()).findFirst()
                        .filter(q -> type.categoriesRequises().contains(q.categorie())
                                && disponible(q.disponibilites(), r))
                        .ifPresentOrElse(q -> {}, () -> erreurs.add(ctx + "équipement absent ou indisponible"));
            }
        }

        verifierChevauchements(rdvs, erreurs);
        verifierParcours(inst, parEtape, erreurs);
        return erreurs;
    }

    private boolean disponible(List<Creneau> creneaux, RendezVous r) {
        return creneaux.stream().anyMatch(c -> c.debut() <= r.debut() && r.fin() <= c.fin());
    }

    private void verifierChevauchements(List<RendezVous> rdvs, List<String> erreurs) {
        for (int i = 0; i < rdvs.size(); i++) {
            for (int j = i + 1; j < rdvs.size(); j++) {
                RendezVous a = rdvs.get(i);
                RendezVous b = rdvs.get(j);
                boolean simultanes = a.debut() < b.fin() && b.debut() < a.fin();
                boolean partage = a.patientId() == b.patientId()
                        || a.praticienId() == b.praticienId()
                        || a.salleId() == b.salleId()
                        || (a.equipementId() != null && a.equipementId().equals(b.equipementId()));
                if (simultanes && partage) {
                    erreurs.add("Chevauchement entre les étapes " + a.etapeId() + " et " + b.etapeId());
                }
            }
        }
    }

    private void verifierParcours(InstanceProbleme inst, Map<Integer, RendezVous> parEtape, List<String> erreurs) {
        List<Etape> triees = inst.etapes().stream()
                .sorted(Comparator.comparingInt(Etape::parcoursId).thenComparingInt(Etape::ordre))
                .toList();
        for (int i = 1; i < triees.size(); i++) {
            Etape e = triees.get(i - 1);
            Etape f = triees.get(i);
            RendezVous a = parEtape.get(e.id());
            RendezVous b = parEtape.get(f.id());
            if (e.parcoursId() != f.parcoursId() || a == null || b == null) {
                continue;
            }
            int attente = b.debut() - a.fin();
            if (attente < 0
                    || (f.delaiMin() != null && attente < f.delaiMin())
                    || (f.delaiMax() != null && attente > f.delaiMax())) {
                erreurs.add("Ordre ou délai non respecté avant l'étape " + f.id());
            }
        }
    }
}
