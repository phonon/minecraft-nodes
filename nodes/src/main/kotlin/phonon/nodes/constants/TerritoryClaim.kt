/**
 * Enum statuses for result of claim/unclaim territory
 * for a town.
 * 
 * Allows printing/handling different error results of
 * claiming territory
 */

package phonon.nodes.constants

// claim errors
val ErrorTooManyClaims = Exception("A cidade tem muitas reivindicações")
val ErrorTerritoryNotConnected = Exception("Território não conectado às reivindicações da cidade")
val ErrorTerritoryHasClaim = Exception("Território já tem cidade")

// unclaim errors
val ErrorTerritoryIsTownHome = Exception("Território é cidade natal")
val ErrorTerritoryNotInTown = Exception("O território não pertence à cidade")