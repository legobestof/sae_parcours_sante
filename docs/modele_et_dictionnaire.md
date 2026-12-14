# Dictionnaire des données

| Table | Attributs | Rôle |
|---|---|---|
| PATIENT | id_patient UUID | Identifiant pseudonymisé ; aucune donnée nominative |
| PARCOURS | id_parcours, id_patient | Parcours unique d'un patient |
| COMPETENCE | id_competence, libelle | Référentiel des compétences |
| TYPE_RDV | id_type_rdv, duree_minutes, besoins, id_competence | Durée, besoins et compétence requise |
| ETAPE | id_etape, id_parcours, id_type_rdv, ordre, delai_min_minutes, delai_max_minutes | Étape ordonnée du parcours, avec délais min/max |
| PRATICIEN | id_praticien | Praticien (identifiant uniquement) |
| PRATICIEN_COMPETENCE | id_praticien, id_competence | Compétences possédées par un praticien (relation n-n) |
| UTILISATEUR | id_utilisateur, login, mot_de_passe_hash, role, id_patient nullable, id_praticien nullable | Compte d'authentification et rôle ; lié à un patient ou un praticien |
| SALLE | id_salle, type, capacite | Salle, type et capacité |
| CATEGORIE_EQUIPEMENT | categorie | Référentiel des catégories |
| EQUIPEMENT | id_equipement, categorie | Équipement physique et sa catégorie |
| TYPE_RDV_SALLE | id_type_rdv, id_salle | Compatibilité type de RDV / salle |
| TYPE_RDV_EQUIPEMENT | id_type_rdv, categorie | Catégories nécessaires à un type de RDV |
| DISPONIBILITE_PATIENT | id_disponibilite, id_patient, debut, fin | Plages de disponibilité d'un patient |
| DISPONIBILITE_PRATICIEN | id_disponibilite, id_praticien, debut, fin | Plages de disponibilité d'un praticien |
| DISPONIBILITE_SALLE | id_disponibilite, id_salle, debut, fin | Plages de disponibilité d'une salle |
| DISPONIBILITE_EQUIPEMENT | id_disponibilite, id_equipement, debut, fin | Plages de disponibilité d'un équipement |
| PLANNING | id_planning, nom | Regroupe les rendez-vous d'une génération de planning |
| RENDEZ_VOUS | id_rdv, id_planning, id_etape, id_praticien, id_salle, id_equipement nullable, date_rdv, heure_debut, heure_fin | Affectation planifiée d'une étape (une fois par planning) |