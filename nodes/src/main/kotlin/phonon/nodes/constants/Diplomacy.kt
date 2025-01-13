/**
 * Constants for diplomatic relations
 * (town, nation ally/enemy functions)
 */

package phonon.nodes.constants

/**
 * Simple relationship groups:
 * Town - contains town residents
 * Ally - contains nation towns and other allies
 * Neutral - neutral towns, or players with no town
 * Enemy - enemy towns
 */
public enum class DiplomaticRelationship {
    TOWN,
    NATION,
    ALLY,
    NEUTRAL,
    ENEMY
}

// constants for setting enemy
public val ErrorWarAllyOrTruce = Exception("Não pode declarar guerra contra aliados ou tréguas")
public val ErrorAlreadyEnemies = Exception("Já inimigos")
public val ErrorAlreadyAllies = Exception("Já aliados")

// constants for adding/removing ally
public val ErrorNotAllies = Exception("Não aliados")

// constants for adding/remove truce
public val ErrorAlreadyTruce = Exception("Já trégua")