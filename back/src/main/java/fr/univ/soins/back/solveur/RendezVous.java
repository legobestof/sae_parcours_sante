package fr.univ.soins.back.solveur;

/** equipementId vaut null si le type de rendez-vous n'en requiert pas. */
public record RendezVous(int etapeId, int patientId, int praticienId, int salleId,
                         Integer equipementId, int debut, int fin) {}
