/**
 * Enum statuses for war functions
 */

package phonon.nodes.constants

// flag war attack errors
public val ErrorNoTerritory = Exception("[War/Guerra] Não há território aqui")
public val ErrorAlreadyUnderAttack = Exception("[War/Guerra] Chunk já está sob ataque")
public val ErrorAlreadyCaptured = Exception("[War/Guerra] Chunk já capturado pela cidade ou aliados")
public val ErrorTownBlacklisted = Exception("[War/Guerra] Não é possível atacar esta cidade (blacklisted)")
public val ErrorTownNotWhitelisted = Exception("[War/Guerra] Não é possível atacar esta cidade (não está whitelisted)")
public val ErrorNotEnemy = Exception("[War/Guerra] Chunk não pertence a um inimigo")
public val ErrorNotBorderTerritory = Exception("[War/Guerra] Só pode atacar territórios fronteiriços")
public val ErrorChunkNotEdge = Exception("[War/Guerra] Chunk não está na borda")
public val ErrorFlagTooHigh = Exception("[War/Guerra] Colocação da bandeira muito alta, não é possível criar bandeira")
public val ErrorSkyBlocked = Exception("[War/Guerra] A bandeira deve ver o céu")
public val ErrorTooManyAttacks = Exception("[War/Guerra] Você não pode atacar mais pedaços ao mesmo tempo")
public val ErrorAttackCustomCancel = Exception("[War/Guerra] Evento personalizado cancelado")