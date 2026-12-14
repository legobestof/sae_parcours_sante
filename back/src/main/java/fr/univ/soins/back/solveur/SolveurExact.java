package fr.univ.soins.back.solveur;

import com.google.ortools.Loader;
import com.google.ortools.sat.BoolVar;
import com.google.ortools.sat.CpModel;
import com.google.ortools.sat.CpSolver;
import com.google.ortools.sat.CpSolverStatus;
import com.google.ortools.sat.IntVar;
import com.google.ortools.sat.IntervalVar;
import com.google.ortools.sat.LinearExpr;
import com.google.ortools.sat.LinearExprBuilder;
import com.google.ortools.sat.Literal;
import fr.univ.soins.back.solveur.InstanceProbleme.*;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Résolution exacte du modèle avec OR-Tools CP-SAT. */
public class SolveurExact implements Solveur {

    static {
        Loader.loadNativeLibraries();
    }

    private final int tempsLimite;
    private final FonctionObjectif objectif;

    public SolveurExact(int tempsLimiteSecondes, FonctionObjectif objectif) {
        this.tempsLimite = tempsLimiteSecondes;
        this.objectif = objectif;
    }

    @Override
    public ResultatSolveur lancerCalcul(InstanceProbleme instance) {
        return new Modele(instance).resoudre();
    }

    /** Un modèle par appel : le solveur reste sans état, donc utilisable comme bean Spring. */
    private final class Modele {
        private final InstanceProbleme inst;
        private final CpModel model = new CpModel();
        private final Map<Integer, Patient> patients;
        private final Map<Integer, TypeRdv> types;

        // Variables de décision, indexées par id d'étape
        private final Map<Integer, IntVar> debuts = new HashMap<>();             // s_e
        private final Map<Integer, LinearExpr> fins = new HashMap<>();           // f_e
        private final Map<Integer, Map<Integer, BoolVar>> x = new HashMap<>();   // praticien
        private final Map<Integer, Map<Integer, BoolVar>> y = new HashMap<>();   // salle
        private final Map<Integer, Map<Integer, BoolVar>> z = new HashMap<>();   // équipement

        // Intervalles occupés par chaque ressource exclusive (contrainte 12)
        private final Map<String, List<IntervalVar>> occupation = new HashMap<>();

        Modele(InstanceProbleme inst) {
            this.inst = inst;
            this.patients = indexer(inst.patients(), Patient::id);
            this.types = indexer(inst.types(), TypeRdv::id);
        }

        ResultatSolveur resoudre() {
            for (Etape e : inst.etapes()) {
                if (!ajouterEtape(e)) {
                    // Durée supérieure à l'horizon : aucun domaine possible pour s_e
                    return new ResultatSolveur(StatutSolution.INFAISABLE, 0, Double.NaN, List.of());
                }
            }
            occupation.values().forEach(model::addNoOverlap);
            ajouterObjectif(ajouterPrecedences());

            CpSolver solver = new CpSolver();
            solver.getParameters()
                    .setMaxTimeInSeconds(tempsLimite)
                    .setRandomSeed(42);
            CpSolverStatus statut = solver.solve(model);

            return switch (statut) {
                case OPTIMAL -> extraire(solver, StatutSolution.OPTIMALE);
                case FEASIBLE -> extraire(solver, StatutSolution.REALISABLE);
                case INFEASIBLE -> vide(solver, StatutSolution.INFAISABLE);
                case UNKNOWN -> vide(solver, StatutSolution.INCONNU);
                default -> throw new IllegalStateException("Modèle invalide : " + model.validate());
            };
        }

        private boolean ajouterEtape(Etape e) {
            TypeRdv type = exiger(types, e.typeRdvId(), "type de rendez-vous");
            Patient patient = exiger(patients, e.patientId(), "patient");
            if (type.categoriesRequises().size() > 1) {
                throw new IllegalArgumentException(
                        "Type " + type.id() + " : une seule catégorie d'équipement est gérée (section 5.4)");
            }
            int duree = type.duree();
            if (duree > inst.horizon()) {
                return false;
            }

            // (1) et (2) : f_e = s_e + d_e, dans [0, H]
            IntVar debut = model.newIntVar(0, inst.horizon() - duree, "s_" + e.id());
            debuts.put(e.id(), debut);
            fins.put(e.id(), LinearExpr.affine(debut, 1, duree));

            // Patient : toujours présent
            IntervalVar intervalle = model.newFixedSizeIntervalVar(debut, duree, "i_" + e.id());
            occuper("patient" + patient.id(), intervalle);
            respecterDisponibilites(e, duree, patient.disponibilites(), model.trueLiteral());

            // (3) et (4) : exactement un praticien compétent
            Map<Integer, BoolVar> xe = new LinkedHashMap<>();
            for (Praticien m : inst.praticiens()) {
                if (m.competences().contains(type.competence())) {
                    xe.put(m.id(), affecter(e, duree, "praticien" + m.id(), m.disponibilites()));
                }
            }
            model.addExactlyOne(xe.values().toArray(new Literal[0]));
            x.put(e.id(), xe);

            // (5) et (6) : exactement une salle compatible
            Map<Integer, BoolVar> ye = new LinkedHashMap<>();
            for (Salle s : inst.salles()) {
                if (type.sallesCompatibles().contains(s.id())) {
                    ye.put(s.id(), affecter(e, duree, "salle" + s.id(), s.disponibilites()));
                }
            }
            model.addExactlyOne(ye.values().toArray(new Literal[0]));
            y.put(e.id(), ye);

            // (7) et (8) : une unité de la catégorie requise, sinon rien
            Map<Integer, BoolVar> ze = new LinkedHashMap<>();
            for (int categorie : type.categoriesRequises()) {
                for (Equipement q : inst.equipements()) {
                    if (q.categorie() == categorie) {
                        ze.put(q.id(), affecter(e, duree, "equipement" + q.id(), q.disponibilites()));
                    }
                }
                model.addExactlyOne(ze.values().toArray(new Literal[0]));
            }
            z.put(e.id(), ze);
            return true;
        }

        /** Crée la variable d'affectation d'une ressource à une étape, avec ses contraintes. */
        private BoolVar affecter(Etape e, int duree, String ressource, List<Creneau> disponibilites) {
            BoolVar choisi = model.newBoolVar(ressource + "_e" + e.id());
            IntervalVar intervalle = model.newOptionalFixedSizeIntervalVar(
                    debuts.get(e.id()), duree, choisi, "i_" + ressource + "_e" + e.id());
            occuper(ressource, intervalle);
            respecterDisponibilites(e, duree, disponibilites, choisi);
            return choisi;
        }

        /**
         * (9) à (11) : si la ressource est utilisée, le rendez-vous tient entièrement dans
         * un de ses créneaux. onlyEnforceIf remplace la constante "big M".
         */
        private void respecterDisponibilites(Etape e, int duree, List<Creneau> creneaux, Literal utilisee) {
            IntVar debut = debuts.get(e.id());
            LinearExprBuilder choix = LinearExpr.newBuilder();
            for (Creneau c : creneaux) {
                if (c.fin() - c.debut() < duree) {
                    continue;
                }
                BoolVar v = model.newBoolVar("v_" + e.id());
                model.addGreaterOrEqual(debut, c.debut()).onlyEnforceIf(v);
                model.addLessOrEqual(debut, c.fin() - duree).onlyEnforceIf(v);
                choix.add(v);
            }
            // somme(v) = 1 si la ressource est utilisée, 0 sinon
            model.addEquality(choix, LinearExpr.newBuilder().add(utilisee));
        }

        /** (13) et (14). Renvoie les couples d'étapes successives. */
        private List<Etape[]> ajouterPrecedences() {
            List<Etape[]> successions = new ArrayList<>();
            Map<Integer, List<Etape>> parcours = inst.etapes().stream()
                    .collect(Collectors.groupingBy(Etape::parcoursId, TreeMap::new, Collectors.toList()));
            for (List<Etape> etapes : parcours.values()) {
                etapes.sort(Comparator.comparingInt(Etape::ordre));
                if (etapes.stream().map(Etape::patientId).distinct().count() > 1
                        || etapes.stream().map(Etape::ordre).distinct().count() < etapes.size()) {
                    throw new IllegalArgumentException(
                            "Un parcours a un seul patient et des ordres tous différents");
                }
                for (int i = 1; i < etapes.size(); i++) {
                    Etape e = etapes.get(i - 1);
                    Etape f = etapes.get(i);
                    int min = f.delaiMin() == null ? 0 : Math.max(0, f.delaiMin());
                    model.addGreaterOrEqual(attente(e, f), min);
                    if (f.delaiMax() != null) {
                        model.addLessOrEqual(attente(e, f), f.delaiMax());
                    }
                    successions.add(new Etape[] {e, f});
                }
            }
            return successions;
        }

        /** s_f - f_e */
        private LinearExpr attente(Etape e, Etape f) {
            return LinearExpr.newBuilder()
                    .add(debuts.get(f.id()))
                    .addTerm(fins.get(e.id()), -1)
                    .build();
        }

        /** (15) */
        private void ajouterObjectif(List<Etape[]> successions) {
            LinearExprBuilder cout = LinearExpr.newBuilder();

            // alpha * L_p, avec L_p = max(f_e) - min(s_e) pour chaque patient
            inst.etapes().stream()
                    .collect(Collectors.groupingBy(Etape::patientId, TreeMap::new, Collectors.toList()))
                    .forEach((patientId, etapes) -> {
                        IntVar premier = model.newIntVar(0, inst.horizon(), "min_" + patientId);
                        IntVar dernier = model.newIntVar(0, inst.horizon(), "max_" + patientId);
                        model.addMinEquality(premier,
                                etapes.stream().map(e -> debuts.get(e.id())).toArray(IntVar[]::new));
                        model.addMaxEquality(dernier,
                                etapes.stream().map(e -> fins.get(e.id())).toArray(LinearExpr[]::new));
                        cout.addTerm(dernier, objectif.alpha());
                        cout.addTerm(premier, -objectif.alpha());
                    });

            for (Etape[] paire : successions) {
                // beta * W
                cout.addTerm(attente(paire[0], paire[1]), objectif.beta());

                // - gamma * C : "meme" vaut 1 si le même praticien suit les deux étapes
                Map<Integer, BoolVar> xf = x.get(paire[1].id());
                x.get(paire[0].id()).forEach((praticien, xe) -> {
                    BoolVar autre = xf.get(praticien);
                    if (autre == null) {
                        return;
                    }
                    BoolVar meme = model.newBoolVar("c_" + paire[1].id() + "_" + praticien);
                    model.addImplication(meme, xe);
                    model.addImplication(meme, autre);
                    model.addBoolOr(new Literal[] {meme, xe.not(), autre.not()});
                    cout.addTerm(meme, -objectif.gamma());
                });
            }
            model.minimize(cout);
        }

        private ResultatSolveur extraire(CpSolver solver, StatutSolution statut) {
            List<RendezVous> rdvs = new ArrayList<>();
            for (Etape e : inst.etapes()) {
                int debut = (int) solver.value(debuts.get(e.id()));
                rdvs.add(new RendezVous(e.id(), e.patientId(),
                        choisi(solver, x.get(e.id())),
                        choisi(solver, y.get(e.id())),
                        choisi(solver, z.get(e.id())),
                        debut, debut + types.get(e.typeRdvId()).duree()));
            }
            rdvs.sort(Comparator.comparingInt(RendezVous::debut).thenComparingInt(RendezVous::etapeId));
            return new ResultatSolveur(statut, solver.wallTime(), solver.objectiveValue(), List.copyOf(rdvs));
        }

        private ResultatSolveur vide(CpSolver solver, StatutSolution statut) {
            return new ResultatSolveur(statut, solver.wallTime(), Double.NaN, List.of());
        }

        private Integer choisi(CpSolver solver, Map<Integer, BoolVar> variables) {
            return variables.entrySet().stream()
                    .filter(v -> solver.booleanValue(v.getValue()))
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .orElse(null);
        }

        private void occuper(String ressource, IntervalVar intervalle) {
            occupation.computeIfAbsent(ressource, r -> new ArrayList<>()).add(intervalle);
        }
    }

    private static <T> Map<Integer, T> indexer(List<T> elements, Function<T, Integer> id) {
        return elements.stream().collect(Collectors.toMap(id, Function.identity()));
    }

    private static <T> T exiger(Map<Integer, T> index, int id, String nom) {
        T valeur = index.get(id);
        if (valeur == null) {
            throw new IllegalArgumentException("Référence inconnue : " + nom + " " + id);
        }
        return valeur;
    }
}
