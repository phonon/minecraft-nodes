/**
 * Enum statuses for nation management functions
 * 
 */

package phonon.nodes.constants

// exceptions during nation creation
public val ErrorNationExists = Exception("O nome da nação já existe")
public val ErrorTownHasNation = Exception("A cidade já tem uma nação")
public val ErrorPlayerHasNation = Exception("O jogador já tem uma nação")
public val ErrorPlayerNotInTown = Exception("Jogador não está nesta cidade")
public val ErrorNationDoesNotHaveTown = Exception("Nação não tem cidade")

// exception during loading nation
public val ErrorTownDoesNotExist = Exception("A cidade não existe")