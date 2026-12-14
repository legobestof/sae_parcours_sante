import argparse
import os
import random
from datetime import date, datetime, time, timedelta
from uuid import uuid4

import psycopg


COMPETENCES = ("Cardiologie", "Radiologie", "Dermatologie", "Pediatrie")
CATEGORIES_EQUIPEMENT = ("Echographie", "Scanner")


def entier_positif(value: str) -> int:
    nombre = int(value)
    if nombre < 1:
        raise argparse.ArgumentTypeError("la valeur doit être supérieure à zéro")
    return nombre


def generer_donnees(nombre_patients: int, graine: int | None = None) -> None:
    hasard = random.Random(graine)
    configuration = {
        "host": os.getenv("PGHOST", "localhost"),
        "port": os.getenv("PGPORT", "5432"),
        "dbname": os.getenv("PGDATABASE", "soins"),
        "user": os.getenv("PGUSER", "postgres"),
        "password": os.getenv("PGPASSWORD", "postgres"),
    }

    with psycopg.connect(**configuration) as connexion:
        with connexion.cursor() as curseur:
            for libelle in COMPETENCES:
                curseur.execute(
                    """
                    INSERT INTO competence (libelle) VALUES (%s)
                    ON CONFLICT (libelle) DO NOTHING
                    """,
                    (libelle,),
                )
            curseur.execute(
                "SELECT id_competence, libelle FROM competence WHERE libelle = ANY(%s)",
                (list(COMPETENCES),),
            )
            competences = {libelle: identifiant for identifiant, libelle in curseur.fetchall()}

            for categorie in CATEGORIES_EQUIPEMENT:
                curseur.execute(
                    """
                    INSERT INTO categorie_equipement (categorie) VALUES (%s)
                    ON CONFLICT (categorie) DO NOTHING
                    """,
                    (categorie,),
                )

            praticiens_par_competence: dict[int, list[int]] = {
                identifiant: [] for identifiant in competences.values()
            }
            for index in range(len(COMPETENCES) * 2):
                competence_id = competences[COMPETENCES[index % len(COMPETENCES)]]
                curseur.execute(
                    "INSERT INTO praticien DEFAULT VALUES RETURNING id_praticien"
                )
                praticien_id = curseur.fetchone()[0]
                praticiens_par_competence[competence_id].append(praticien_id)
                curseur.execute(
                    """
                    INSERT INTO praticien_competence (id_praticien, id_competence)
                    VALUES (%s, %s)
                    """,
                    (praticien_id, competence_id),
                )

            salles_par_type: dict[str, list[int]] = {"Consultation": [], "Imagerie": []}
            for type_salle, capacite in (("Consultation", 2), ("Imagerie", 1)):
                for _ in range(2):
                    curseur.execute(
                        """
                        INSERT INTO salle (type, capacite) VALUES (%s, %s)
                        RETURNING id_salle
                        """,
                        (type_salle, capacite),
                    )
                    salles_par_type[type_salle].append(curseur.fetchone()[0])

            equipements_par_categorie: dict[str, list[int]] = {
                categorie: [] for categorie in CATEGORIES_EQUIPEMENT
            }
            for categorie in CATEGORIES_EQUIPEMENT:
                for _ in range(2):
                    curseur.execute(
                        "INSERT INTO equipement (categorie) VALUES (%s) RETURNING id_equipement",
                        (categorie,),
                    )
                    equipements_par_categorie[categorie].append(curseur.fetchone()[0])

            types_rdv = []
            for index, libelle_competence in enumerate(COMPETENCES):
                competence_id = competences[libelle_competence]
                for nom, duree, categorie in (
                    ("Consultation", hasard.choice((20, 30, 45)), None),
                    ("Examen", hasard.choice((30, 45, 60)), CATEGORIES_EQUIPEMENT[index % 2]),
                ):
                    curseur.execute(
                        """
                        INSERT INTO type_rdv (duree_minutes, besoins, id_competence)
                        VALUES (%s, %s, %s)
                        RETURNING id_type_rdv
                        """,
                        (duree, f"{nom} de {libelle_competence}", competence_id),
                    )
                    type_rdv_id = curseur.fetchone()[0]
                    type_salle = "Imagerie" if categorie else "Consultation"
                    for salle_id in salles_par_type[type_salle]:
                        curseur.execute(
                            """
                            INSERT INTO type_rdv_salle (id_type_rdv, id_salle)
                            VALUES (%s, %s)
                            """,
                            (type_rdv_id, salle_id),
                        )
                    if categorie:
                        curseur.execute(
                            """
                            INSERT INTO type_rdv_equipement (id_type_rdv, categorie)
                            VALUES (%s, %s)
                            """,
                            (type_rdv_id, categorie),
                        )
                    types_rdv.append(
                        {
                            "id": type_rdv_id,
                            "competence_id": competence_id,
                            "duree": duree,
                            "categorie": categorie,
                            "salles": salles_par_type[type_salle],
                        }
                    )

            curseur.execute(
                "INSERT INTO planning (nom) VALUES (%s) RETURNING id_planning",
                (f"Génération {uuid4().hex[:8]}",),
            )
            planning_id = curseur.fetchone()[0]
            premier_jour = date.today()
            debut_journee = time(8, 0)
            fin_journee = time(18, 0)

            for index_patient in range(nombre_patients):
                jour = premier_jour + timedelta(days=index_patient)
                curseur.execute(
                    "INSERT INTO patient DEFAULT VALUES RETURNING id_patient"
                )
                patient_id = curseur.fetchone()[0]
                curseur.execute(
                    "INSERT INTO parcours (id_patient) VALUES (%s) RETURNING id_parcours",
                    (patient_id,),
                )
                parcours_id = curseur.fetchone()[0]
                curseur.execute(
                    """
                    INSERT INTO disponibilite_patient (id_patient, debut, fin)
                    VALUES (%s, %s, %s)
                    """,
                    (
                        patient_id,
                        datetime.combine(jour, debut_journee),
                        datetime.combine(jour, fin_journee),
                    ),
                )

                nombre_etapes = hasard.randint(2, 4)
                etapes = hasard.sample(types_rdv, nombre_etapes)
                for ordre, type_rdv in enumerate(etapes, start=1):
                    curseur.execute(
                        """
                        INSERT INTO etape
                            (id_parcours, id_type_rdv, ordre,
                             delai_min_minutes, delai_max_minutes)
                        VALUES (%s, %s, %s, %s, %s)
                        RETURNING id_etape
                        """,
                        (parcours_id, type_rdv["id"], ordre, 30, 180),
                    )
                    etape_id = curseur.fetchone()[0]

                    praticien_id = hasard.choice(
                        praticiens_par_competence[type_rdv["competence_id"]]
                    )
                    salle_id = hasard.choice(type_rdv["salles"])
                    equipement_id = (
                        hasard.choice(equipements_par_categorie[type_rdv["categorie"]])
                        if type_rdv["categorie"]
                        else None
                    )
                    debut_rdv = datetime.combine(jour, time(9, 0)) + timedelta(
                        minutes=(ordre - 1) * 100
                    )
                    fin_rdv = debut_rdv + timedelta(minutes=type_rdv["duree"])
                    curseur.execute(
                        """
                        INSERT INTO rendez_vous
                            (id_planning, id_etape, id_praticien, id_salle,
                             id_equipement, date_rdv, heure_debut, heure_fin)
                        VALUES (%s, %s, %s, %s, %s, %s, %s, %s)
                        """,
                        (
                            planning_id,
                            etape_id,
                            praticien_id,
                            salle_id,
                            equipement_id,
                            jour,
                            debut_rdv.time(),
                            fin_rdv.time(),
                        ),
                    )

                debut = datetime.combine(jour, debut_journee)
                fin = datetime.combine(jour, fin_journee)
                for praticien_ids in praticiens_par_competence.values():
                    for praticien_id in praticien_ids:
                        curseur.execute(
                            """
                            INSERT INTO disponibilite_praticien (id_praticien, debut, fin)
                            VALUES (%s, %s, %s)
                            """,
                            (praticien_id, debut, fin),
                        )
                for salle_ids in salles_par_type.values():
                    for salle_id in salle_ids:
                        curseur.execute(
                            """
                            INSERT INTO disponibilite_salle (id_salle, debut, fin)
                            VALUES (%s, %s, %s)
                            """,
                            (salle_id, debut, fin),
                        )
                for equipement_ids in equipements_par_categorie.values():
                    for equipement_id in equipement_ids:
                        curseur.execute(
                            """
                            INSERT INTO disponibilite_equipement
                                (id_equipement, debut, fin)
                            VALUES (%s, %s, %s)
                            """,
                            (equipement_id, debut, fin),
                        )


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Génère des données cohérentes dans la base PostgreSQL."
    )
    parser.add_argument(
        "--patients",
        type=entier_positif,
        default=10,
        help="nombre de patients à créer (défaut : 10)",
    )
    parser.add_argument(
        "--seed",
        type=int,
        help="graine aléatoire pour reproduire les mêmes choix",
    )
    arguments = parser.parse_args()
    generer_donnees(arguments.patients, arguments.seed)


if __name__ == "__main__":
    main()
