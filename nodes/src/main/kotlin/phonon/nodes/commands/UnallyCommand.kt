/**
 * Commands for breaking alliance with other towns, nations
 */

package phonon.nodes.commands

import org.bukkit.ChatColor
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.entity.Player
import phonon.nodes.Message
import phonon.nodes.Nodes
import phonon.nodes.constants.ErrorNotAllies
import phonon.nodes.objects.Nation
import phonon.nodes.objects.Town
import phonon.nodes.utils.string.filterTownOrNation

/**
 * @command /unally
 * Break alliances with towns or nations
 * 
 * @subcommand /unally [town]
 * Break alliance with a town
 * 
 * @subcommand /unally [nation]
 * Break alliance with a nation
 */
public class UnallyCommand : CommandExecutor, TabCompleter {

    override fun onCommand(sender: CommandSender, cmd: Command, commandLabel: String, args: Array<String>): Boolean {
        
        // no args, print help
        if ( args.size == 0 ) {
            printHelp(sender)
            return true
        }

        if ( !(sender is Player) ) {
            return true
        }

        val player: Player = sender
        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return true
        }
        
        val town = resident.town
        if ( town == null ) {
            return true
        }

        val nation = town.nation
        if ( nation !== null && town !== nation.capital ) {
            Message.error(player, "Somente a capital do país pode offer/accept alianças")
            return true
        }

        if ( resident !== town.leader && !town.officers.contains(resident) ) {
            Message.error(player, "Somente o líder e os oficiais podem offer/accept alianças")
            return true
        }

        parseTownOrNationName(player, args, town, nation)

        return true
    }

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<String>): List<String> {
        if ( args.size > 0 ) {
            return filterTownOrNation(args[0])
        }
        
        return listOf()
    }

    private fun printHelp(sender: CommandSender) {
        Message.print(sender, "[Nodes] Comandos aliados:")
        Message.print(sender, "/ally [town]${ChatColor.WHITE}: Offer/accept aliança com a cidade")
        Message.print(sender, "/ally [nation]${ChatColor.WHITE}: Offer/accept aliança com a nação")
        Message.print(sender, "/unally [town]${ChatColor.WHITE}: Romper aliança com a cidade")
        Message.print(sender, "/unally [nation]${ChatColor.WHITE}: Romper aliança com a cidade")
        return
    }

    private fun parseTownOrNationName(player: Player, args: Array<String>, town: Town, townNation: Nation?) {
        val target = args[0]

        // 1. try nation
        var otherNation = Nodes.nations.get(target)
        if ( otherNation !== null ) {
            breakAlliance(player, town, otherNation.capital, townNation, otherNation)
            return
        }

        // 2. try town
        //    if town has nation, use nation
        val otherTown = Nodes.towns.get(target)
        if ( otherTown !== null ) {
            otherNation = otherTown.nation
            if ( otherNation !== null ) {
                breakAlliance(player, town, otherNation.capital, townNation, otherNation)
            }
            else {
                breakAlliance(player, town, otherTown, townNation, otherNation)
            }
            return
        }
        
        Message.error(player, "A cidade ou nação \"${target}\" não existe")
    }

    // break alliance with other side
    private fun breakAlliance(player: Player, town: Town, other: Town, townNation: Nation?, otherNation: Nation?) {
        if ( town === other ) {
            Message.error(player, "Você não pode fazer um tratado de paz consigo mesmo.")
            return
        }

        val result = Nodes.removeAlly(town, other)
        if ( result.isSuccess ) {
            // add truce period
            Nodes.addTruce(town, other)

            // broadcast message
            val thisSide = if ( townNation !== null ) {
                townNation.name
            } else {
                town.name
            }

            val otherSide = if ( otherNation !== null ) {
                otherNation.name
            } else {
                other.name
            }
            
            Message.print(player, "${ChatColor.DARK_RED}${ChatColor.BOLD}${thisSide} encerrou sua aliança com ${otherSide}")
        }
        else {
            when ( result.exceptionOrNull() ) {
                ErrorNotAllies -> Message.error(player, "Você não está aliado a esta cidade ou nação")
            }
        }
    }
    
}
