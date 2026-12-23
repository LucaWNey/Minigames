package fr.neyuux.minigames.elo.performance_calculator;

import fr.neyuux.minigames.elo.EloConfig;
import fr.neyuux.minigames.elo.EloRating;
import fr.neyuux.minigames.elo.MatchRecord;

import java.util.Map;
import java.util.UUID;

/**
 * Stratégie de calcul de la performance normalisée (dans [-1.0, +1.0]) pour chaque joueur d'une partie.
 * Permet à chaque mini-jeu de définir son propre modèle de performance tout en réutilisant le moteur
 * commun (MMR caché, couplage LP anti-inflation, rangs dynamiques et persistance BDD).
 */
@FunctionalInterface
public interface PerformanceCalculator {

    Map<UUID, Double> calculate(MatchRecord record, Map<UUID, EloRating> currentRatings, EloConfig config);
}
