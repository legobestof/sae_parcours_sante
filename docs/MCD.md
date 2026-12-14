::: mermaid
    erDiagram
        PATIENT ||--o| PARCOURS : possede
        PARCOURS ||--|{ ETAPE : contient
        TYPE_RDV ||--o{ ETAPE : definit
        COMPETENCE ||--o{ TYPE_RDV : requise
        PLANNING ||--o{ RENDEZ_VOUS : regroupe
        ETAPE ||--o{ RENDEZ_VOUS : planifiee
        PRATICIEN ||--o{ RENDEZ_VOUS : assure
        SALLE ||--o{ RENDEZ_VOUS : accueille
        EQUIPEMENT o|--o{ RENDEZ_VOUS : mobilise
        PRATICIEN ||--o{ PRATICIEN_COMPETENCE : possede
        COMPETENCE ||--o{ PRATICIEN_COMPETENCE : maitrisee
        TYPE_RDV ||--o{ TYPE_RDV_SALLE : compatibilite
        SALLE ||--o{ TYPE_RDV_SALLE : compatibilite
        TYPE_RDV ||--o{ TYPE_RDV_EQUIPEMENT : besoin
        CATEGORIE_EQUIPEMENT ||--o{ TYPE_RDV_EQUIPEMENT : categorie
        CATEGORIE_EQUIPEMENT ||--o{ EQUIPEMENT : classe
        PATIENT ||--o{ DISPONIBILITE_PATIENT : disponibilite
        PRATICIEN ||--o{ DISPONIBILITE_PRATICIEN : disponibilite
        SALLE ||--o{ DISPONIBILITE_SALLE : disponibilite
        EQUIPEMENT ||--o{ DISPONIBILITE_EQUIPEMENT : disponibilite
        PATIENT |o--o| UTILISATEUR : compte
        PRATICIEN |o--o| UTILISATEUR : compte
:::