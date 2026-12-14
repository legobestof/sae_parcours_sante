# Modèle logique de données

`PK` : clé primaire ; `FK` : clé étrangère.

- PATIENT(**id_patient** UUID) — identifiant pseudonymisé uniquement.
- PARCOURS(**id_parcours**, id_patient FK UNIQUE).
- COMPETENCE(**id_competence**, libelle).
- TYPE_RDV(**id_type_rdv**, duree_minutes, besoins, id_competence FK).
- ETAPE(**id_etape**, id_parcours FK, id_type_rdv FK, ordre, delai_min_minutes, delai_max_minutes).
- PRATICIEN(**id_praticien**).
- SALLE(**id_salle**, type, capacite).
- CATEGORIE_EQUIPEMENT(**categorie**).
- EQUIPEMENT(**id_equipement**, categorie FK).
- TYPE_RDV_SALLE(**id_type_rdv** FK, **id_salle** FK).
- TYPE_RDV_EQUIPEMENT(**id_type_rdv** FK, **categorie** FK).
- DISPONIBILITE_PATIENT(**id_disponibilite**, id_patient FK, debut, fin).
- DISPONIBILITE_PRATICIEN(**id_disponibilite**, id_praticien FK, debut, fin).
- DISPONIBILITE_SALLE(**id_disponibilite**, id_salle FK, debut, fin).
- DISPONIBILITE_EQUIPEMENT(**id_disponibilite**, id_equipement FK, debut, fin).
- PLANNING(**id_planning**, nom).
- RENDEZ_VOUS(**id_rdv**, id_planning FK, id_etape FK, id_praticien FK, id_salle FK, id_equipement FK NULL, date_rdv, heure_debut, heure_fin) — UNIQUE(id_etape, id_planning).
- PRATICIEN_COMPETENCE(**id_praticien** FK, **id_competence** FK).
- UTILISATEUR(**id_utilisateur**, login UNIQUE, mot_de_passe_hash, role, id_patient FK UNIQUE NULL, id_praticien FK UNIQUE NULL).
## Règles
- Un patient possède au plus un parcours ; un parcours contient une ou plusieurs étapes.
- Chaque étape correspond à un type de rendez-vous.
- Un type de rendez-vous stocke sa durée, ses besoins et une compétence requise.
- Un praticien peut avoir plusieurs compétences (PRATICIEN_COMPETENCE) ; il doit posséder la compétence requise par le type de rendez-vous.
- Les salles compatibles sont définies par TYPE_RDV_SALLE.
- Les catégories d'équipements requises sont définies par TYPE_RDV_EQUIPEMENT.
- Un planning regroupe des rendez-vous ; une étape est planifiée au plus une fois par planning.
- Un rendez-vous affecte une étape, un praticien et une salle ; l'équipement est facultatif.
- La date et les heures sont directement stockées dans RENDEZ_VOUS.
- Aucun nom, prénom ou date de naissance n'est enregistré pour les patients.

## Limite assumée
Un rendez-vous ne peut référencer qu'un seul équipement. Si plusieurs équipements sont nécessaires simultanément, remplacer `id_equipement` dans RENDEZ_VOUS par une table d'association RENDEZ_VOUS_EQUIPEMENT.