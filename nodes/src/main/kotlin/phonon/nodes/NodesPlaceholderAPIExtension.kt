package org.phonon.nodes

import me.clip.placeholderapi.PlaceholderAPI
import me.clip.placeholderapi.expansion.PlaceholderExpansion
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin
import phonon.nodes.Nodes

class NodesPlaceholderAPIExtension(private val plugin: JavaPlugin) : PlaceholderExpansion() {

    companion object {
        private lateinit var instance: NodesPlaceholderAPIExtension
    }

    init {
        instance = this
    }

    override fun getIdentifier(): String {
        return "Nodes"
    }

    override fun getAuthor(): String {
        return "MaMatheus07"
    }

    override fun getVersion(): String {
        return plugin.description.version
    }

    override fun onPlaceholderRequest(player: Player, params: String): String {
        val town = Nodes.getTownFromPlayer(player)
        return if ( town != null ) {
            town.name
        } else {
            "Sem cidade"
        }
    }
}