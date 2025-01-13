/**
 * Commands for offering/accepting alliances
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
import phonon.nodes.objects.Nation
import phonon.nodes.objects.Town
import phonon.nodes.utils.string.filterTownOrNation
import phonon.nodes.war.*

/**
 * @command /ally
 * Offer or break alliances with towns or nations
 * 
 * @subcommand /ally [town]
 * Offer alliance to a town
 * 
 * @subcommand /ally [nation]
 * Offer alliance to a nation
 */
public class AllyCommand : CommandExecutor, TabCompleter {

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
            Message.error(player, "Somente a capital do país pode oferecer/aceitar alianças")
            return true
        }

        if ( resident !== town.leader && !town.officers.contains(resident) ) {
            Message.error(player, "Somente o líder e os oficiais podem oferecer/aceitar alianças")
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
        Message.print(sender, "/unally [nation]${ChatColor.WHITE}: Romper aliança com a nação")
        return
    }

    private fun parseTownOrNationName(player: Player, args: Array<String>, town: Town, townNation: Nation?) {
        val target = args[0]

        // 1. try nation
        var otherNation = Nodes.nations.get(target)
        if ( otherNation !== null ) {
            offerAlliance(player, town, otherNation.capital, townNation, otherNation)
            return
        }

        // 2. try town
        //    if town has nation, use nation
        val otherTown = Nodes.towns.get(target)
        if ( otherTown !== null ) {
            otherNation = otherTown.nation
            if ( otherNation !== null ) {
                offerAlliance(player, town, otherNation.capital, townNation, otherNation)
            }
            else {
                offerAlliance(player, town, otherTown, townNation, otherNation)
            }
            return
        }
        
        Message.error(player, "Cidade ou nação \"${target}\" não existe")
    }

    // offer alliance, other side must offer alliance to accept
    private fun offerAlliance(player: Player, town: Town, other: Town, townNation: Nation?, otherNation: Nation?) {
        if ( town === other ) {
            Message.error(player, "Você não pode fazer um tratado de paz consigo mesmo.")
            return
        }
        
        val result = Alliance.request(town, other)
        if ( result.isSuccess ) {
            val thisSideName = if ( townNation !== null ) {
                townNation.name
            } else {
                town.name
            }

            val otherSideName = if ( otherNation !== null ) {
                otherNation.name
            } else {
                other.name
            }

            when ( result.getOrNull() ) {

                // message that alliance is being requested
                AllianceRequest.NEW -> {
                    val thisSideMsg = "Você está oferecendo uma aliança para ${otherSideName}"
                    for ( r in town.residents ) {
                        val player = r.player()
                        if ( player !== null ) {
                            Message.print(player, thisSideMsg)
                        }
                    }

                    val otherSideMsg = "${thisSideName} está oferecendo uma aliança, use \"/ally ${thisSideName}\" para aceitar"
                    for ( r in other.residents ) {
                        val player = r.player()
                        if ( player !== null ) {
                            Message.print(player, otherSideMsg)
                        }
                    }
                }

                // broadcast that alliance was created
                AllianceRequest.ACCEPTED -> {
                    Message.broadcast("${thisSideName} formou uma aliança com ${otherSideName}")
                }
            }
        }
        else {
            when ( result.exceptionOrNull() ) {
                ErrorAllyRequestEnemies -> Message.error(player, "Você não pode se aliar a um inimigo")
                ErrorAllyRequestAlreadyAllies -> Message.error(player, "Você já está aliado a esta cidade ou nação")
                ErrorPeaceRequestAlreadyCreated -> Message.error(player, "Você já enviou uma solicitação de aliança")
            }
        }

        // TODO alliance requests
    }
    
}
