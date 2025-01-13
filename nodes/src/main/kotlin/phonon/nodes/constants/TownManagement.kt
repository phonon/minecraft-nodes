/**
 * Enum statuses for town management functions
 * 
 */

package phonon.nodes.constants

// town create errors
public val ErrorTownExists = Exception("O nome da cidade já existe")
public val ErrorPlayerHasTown = Exception("Jogador já em uma cidade")
public val ErrorTerritoryOwned = Exception("Território já tem cidade") // doubles as territory claim error

// town territory claim/unclaim errors
// ErrorTerritoryOwned doubles as error