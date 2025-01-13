/**
 * /town (/s) command
 */

package phonon.nodes.commands

import org.bukkit.Bukkit
import org.bukkit.ChatColor
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import phonon.nodes.Config
import phonon.nodes.Message
import phonon.nodes.Nodes
import phonon.nodes.WorldMap
import phonon.nodes.constants.*
import phonon.nodes.objects.Coord
import phonon.nodes.objects.Resident
import phonon.nodes.objects.Town
import phonon.nodes.utils.sanitizeString
import phonon.nodes.utils.string.filterByStart
import phonon.nodes.utils.string.filterResident
import phonon.nodes.utils.string.filterTown
import phonon.nodes.utils.string.filterTownResident
import phonon.nodes.utils.stringInputIsValid

// list of all subcommands, used for onTabComplete
private val SUBCOMMANDS: List<String> = listOf(
    "help",
    "create",
    "new",
    "delete",
    "disband",
    "officer",
    "promote",
    "demote",
    "leader",
    "apply",
    "join",
    "invite",
    "accept",
    "deny",
    "reject",
    "leave",
    "kick",
    "spawn",
    "setspawn",
    "list",
    "info",
    "online",
    "color",
    "claim",
    "unclaim",
    "income",
    "prefix",
    "suffix",
    "rename",
    "map",
    "minimap",
    "permissions",
    "protect",
    "trust",
    "untrust",
    "capital",
    "annex",
    "outpost"
)

private val OUTPOST_SUBCOMMANDS: List<String> = listOf(
    "list",
    "setspawn"
)

// town permissions types
private val PERMISSIONS_TYPES: List<String> = listOf(
    "build",
    "destroy",
    "interact",
    "chests",
    "items",
    "income"
)

// town permissions types
private val PERMISSIONS_GROUPS: List<String> = listOf(
    "town",
    "nation",
    "ally",
    "outsider",
    "trusted"
)

// town permissions flag
private val PERMISSIONS_FLAGS: List<String> = listOf(
    "allow",
    "deny"
)


// ==================================================
// Constants for /t map
// 
// symbols
val SHADE = "\u2592"      // medium shade
val HOME = "\u2588"       // full solid block
val CORE = "\u256B"       // core chunk H
val CONQUERED0 = "\u2561" // captured chunk
val CONQUERED1 = "\u255F" // other chunk flag symbol
val SPACER = "\u17f2"     // spacer

val MAP_STR_BEGIN = "    "

val MAP_STR_END = arrayOf(
    "",
    "       ${ChatColor.GOLD}N",
    "     ${ChatColor.GOLD}W + E",
    "       ${ChatColor.GOLD}S",
    "",
    "  ${ChatColor.GRAY}${SHADE}${ChatColor.DARK_GRAY}${SHADE} ${ChatColor.GRAY}- Unclaimed",
    "  ${ChatColor.GREEN}${SHADE}${ChatColor.DARK_GREEN}${SHADE} - Town",
    "  ${ChatColor.YELLOW}${SHADE}${ChatColor.GOLD}${SHADE} - Neutral",
    "  ${ChatColor.AQUA}${SHADE}${ChatColor.DARK_AQUA}${SHADE} - Ally",
    "  ${ChatColor.RED}${SHADE}${ChatColor.DARK_RED}${SHADE} - Enemy",
    "",
    "  ${ChatColor.WHITE}${HOME} - Home territory",
    "  ${ChatColor.WHITE}${CORE} - Core chunk",
    "  ${ChatColor.WHITE}${CONQUERED0},${CONQUERED1} - Captured",
    "",
    "",
    "",
    ""
)
// ==================================================


public class TownCommand : CommandExecutor, TabCompleter {

    override fun onCommand(sender: CommandSender, cmd: Command, commandLabel: String, args: Array<String>): Boolean {
        
        val player = if ( sender is Player ) sender else null
    
        // no args, print current town info
        if ( args.size == 0 ) {
            if ( player != null ) {
                // print player's town info
                val resident = Nodes.getResident(player)
                if ( resident != null && resident.town != null ) {
                    resident.town!!.printInfo(player)
                }
                Message.print(player, "Use \"/town help\" para visualizar os comandos")
            }
            return true
        }

        // parse subcommand
        when ( args[0].lowercase() ) {
            "help" -> printHelp(sender)
            "create" -> createTown(player, args)
            "new" -> createTown(player, args)
            "delete" -> deleteTown(player)
            "disband" -> deleteTown(player)
            "officer" -> setOfficer(player, args, null)
            "promote" -> setOfficer(player, args, true)
            "demote" -> setOfficer(player, args, false)
            "leader" -> setLeader(player, args)
            "apply" -> appToTown(player, args)
            "join" -> appToTown(player, args)
            "invite" -> invite(player, args)
            "accept" -> accept(player, args)
            "deny" -> deny(player, args)
            "reject" -> deny(player, args)
            "leave" -> leaveTown(player)
            "kick" -> kickFromTown(player, args)
            "spawn" -> goToSpawn(player, args)
            "setspawn" -> setSpawn(player)
            "list" -> listTowns(player)
            "info" -> getInfo(player, args)
            "online" -> getOnline(player, args)
            "color" -> setColor(player, args)
            "claim" -> claimTerritory(player)
            "unclaim" -> unclaimTerritory(player)
            "income" -> getIncome(player)
            "prefix" -> prefix(player, args)
            "suffix" -> suffix(player, args)
            "rename" -> renameTown(player, args)
            "map" -> printMap(player, args)
            "minimap" -> minimap(player, args)
            "perms",
            "permissions" -> setPermissions(player, args)
            "protect" -> protectChests(player, args)
            "trust" -> trustPlayer(player, args, true)
            "untrust" -> trustPlayer(player, args, false)
            "capital" -> setCapital(player, args)
            "annex" -> annexTerritory(player, args)
            "outpost" -> manageOutpost(sender, args)
            else -> { Message.error(sender, "Comando inválido, use /town help") }
        }

        return true
    }

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<String>): List<String> {
        val player: Player = if ( sender is Player ) {
            sender
        } else {
            return listOf()
        }

        // match subcommand
        if ( args.size == 1 ) {
            return filterByStart(SUBCOMMANDS, args[0])
        }
        // match each subcommand format
        else if ( args.size > 1 ) {
            // handle specific subcommands
            when ( args[0].lowercase() ) {

                // /town [subcommand] [resident]
                "officer",
                "promote",
                "demote",
                "leader" -> {
                    if ( args.size == 2 ) {
                        val town = Nodes.getResident(player)?.town
                        if ( town != null ) {
                            return filterTownResident(town, args[1])
                        }
                    }
                }
                
                // /town [subcommand] [player]
                "invite" -> {
                    if ( args.size == 2 ) {
                        return filterResident(args[1])
                    }
                }

                // /town [subcommand] [town]
                "apply",
                "join",
                "accept",
                "reject",
                "deny" -> {
                    if ( args.size == 2 ) {
                        return filterTown(args[1])
                    }
                }

                // /town [subcommand] [resident]
                "kick",
                "trust",
                "untrust",
                "prefix",
                "suffix" -> {
                    if ( args.size == 2 ) {
                        val town = Nodes.getResident(player)?.town
                        if ( town != null ) {
                            return filterTownResident(town, args[1])
                        }
                    }
                }

                // /town info name
                "info" -> {
                    if ( args.size == 2 ) {
                        return filterTown(args[1])
                    }
                }

                // /town online name
                "online" -> {
                    if ( args.size == 2 ) {
                        return filterTown(args[1])
                    }
                }
                
                // /town permissions [type] [group] [flag]
                "permissions" -> {
                    if ( args.size == 2 ) {
                        return filterByStart(PERMISSIONS_TYPES, args[1])
                    }
                    else if ( args.size == 3 ) {
                        return filterByStart(PERMISSIONS_GROUPS, args[2])
                    }
                    else if ( args.size == 4 ) {
                        return filterByStart(PERMISSIONS_FLAGS, args[3])
                    }
                }

                // chest protection
                "protect" -> {
                    if ( args.size == 2 ) {
                        return listOf("show")
                    }
                }

                // spawn command
                "spawn" -> {
                    if ( args.size == 2 ) {
                        val town = Nodes.getResident(player)?.town
                        if ( town != null ) {
                            return filterByStart(town.outposts.keys.toList(), args[1])
                        }
                    }
                }

                // outpost subcommand
                "outpost" -> {
                    if ( args.size == 2 ) {
                        return filterByStart(OUTPOST_SUBCOMMANDS, args[1])
                    }
                }
            }
        }
        
        return listOf()
    }

    private fun printHelp(sender: CommandSender?) {
        Message.print(sender, "${ChatColor.BOLD}[Nodes] Town commands:")
        Message.print(sender, "/town create${ChatColor.WHITE}: Create town with name at location")
        Message.print(sender, "/town delete${ChatColor.WHITE}: Delete your town")
        Message.print(sender, "/town promote${ChatColor.WHITE}: Give officer rank to resident")
        Message.print(sender, "/town demote${ChatColor.WHITE}: Remove officer rank from resident")
        Message.print(sender, "/town apply${ChatColor.WHITE}: Apply to join a town")
        Message.print(sender, "/town invite${ChatColor.WHITE}: Invite a player to your town")
        Message.print(sender, "/town leave${ChatColor.WHITE}: Leave your town")
        Message.print(sender, "/town kick${ChatColor.WHITE}: Kick player from your town")
        Message.print(sender, "/town spawn${ChatColor.WHITE}: Teleport to your town spawnpoint")
        Message.print(sender, "/town setspawn${ChatColor.WHITE}: Set a new town spawnpoint")
        Message.print(sender, "/town list${ChatColor.WHITE}: List all towns")
        Message.print(sender, "/town info${ChatColor.WHITE}: View town details")
        Message.print(sender, "/town online${ChatColor.WHITE}: View town's online players")
        Message.print(sender, "/town color${ChatColor.WHITE}: Set town color on map")
        Message.print(sender, "/town claim${ChatColor.WHITE}: Claim territory at current location")
        Message.print(sender, "/town unclaim${ChatColor.WHITE}: Unclaim territory at current location")
        Message.print(sender, "/town prefix${ChatColor.WHITE}: Set player name prefix")
        Message.print(sender, "/town suffix${ChatColor.WHITE}: Set player name suffix")
        Message.print(sender, "/town rename${ChatColor.WHITE}: Rename town")
        Message.print(sender, "/town map${ChatColor.WHITE}: View world map")
        Message.print(sender, "/town minimap${ChatColor.WHITE}: Toggle sidebar world minimap")
        Message.print(sender, "/town permissions${ChatColor.WHITE}: Set town protection permissions")
        Message.print(sender, "/town protect${ChatColor.WHITE}: Protect town chests")
        Message.print(sender, "/town trust${ChatColor.WHITE}: Mark player as trusted")
        Message.print(sender, "/town untrust${ChatColor.WHITE}: Remove player from trusted")
        Message.print(sender, "/town capital${ChatColor.WHITE}: Set your town's home territory")
        Message.print(sender, "/town annex${ChatColor.WHITE}: Annex an occupied territory")
        Message.print(sender, "/town outpost${ChatColor.WHITE}: Town outpost commands")
        return
    }

    /**
     * @command /town create [name]
     * Create a new town with the specified name at location.
     */
    private fun createTown(player: Player?, args: Array<String>) {
        if ( player == null ) {
            return
        }

        if ( args.size == 1 ) {
            Message.print(player, "Uso: ${ChatColor.WHITE}/town create [name]")
            return
        }
        
        // do not allow during war
        if ( !Config.canCreateTownDuringWar && Nodes.war.enabled == true ) {
            Message.error(player, "Não é possível criar cidades durante a guerra")
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        // check if player has cooldown
        if ( resident.townCreateCooldown > 0 ) {
            val remainingTime = resident.townCreateCooldown
            val remainingTimeString = if ( remainingTime > 0 ) {
                val hour: Long = remainingTime/3600000L
                val min: Long = 1L + (remainingTime - hour * 3600000L)/60000L
                "${hour}hr ${min}min"
            }
            else {
                "0hr 0min"
            }

            Message.error(player, "Você não pode criar outra cidade para: ${remainingTimeString} ")
            return
        }
        
        val name = args[1]
        if ( !stringInputIsValid(name) ) {
            Message.error(player, "Nome da cidade inválido")
            return
        }

        val territory = Nodes.getTerritoryFromPlayer(player)
        if ( territory == null ) {
            Message.error(player, "Este pedaço não tem território")
            return
        }

        val result = Nodes.createTown(sanitizeString(name), territory, resident)
        if ( result.isSuccess ) {
            Message.broadcast("${ChatColor.BOLD}${player.name} criou a cidade \"${name}\"")

            // check how much player is over town claim limit
            val overClaimsPenalty: Int = Math.max(0, Config.initialOverClaimsAmountScale * (territory.cost - Config.townInitialClaims))
            if ( overClaimsPenalty > 0 ) {
                Message.print(player, "${ChatColor.DARK_RED}Sua cidade está acima do valor inicial da reivindicação da cidade ${Config.townInitialClaims}: você está recebendo uma penalidade de potência inicial de -${overClaimsPenalty}")
            }
        }
        else {
            when ( result.exceptionOrNull() ) {
                ErrorTownExists -> Message.error(player, "A cidade \"${name}\" já existe")
                ErrorPlayerHasTown -> Message.error(player, "Você já pertence a uma cidade")
                ErrorTerritoryOwned -> Message.error(player, "Território já é reivindicado por uma cidade")
            }
        }
    }

    /**
     * @command /town delete
     * Delete your town. Town leaders only.
     */
    private fun deleteTown(player: Player?) {
        if ( player == null ) {
            return
        }

        // check if player is town leader
        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        val town = resident.town
        if ( town == null ) {
            Message.error(player, "Você não é membro de uma cidade")
            return
        }

        val leader = town.leader
        if ( resident !== leader ) {
            Message.error(player, "Você não é o líder da cidade")
            return
        }

        val nation = town.nation
        if ( nation !== null && town === nation.capital ) {
            Message.error(player, "Você não pode destruir sua cidade como capital do país, use /n delete primeiro")
            return
        }

        // do not allow during war
        if ( !Config.canDestroyTownDuringWar && Nodes.war.enabled == true ) {
            Message.error(player, "Não é possível excluir sua cidade durante a guerra")
            return
        }

        Nodes.destroyTown(town)

        // add player penalty for destroying town
        Nodes.setResidentTownCreateCooldown(resident, Config.townCreateCooldown)

        Message.broadcast("${ChatColor.DARK_RED}${ChatColor.BOLD}A cidade \"${town.name}\" foi destruída...")
    }

    /**
     * @command /town promote [name]
     * Makes player a town officer.
     * 
     * @command /town demote [name]
     * Removes player from town officers.
     */
    private fun setOfficer(player: Player?, args: Array<String>, toggle: Boolean?) {
        if ( player == null || args.size < 2 ) {
            Message.error(player, "Uso: /t promote/demote [player]")
            return
        }

        // check if player is town leader
        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        val town = resident.town
        if ( town == null ) {
            Message.error(player, "Você não é membro de uma cidade")
            return
        }

        val leader = town.leader
        if ( resident !== leader ) {
            Message.error(player, "Você não é membro de uma cidade")
            return
        }

        // get other resident
        val target = Nodes.getResidentFromName(args[1])
        if ( target === null ) {
            Message.error(player, "Jogador não encontrado")
            return
        }
        if ( target === resident ) {
            Message.error(player, "Você já é o líder da cidade")
            return
        }

        val targetTown = target.town
        if ( targetTown !== town ) {
            Message.error(player, "O jogador não está nesta cidade")
            return
        }

        val targetPlayer = target.player()

        // if null, toggle officer
        if ( toggle === null ) {
            if ( town.officers.contains(target) ) {
                Nodes.townRemoveOfficer(town, target)
                Message.print(player, "Removido ${target.name} dos oficiais da cidade")

                if ( targetPlayer !== null ) {
                    Message.error(targetPlayer, "Você não é mais um oficial da cidade")
                }
            }
            else {
                Nodes.townAddOfficer(town, target)
                Message.print(player, "Tornou ${target.name} um oficial da cidade")

                if ( targetPlayer !== null ) {
                    Message.print(targetPlayer, "Agora você é um oficial da cidade")
                }
            }
        }
        // add officer
        else if ( toggle === true ) {
            if ( !town.officers.contains(target) ) {
                Nodes.townAddOfficer(town, target)
                Message.print(player, "Tornou ${target.name} um oficial da cidade")

                if ( targetPlayer !== null ) {
                    Message.print(targetPlayer, "Agora você é um oficial da cidade")
                }
            }
        }
        // remove officer
        else if ( toggle === false ) {
            if ( town.officers.contains(target) ) {
                Nodes.townRemoveOfficer(town, target)
                Message.print(player, "Removido ${target.name} dos oficiais da cidade")

                if ( targetPlayer !== null ) {
                    Message.error(targetPlayer, "Você não é mais um oficial da cidade")
                }
            }
        }
        
    }

    /**
     * @command /town leader [name]
     * Give town leadership to another player in town.
     */
    private fun setLeader(player: Player?, args: Array<String>) {
        if ( player == null || args.size < 2 ) {
            Message.error(player, "Uso: /t leader [player]")
            return
        }

        // check if player is town leader
        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        val town = resident.town
        if ( town == null ) {
            Message.error(player, "Você não é membro de uma cidade")
            return
        }

        val leader = town.leader
        if ( resident !== leader ) {
            Message.error(player, "Você não é o líder da cidade")
            return
        }

        // get other resident
        val target = Nodes.getResidentFromName(args[1])
        if ( target === null ) {
            Message.error(player, "Este jogador não existe")
            return
        }
        if ( target === resident ) {
            Message.error(player, "Você já é o líder da cidade")
            return
        }

        val targetTown = target.town
        if ( targetTown !== town ) {
            Message.error(player, "O jogador não está nesta cidade")
            return
        }

        Nodes.townSetLeader(town, target)
        Message.print(player, "Você fez de ${target.name} o novo líder de ${town.name}")
        
        val targetPlayer = target.player()
        if ( targetPlayer !== null ) {
            Message.print(targetPlayer, "Agora você é o líder de ${town.name}")
        }
    }

    /**
     * @command /town apply [town]
     * Ask to join a town.
     */
    private fun appToTown(player: Player?, args: Array<String>) {
        if (player == null) {
            return
        }

        if ( args.size != 2) {
            Message.print(player, "Uso: /town apply [town]")
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        if ( resident.town != null ) {
            Message.error(player, "Você já é membro de uma cidade")
            return
        }

        val town = Nodes.getTownFromName(args[1])
        if ( town == null ) {
            Message.error(player,"Essa cidade não existe")
            return
        }

        if ( town.isOpen == true ) {
            Nodes.addResidentToTown(town,resident)
            Message.print(player, "Agora você é um residente de ${town.name}!")
            return
        }

        if ( town.applications.containsKey(resident) ) {
            Message.error(player, "Você já se inscreveu para ${town.name}")
            return
        }

        val approvers: ArrayList<Player> = ArrayList()
        Bukkit.getPlayer(town.leader!!.name)?.let { player ->
            approvers.add(player)
        }
        town.officers.forEach() { officer ->
            Bukkit.getPlayer(officer.name)?.let { player ->
                approvers.add(player)
            }
        }

        if ( approvers.isEmpty() ) {
            Message.error(player, "Não há oficiais online de ${town.name} para receber sua inscrição")
            return
        }

        approvers.forEach() { approver ->
            Message.print(approver, "${resident.name} solicitou a entrada na sua cidade. \nDigite \"/t accept\" para deixá-lo entrar ou \"/t reject\" para recusar a oferta.")
        }
        Message.print(player, "Sua aplicação foi enviada")

        town.applications.put(resident,
                Bukkit.getScheduler().runTaskLaterAsynchronously(Nodes.plugin!!, object: Runnable {
                    override fun run() {
                        Bukkit.getScheduler().runTask(Nodes.plugin!!, object: Runnable {
                            override fun run() {
                                if ( resident.town == null ) {
                                    Message.print(player, "Ninguém em ${town.name} respondeu à sua inscrição!")
                                    town.applications.remove(resident)
                                }
                            }
                        })
                    }
                }, 1200)
        )
    }

    /**
     * @command /town invite [player]
     * Invite a player to join your town. Town leader and officers only.
     */
    private fun invite(player: Player?, args: Array<String>) {
        if (player == null) {
            return
        }

        if ( args.size != 2) {
            Message.print(player, "Uso: /town invite [player]")
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }
        val town = resident.town
        if ( town == null ) {
            Message.error(player, "Você não é membro de uma cidade")
            return
        }

        val invitee: Player? = Bukkit.getPlayer(args[1])
        if ( invitee == null ) {
            Message.error(player, "Esse jogador não está online")
            return
        } else if ( invitee == player ) {
            Message.error(player, "Você já está na sua cidade")
            return
        }

        val inviteeResident = Nodes.getResident(invitee)
        if ( inviteeResident == null ) {
            return
        }
        if ( inviteeResident.invitingTown == town) {
            Message.error(player, "Este jogador já foi convidado para a cidade")
            return
        } else if ( inviteeResident.invitingTown != null) {
            Message.error(player, "Este jogador está considerando outro convite para a cidade")
            return
        }
        val inviteeTown = inviteeResident.town
        if ( inviteeTown != null ) {
            Message.error(player, "Este jogador já é membro de uma cidade")
            return
        }

        if ( town.leader === resident || town.officers.contains(resident) ) {
            Message.print(player, "${invitee.name} foi convidado para sua cidade.")
            Message.print(invitee, "Você foi convidado a se tornar um membro de ${town.name}.\nDigite \"/t accept\" para entrar na cidade ou \"/t reject\" para recusar a oferta.")
            inviteeResident.invitingTown = town
            inviteeResident.invitingPlayer = player
            inviteeResident.inviteThread = Bukkit.getScheduler().runTaskLaterAsynchronously(Nodes.plugin!!, object: Runnable {
                override fun run() {
                    Bukkit.getScheduler().runTask(Nodes.plugin!!, object: Runnable {
                        override fun run() {
                            if ( inviteeResident.invitingPlayer == player ) {
                                Message.print(player, "${invitee.name} não respondeu ao convite da sua cidade!")
                                inviteeResident.invitingTown = null
                                inviteeResident.invitingPlayer = null
                                inviteeResident.inviteThread = null
                            }
                        }
                    })
                }
            }, 1200)
        } else {
            Message.error(player, "Você não tem permissão para convidar novos membros")
        }
    }

    private fun accept(player: Player?, args: Array<String>) {
        if ( player == null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        val town = resident.town
        if ( town == null ) {
            if ( resident.invitingTown == null ) {
                Message.error(player,"Você não foi convidado para nenhuma cidade ou seu convite expirou")
                return
            }

            Message.print(player,"Agora você é um membro de ${resident.invitingTown?.name}! Digite \"/t spawn\" para se teletransportar para sua nova cidade.")
            Message.print(resident.invitingPlayer, "${resident.name} aceitou seu convite!")

            Nodes.addResidentToTown(resident.invitingTown!!, resident)
            resident.invitingTown = null
            resident.invitingPlayer = null
            resident.inviteThread = null
        } else {
            if ( town.leader != resident && !town.officers.contains(resident) ) {
                Message.error(player, "Você não tem permissão para considerar solicitações de cidades")
                return
            }

            if ( town.applications.isEmpty() ) {
                Message.error(player, "Não há aplicativos ativos")
                return
            }

            var applicant: Resident = resident
            if ( town.applications.size == 1 ) {
                town.applications.forEach { k, v ->
                    applicant = k
                }
                if ( args.size > 1 && args[1].lowercase() != applicant.name.lowercase()) {
                    Message.error(player, "Esse jogador não se inscreveu ou sua inscrição expirou")
                    return
                }
            } else {
                if ( args.size == 1) {
                    val applicantsString = town.applications.map {application -> application.key.name}.joinToString(", ")
                    Message.print(player, "Existem várias inscrições para cidades. Use \"/town accept [player]\".\nCandidatos atuais: ${applicantsString}")
                    return
                }

                applicant = Nodes.getResidentFromName(args[1])!!
                if ( !town.applications.containsKey(applicant!!)) {
                    Message.error(player, "Esse jogador não se inscreveu ou sua inscrição expirou")
                    return
                }
            }

            Message.print(player, "${applicant.name} foi aceito em sua cidade!")
            val applicantPlayer = Bukkit.getPlayer(applicant.name)
            if ( applicantPlayer != null ) {
                Message.print(applicantPlayer, "Você foi aceito em ${town.name}!")
            }

            Nodes.addResidentToTown(town, applicant)
            town.applications.remove(applicant)
        }
    }

    private fun deny(player: Player?, args: Array<String>) {
        if ( player == null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        val town = resident.town
        if ( town == null ) {
            if ( resident.invitingTown == null ) {
                Message.error(player,"Você não foi convidado para nenhuma cidade ou seu convite expirou")
                return
            }

            Message.print(player,"Você rejeitou o convite para ingressar em ${resident.invitingTown?.name}")
            Message.print(resident.invitingPlayer, "${resident.name} rejeitou seu convite!")
            resident.invitingTown = null
            resident.invitingPlayer = null
            resident.inviteThread = null
        } else {
            if ( town.leader != resident && !town.officers.contains(resident) ) {
                Message.error(player, "Você não tem permissão para considerar solicitações de cidades")
                return
            }

            if ( town.applications.isEmpty() ) {
                Message.error(player, "Não há aplicativos ativos")
                return
            }

            var applicant: Resident = resident
            if ( town.applications.size == 1 ) {
                town.applications.forEach { k, v ->
                    applicant = k
                }
                if ( args.size > 1 && args[1] != applicant.name) {
                    Message.error(player, "Esse jogador não se inscreveu ou sua inscrição expirou")
                    return
                }
            } else {
                if ( args.size == 1) {
                    val applicantsString = town.applications.map {application -> application.key.name}.joinToString(", ")
                    Message.print(player, "Existem várias aplicações de cidade. Por favor, use \"/town accept [player]\".\nCandidatos atuais: ${applicantsString}")
                    return
                }

                applicant = Nodes.getResidentFromName(args[1])!!
                if ( !town.applications.containsKey(applicant!!)) {
                    Message.error(player, "Esse jogador não se inscreveu ou sua inscrição expirou")
                    return
                }
            }

            Message.print(player, "${applicant.name} foi negada residência em sua cidade!")
            val applicantPlayer = Bukkit.getPlayer(applicant.name)
            if ( applicantPlayer != null ) {
                Message.print(applicantPlayer, "Sua inscrição para ${town.name} foi rejeitada!")
            }

            town.applications.remove(applicant)
        }
    }

    /**
     * @command /town leave
     * Abandon membership in your town.
     */
    private fun leaveTown(player: Player?) {
        if ( player == null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        val town = resident.town
        if ( town == null ) {
            Message.error(player, "Você não é membro de uma cidade")
            return
        }

        if ( town.leader == resident ) {
            Message.error(player, "Você deve transferir a liderança antes de deixar a cidade")
            return
        }

        // do not allow during war?
        if ( !Config.canLeaveTownDuringWar && Nodes.war.enabled == true ) {
            Message.error(player, "Não pode sair da sua cidade durante a guerra")
            return
        }
        
        Message.print(player,"Você saiu de ${town.name}")
        Nodes.removeResidentFromTown(town,resident)
    }

    /**
     * @command /town kick [player]
     * Remove another player from your town. Town leader and officers only.
     */
    private fun kickFromTown(player: Player?, args: Array<String>) {
        if ( player === null || args.size < 2 ) {
            Message.error(player, "Use: /t kick [player]")
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident === null ) {
            return
        }

        val town = resident.town
        if ( town === null ) {
            Message.error(player, "Você não é membro de uma cidade")
            return
        }

        // check if player is leader or officer
        val leader = town.leader
        if ( resident !== leader && !town.officers.contains(resident) ) {
            Message.error(player, "Somente líderes e oficiais podem expulsar jogadores")
            return
        }

        // get other resident
        val target = Nodes.getResidentFromName(args[1])
        if ( target === null ) {
            Message.error(player, "Jogador não encontrado")
            return
        }

        val targetTown = target.town
        if ( targetTown !== town ) {
            Message.error(player, "O jogador não está nesta cidade")
            return
        }

        // cannot kick leaders or officers
        if ( target === leader || town.officers.contains(target) ) {
            Message.error(player, "Você não pode expulsar o líder ou outros oficiais")
            return
        }

        Message.print(player, "Você expulsou ${target.name} da cidade")

        val targetPlayer = target.player()
        if ( targetPlayer !== null ) {
            Message.print(targetPlayer, "${ChatColor.DARK_RED}Você foi expulso de ${town.name}")
        }
        
        Nodes.removeResidentFromTown(town, target)
    }

    /**
     * @command /town spawn
     * Teleport to your town's main spawnpoint.
     * 
     * @subcommand /town spawn [outpost]
     * Teleport to an outpost's spawn point.
     */
    private fun goToSpawn(player: Player?, args: Array<String>) {
        if ( player === null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident === null ) {
            return
        }

        val town = resident.town
        if ( town === null ) {
            Message.error(player, "Você não é membro de uma cidade")
            return
        }

        // check if already trying to teleport
        if ( resident.teleportThread !== null ) {
            Message.error(player, "Você já está tentando se teletransportar")
            return
        }

        // parse spawn destination
        val destination = if ( args.size > 1 ) {
            val outpostName = args[1]
            val outpost = town.outposts.get(outpostName)
            if ( outpost !== null ) {
                // pay item cost to teleport
                if ( Config.outpostTeleportCost.size > 0 ) {
                    val inventory = player.getInventory()
                    for ( (material, amount) in Config.outpostTeleportCost ) {
                        val items = ItemStack(material)
                        if ( !inventory.containsAtLeast(items, amount) ) {
                            Message.error(player, "Você não precisa pagar para se teletransportar para um posto avançado: ${Config.outpostTeleportCostString}")
                            return
                        }
                    }

                    // subtract cost
                    for ( (material, amount) in Config.outpostTeleportCost ) {
                        val items = ItemStack(material, amount)
                        inventory.removeItem(items)
                    }

                    Message.print(player, "Teleportando para um posto avançado, isso custará: ${Config.outpostTeleportCostString}")
                }

                resident.isTeleportingToOutpost = true
                outpost.spawn
            }
            else {
                if ( town.outposts.size > 0 ) {
                    Message.error(player, "A cidade não tem posto avançado nomeado: ${outpostName}")
                    Message.error(player, "Postos avançados disponíveis: ${town.outposts.keys}")
                }
                else {
                    Message.error(player, "Sua cidade não tem postos avançados")
                }

                return
            }
        }
        // go to main town spawn
        else {
            resident.isTeleportingToOutpost = false
            town.spawnpoint
        }

        // ticks before teleport timer runs
        var teleportTimerTicks = Math.max(0.0, Config.townSpawnTime * 20.0)

        // multiplier during war and if home occupied
        if ( Nodes.war.enabled && Nodes.getTerritoryFromId(town.home)?.occupier !== null ) {
            Message.error(player, "${ChatColor.BOLD}Sua casa está ocupada, o surgimento da cidade levará muito mais tempo...")
            teleportTimerTicks *= Config.occupiedHomeTeleportMultiplier
        }

        resident.teleportThread = Bukkit.getScheduler().runTaskLaterAsynchronously(Nodes.plugin!!, object: Runnable {
            override fun run() {
                Bukkit.getScheduler().runTask(Nodes.plugin!!, object: Runnable {
                    override fun run() {
                        player.teleport(destination)
                        resident.teleportThread = null
                        resident.isTeleportingToOutpost = false
                    }
                })
            }
        }, teleportTimerTicks.toLong())

        if ( teleportTimerTicks > 0 ) {
            val seconds = teleportTimerTicks.toInt() / 20

            if ( resident.isTeleportingToOutpost ) {
                Message.print(player, "Teleportando para um posto avançado em ${seconds} segundos. Não se mova...")
            }
            else {
                Message.print(player, "Teleportando para o spawn da cidade em ${seconds} segundos. Não se mova...")
            }
        }
    }

    /**
     * @command /town setspawn
     * Change your town's spawnpoint to another location in the home territory. Town leader only.
     */
    private fun setSpawn(player: Player?) {
        if ( player == null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        val town = resident.town
        if ( town == null ) {
            Message.error(player, "Você não é membro de uma cidade")
            return
        }

        val leader = town.leader
        if ( resident !== leader && !town.officers.contains(resident) ) {
            Message.error(player, "Você não é um líder ou oficial da cidade")
            return
        }

        val result = Nodes.setTownSpawn(town, player.location)
        
        if ( result == true ) {
            Message.print(player, "Cidade de spawn definida para o local atual")
        }
        else {
            Message.error(player,"O local de spawn deve ser dentro do território da cidade")
        }
    }
    /**
     * @command /town list
     * View list of all established towns
     */
    private fun listTowns(player: Player?) {
        if ( player == null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null) {
            return
        }

        Message.print(player,"${ChatColor.BOLD}Cidade - População")
        val townsList = ArrayList(Nodes.towns.values)
        townsList.sortByDescending { it.residents.size }
        townsList.forEach { town ->
            Message.print(player, "${town.name}${ChatColor.WHITE} - ${town.residents.size}")
        }
    }


    /**
     * @command /town info
     * View your town's name, leader, officers, residents, and claims.
     * @subcommand /town info [town]
     * View details of another town
     */
    private fun getInfo(player: Player?, args: Array<String>) {
        if ( player == null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null) {
            return
        }

        var town: Town? = null
        if ( args.size == 1 ) {
            if ( resident.town == null ) {
                Message.error(player, "Você não pertence a uma cidade")
                return
            }
            town = resident.town
        } else if ( args.size == 2 ) {
            if (!Nodes.towns.containsKey(args[1])) {
                Message.error(player, "Essa cidade não existe")
                return
            }
            town = Nodes.getTownFromName(args[1])
        } else {
            Message.error(player, "Usa: /town info [town]")
            return
        }

        town?.printInfo(player)
    }

    /**
     * @command /town online
     * View your town's online players
     * @subcommand /town online [town]
     * View another town's online players
     */
    private fun getOnline(player: Player?, args: Array<String>) {
        if ( player == null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null) {
            return
        }

        var town: Town? = null
        if ( args.size == 1 ) {
            if ( resident.town == null ) {
                Message.error(player, "Você não pertence a uma cidade")
                return
            }
            town = resident.town
        } else if ( args.size == 2 ) {
            if ( !Nodes.towns.containsKey(args[1]) ) {
                Message.error(player, "Essa cidade não existe")
                return
            }
            town = Nodes.getTownFromName(args[1])
        } else {
            Message.error(player, "Use: /town online [town]")
            return
        }

        if ( town == null ) {
            return
        }

        val numPlayersOnline = town.playersOnline.size
        val playersOnline = town.playersOnline.map({p -> p.name}).joinToString(", ")
        Message.print(player, "Jogadores online na cidade ${town.name} [${numPlayersOnline}]: ${ChatColor.WHITE}${playersOnline}")
    }

    /**
     * @command /town color [r] [g] [b]
     * Set town territory color for dynmap. Town leader only.
     */
    private fun setColor(player: Player?, args: Array<String>) {
        if ( player == null ) {
            return
        }

        if ( args.size < 4 ) {
            Message.print(player, "Use: ${ChatColor.WHITE}/town color [r] [g] [b]")
            return
        }

        // check if player is town leader
        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        val town = resident.town
        if ( town == null ) {
            return
        }

        val leader = town.leader
        if ( resident !== leader ) {
            Message.error(player,"Somente os líderes da cidade podem fazer isso")
            return
        }

        // parse color
        try {
            val r = args[1].toInt().coerceIn(0, 255)
            val g = args[2].toInt().coerceIn(0, 255)
            val b = args[3].toInt().coerceIn(0, 255)
            
            Nodes.setTownColor(town, r, g, b)
            Message.print(player, "Conjunto de cores da cidade: ${ChatColor.WHITE}${r} ${g} ${b}")
        }
        catch (e: NumberFormatException) {
            Message.error(player, "Cor inválida (deve ser [r] [g] [b] no intervalo de 0-255)")
        }
        
    }

    /**
     * @command /town claim
     * Claim a contiguous territory for your town. Town leader and officers only.
     */
    private fun claimTerritory(player: Player?) {
        if ( player == null ) {
            return
        }

        // get town from player
        val resident = Nodes.getResident(player)
        val town = resident?.town
        if ( town == null ) {
            Message.error(player, "Não é possível reivindicar sem estar em uma cidade")
            return
        }
        
        if ( resident !== town.leader && !town.officers.contains(resident) ) {
            Message.error(player, "Você não é um líder ou oficial da cidade")
            return
        }

        // get territory from chunk and run claim process
        val loc = player.getLocation()
        val territory = Nodes.getTerritoryFromBlock(loc.x.toInt(), loc.z.toInt())
        if ( territory == null ) {
            Message.error(player, "Este chunk não tem território")
            return
        }
        
        val result = Nodes.claimTerritory(town, territory)
        if ( result.isSuccess ) {
            Message.print(player, "Território(id=${territory.id}) reivindicado")
        }
        else {
            when ( result.exceptionOrNull() ) {
                ErrorTooManyClaims -> Message.error(player, "Não há poder de reivindicação suficiente")
                ErrorTerritoryNotConnected -> Message.error(player, "O território deve ser vizinho das reivindicações existentes")
                ErrorTerritoryHasClaim -> Message.error(player, "Território já é reivindicado por uma cidade")
            }
        }
    }

    /**
     * @command /town unclaim
     * Abandon your town's claim over a territory
     */
    private fun unclaimTerritory(player: Player?) {
        if ( player == null ) {
            return
        }

        // get town from player
        val resident = Nodes.getResident(player)
        val town = resident?.town
        if ( town == null ) {
            Message.error(player, "Você não pertence a uma cidade")
            return
        }
        
        if ( resident !== town.leader && !town.officers.contains(resident) ) {
            Message.error(player, "Você não é um líder ou oficial da cidade")
            return
        }
        
        // get territory from chunk and run claim process
        val loc = player.getLocation()
        val territory = Nodes.getTerritoryFromBlock(loc.x.toInt(), loc.z.toInt())
        if ( territory == null ) {
            Message.error(player, "Este chunk não tem território")
            return
        }
        
        val result = Nodes.unclaimTerritory(town, territory)
        if ( result.isSuccess ) {
            Message.print(player, "Território(id=${territory.id}) não reivindicado, o poder de reivindicação usado será regenerado ao longo do tempo")
        }
        else {
            when ( result.exceptionOrNull() ) {
                ErrorTerritoryNotInTown -> Message.error(player, "Território não pertencente à cidade")
                ErrorTerritoryIsTownHome -> Message.error(player, "Não é possível cancelar a reivindicação do território de origem")
            }
        }
    }

    /**
     * @command /town income
     * Collect income from territory bonuses. Town leader and officers only.
     */
    // TODO: check if player is leader or officer to collect income
    private fun getIncome(player: Player?) {
        if ( player == null ) {
            return
        }
        
        // get town from player
        val resident = Nodes.getResident(player)
        val town = resident?.town
        if ( town == null ) {
            Message.error(player, "Você não pertence a uma cidade")
            return
        }

        // check player permissions
        val hasPermissions = if ( resident === town.leader || town.officers.contains(resident) ) {
            true
        }
        else if ( town.permissions[TownPermissions.INCOME].contains(PermissionsGroup.TOWN) && resident.town === town ) {
            true
        }
        else if ( town.permissions[TownPermissions.INCOME].contains(PermissionsGroup.TRUSTED) && resident.town === town && resident.trusted ) {
            true
        }
        else {
            false
        }

        // open town inventory
        if ( hasPermissions ) {
            player.openInventory(Nodes.getTownIncomeInventory(town))
        }
        else {
            Message.error(player, "Você não tem permissão para visualizar a renda da cidade")
        }
    }

    /**
     * @command /town prefix [prefix]
     * Set personal chat prefix
     * 
     * @subcommand /town prefix [player] [prefix]
     * Set a player's prefix (leader and officers only)
     */
    private fun prefix(player: Player?, args: Array<String>) {
        if ( player === null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident === null ) {
            return
        }
        
        // reset prefix
        if ( args.size == 1 ) {            
            // print usage
            Message.error(player, "Usa: \"/town prefix [name]\" para definir seu prefixo")
            Message.error(player, "Usa: \"/town prefix remove\" para remover seu prefixo")
            Message.error(player, "Usa: \"/town prefix [player] [name]\" para definir o prefixo de um jogador")
            Message.error(player, "Usa: \"/town prefix [player] remove\" para remover o prefixo de um jogador")
        }
        // setting personal prefix
        else if ( args.size == 2 ) {
            val prefix = args[1]
            if ( prefix.lowercase() == "remove" ) {
                Nodes.setResidentPrefix(resident, "")
                Message.print(player, "Seu prefixo foi removido.")
            }
            else {
                Nodes.setResidentPrefix(resident, args[1])
                Message.print(player, "Seu prefixo definido para: ${args[1]}")
            }
        }
        // setting a player's prefix in town
        else if ( args.size > 2 ) {
            val town = resident.town
            if ( town == null ) {
                Message.error(player, "Você não é membro de uma cidade")
                return
            }

            // check if player is leader or officer
            val leader = town.leader
            if ( resident !== leader && !town.officers.contains(resident) ) {
                Message.error(player, "Somente líderes e oficiais podem definir o prefixo/sufixo de outros jogadores")
                return
            }

            // get other resident
            val target = Nodes.getResidentFromName(args[1])
            if ( target === null ) {
                Message.error(player, "Jogador não encontrado")
                return
            }

            val targetTown = target.town
            if ( targetTown !== town ) {
                Message.error(player, "O jogador não está nesta cidade")
                return
            }

            val prefix = args[2]
            if ( prefix.lowercase() == "remove" ) {
                Nodes.setResidentPrefix(target, "")
                Message.print(player, "Prefixo ${target.name} removido.")
            }
            else {
                Nodes.setResidentPrefix(target, args[2])
                Message.print(player, "${target.name} prefixo definido para: ${args[2]}")
            }
        }
    }

    /**
     * @command /town suffix [suffix]
     * Set personal chat suffix
     * 
     * @subcommand /town suffix [player] [suffix]
     * Set a player's suffix (leader and officers only)
     */
    private fun suffix(player: Player?, args: Array<String>) {
        if ( player === null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident === null ) {
            return
        }
        
        // reset prefix
        if ( args.size == 1 ) {
            // print usage
            Message.error(player, "Usa: \"/town suffix [name]\" para definir seu sufixo")
            Message.error(player, "Usa: \"/town suffix remove\" para remover seu sufixo")
            Message.error(player, "Usa: \"/town suffix [player] [name]\" para definir o sufixo de um jogador")
            Message.error(player, "Usa: \"/town suffix [player] remove\" para remover o sufixo de um jogador")
        }
        // setting personal prefix
        else if ( args.size == 2 ) {
            val prefix = args[1]
            if ( prefix.lowercase() == "remove" ) {
                Nodes.setResidentSuffix(resident, "")
                Message.print(player, "Seu sufixo foi removido.")
            }
            else {
                Nodes.setResidentSuffix(resident, args[1])
                Message.print(player, "Seu sufixo definido para: ${args[1]}")
            }
        }
        // setting a player's prefix in town
        else if ( args.size > 2 ) {
            val town = resident.town
            if ( town == null ) {
                Message.error(player, "Você não é membro de uma cidade")
                return
            }

            // check if player is leader or officer
            val leader = town.leader
            if ( resident !== leader && !town.officers.contains(resident) ) {
                Message.error(player, "Somente líderes e oficiais podem definir o prefixo/sufixo de outros jogadores")
                return
            }

            // get other resident
            val target = Nodes.getResidentFromName(args[1])
            if ( target === null ) {
                Message.error(player, "Jogador não encontrado")
                return
            }

            val targetTown = target.town
            if ( targetTown !== town ) {
                Message.error(player, "O jogador não está nesta cidade")
                return
            }

            val prefix = args[2]
            if ( prefix.lowercase() == "remove" ) {
                Nodes.setResidentSuffix(target, "")
                Message.print(player, "Removed ${target.name} suffix.")
            }
            else {
                Nodes.setResidentSuffix(target, args[2])
                Message.print(player, "${target.name} sufixo definido para: ${args[2]}")
            }
        }
    }

    /**
     * @command /town rename [new name]
     * Rename your town. Town leader only.
     */
    private fun renameTown(player: Player?, args: Array<String>) {
        if ( player == null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        if ( args.size == 1 ) {
            Message.print(player, "Usa: /n rename [new_name]")
            return
        }

        val town = resident.town
        if ( town == null ) {
            Message.error(player, "Você não pertence a uma cidade")
            return
        }

        if ( resident != town.leader ) {
            Message.error(player, "Somente os líderes da cidade podem fazer isso")
            return
        }

        val name = args[1]
        if ( !stringInputIsValid(name) ) {
            Message.error(player, "Nome da cidade inválido")
            return
        }

        if ( town.name.lowercase() == args[1].lowercase() ) {
            Message.error(player, "Sua cidade já tem nome ${town.name}")
            return
        }

        if ( Nodes.towns.containsKey(args[1]) ) {
            Message.error(player, "Já existe uma cidade com este nome")
            return
        }

        Nodes.renameTown(town,name)
        Message.print(player, "Cidade renomeada para ${town.name}!")
    }

    /**
     * @command /town map
     * Prints territory map into chat for player
     */
    private fun printMap(player: Player?, args: Array<String>) {
        if ( player == null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }
        
        val loc = player.getLocation()
        val coordX = kotlin.math.floor(loc.x).toInt()
        val coordZ = kotlin.math.floor(loc.z).toInt()
        val coord = Coord.fromBlockCoords(coordX, coordZ)
        
        // minimap size
        val sizeY = 8
        val sizeX = 10

        Message.print(player, "\n${ChatColor.WHITE}--------------- Mapa do Território ---------------")
        for ( (i, y) in (sizeY downTo -sizeY).withIndex() ) {
            val renderedLine = WorldMap.renderLine(resident, coord, coord.z - y, coord.x - sizeX, coord.x + sizeX)
            Message.print(player, MAP_STR_BEGIN + renderedLine + MAP_STR_END[i])
        }
        Message.print(player, "")
    }

    /**
     * @command /town minimap [3|4|5]
     * Turns on/off territory chunks minimap on sidebar.
     * Optionally specify size value: 3, 4, or 5.
     */
    private fun minimap(player: Player?, args: Array<String>) {
        if ( player == null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        // if size input, create new minimap of that size
        // note: minimap creation internally handles removing old minimaps
        if ( args.size >= 2 ) {
            val size = try {
                Math.min(5, Math.max(3, args[1].toInt()))
            } catch (e: NumberFormatException) {
                Message.error(player, "Tamanho do minimap inválido: ${args[1]}, deve ser um número no intervalo de 3-5. Usando o padrão 5")
                5
            }
            resident.createMinimap(player, size)
            Message.print(player, "Minimap habilitada (size = ${size})")
        }
        else { // toggle minimap
            if ( resident.minimap != null ) {
                resident.destroyMinimap()
                Message.print(player, "Minimap desabilitada")
            }
            else {
                val size = 5
                resident.createMinimap(player, size)
                Message.print(player, "Minimap habilitada (size = ${size})")
            }
        }
    }

    /**
     * @command /town permissions [type] [group] [allow/deny]
     * Set permissions for interacting in town territory.
     * [type] can be: interact, build, destroy, chests, items
     * [group] can be: nation, ally, outsider.
     * Last entry is either "allow" or "deny"
     */
    private fun setPermissions(player: Player?, args: Array<String>) {
        if ( player == null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        val town = resident.town
        if ( town == null ) {
            Message.error(player, "Você não pertence a uma cidade")
            return
        }

        if ( args.size < 4 ) {
            // print current town permissions
            Message.print(player, "Town Permissions:")
            for ( perm in enumValues<TownPermissions>() ) {
                val groups = town.permissions[perm]
                Message.print(player, "- ${perm}${ChatColor.WHITE}: ${groups}")
            }

            // print usage for leader, officers
            if ( resident === town.leader || town.officers.contains(resident) ) {
                Message.error(player, "Usa: /town permissions [type] [group] [allow/deny]")
                Message.error(player, "[type]: build, destroy, interact, chests, items, income")
                Message.error(player, "[group]: town, nation, ally, outsider, trusted")
                Message.error(player, "[allow/deny]: either \"allow\" or \"deny\"")
            }
            
            return
        }

        if ( resident !== town.leader && !town.officers.contains(resident) ) {
            Message.error(player, "Somente o líder da cidade ou os oficiais podem fazer isso")
            return
        }

        // match permissions and group
        val permissions: TownPermissions = when ( args[1].lowercase() ) {
            "build" -> TownPermissions.BUILD
            "destroy" -> TownPermissions.DESTROY
            "interact" -> TownPermissions.INTERACT
            "chests" -> TownPermissions.CHESTS
            "items" -> TownPermissions.USE_ITEMS
            "income" -> TownPermissions.INCOME
            else -> { 
                Message.error(player, "Tipo de permissão inválido ${args[1]}. Opções válidas: build, destroy, interact, items, income")
                return
            }
        }

        val group: PermissionsGroup = when ( args[2].lowercase() ) {
            "town" -> PermissionsGroup.TOWN
            "nation" -> PermissionsGroup.NATION
            "ally" -> PermissionsGroup.ALLY
            "outsider" -> PermissionsGroup.OUTSIDER
            "trusted" -> PermissionsGroup.TRUSTED
            else -> { 
                Message.error(player, "Grupo de permissões inválidas ${args[2]}. Opções válidas: town, nation, ally, outsider, trusted")
                return
            }
        }

        // get flag state (allow/deny)
        val flag = when ( args[3].lowercase() ) {
            "allow",
            "true" -> { true }
            
            "deny",
            "false" -> { false }
            
            else -> { 
                Message.error(player, "Sinalizador de permissões inválidas ${args[3]}. Opções válidas: allow, deny")
                return
            }
        }

        Nodes.setTownPermissions(town, permissions, group, flag)

        Message.print(player, "Definir permissões para ${town.name}: ${permissions} ${group} ${flag}")
    }

    /**
     * @command /town protect
     * Toggle protecting/unprotecting chests with mouse click.
     * 
     * @subcommand /town protect show
     * Shows protected chests with particles
     */
    private fun protectChests(player: Player?, args: Array<String>) {
        if ( player == null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        val town = resident.town
        if ( town == null ) {
            Message.error(player, "Você não é membro de uma cidade")
            return
        }
        
        if ( args.size > 1 ) {
            if ( args[1].lowercase() == "show" ) {
                Message.print(player, "Baús protegidos:")
                // print protected chests
                for ( block in town.protectedBlocks ) {
                    Message.print(player, "${ChatColor.WHITE}${block.type}: x: ${block.x}, y: ${block.y}, z: ${block.z}")
                }

                Nodes.showProtectedChests(town, resident)
            }
            else {
                Message.error(player, "Usa: \"/t protect\" para alternar a proteção dos baús")
                Message.error(player, "Usa: \"/t protect show\" para mostrar baús protegidos")
            }
            return
        }

        // check if player is town leader or officer
        val leader = town.leader
        if ( resident !== leader && !town.officers.contains(resident) ) {
            Message.error(player, "Somente líderes e oficiais podem proteger baús")
            return
        }

        if ( resident.isProtectingChests ) {
            Nodes.stopProtectingChests(resident)
            Message.print(player, "${ChatColor.DARK_AQUA}Parou de proteger os baús.")
        }
        else {
            Nodes.startProtectingChests(resident)
            player.playSound(player.location, NODES_SOUND_CHEST_PROTECT, 1.0f, 1.0f)
            Message.print(player, "Clique em um baú para protegê-lo ou desprotegê-lo. Use \"/t protect\" novamente para parar de proteger, ou clique em um bloco que não seja um baú para parar.")
        }
    }

    /**
     * @command /town trust [name]
     * Mark player in town as trusted. Leader and officers only.
     * 
     * @command /town untrust [name]
     * Mark player in town as untrusted. Leader and officers only.
     */
    private fun trustPlayer(player: Player?, args: Array<String>, trust: Boolean) {
        if ( player == null || args.size < 2 ) {
            Message.error(player, "Usa: /t trust/untrust [player]")
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        val town = resident.town
        if ( town == null ) {
            Message.error(player, "Você não é membro de uma cidade")
            return
        }

        // check if player is leader or officer
        val leader = town.leader
        if ( resident !== leader && !town.officers.contains(resident) ) {
            Message.error(player, "Somente líderes e oficiais podem trust/untrust dos jogadores")
            return
        }

        // get other resident
        val target = Nodes.getResidentFromName(args[1])
        if ( target == null ) {
            Message.error(player, "Jogador não encontrado")
            return
        }

        val targetTown = target.town
        if ( targetTown !== town ) {
            Message.error(player, "O jogador não está nesta cidade")
            return
        }
        
        // set player trust
        if ( trust ) {
            Nodes.setResidentTrust(target, true)
            Message.print(player, "${target.name} agora está marcado como confiável")
        }
        else {
            Nodes.setResidentTrust(target, false)
            Message.print(player, "${ChatColor.DARK_AQUA}${target.name} está marcado como não confiável")
        }

    }

    /**
     * @command /town capital
     * Move town home territory to your current player location.
     * (This also changes town spawn location.)
     */
    private fun setCapital(player: Player?, args: Array<String>) {
        if ( player == null ) {
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        val town = resident.town
        if ( town == null ) {
            Message.error(player, "Você não é membro de uma cidade")
            return
        }

        // check if player is leader or officer
        val leader = town.leader
        if ( resident !== leader && !town.officers.contains(resident) ) {
            Message.error(player, "Somente líderes e oficiais podem mover o território da capital da cidade")
            return
        }

        // check if territory belongs to town and isnt home already
        val territory = Nodes.getTerritoryFromPlayer(player)
        if ( territory == null ) {
            Message.error(player, "Esta região não tem território")
            return
        }
        if ( town !== territory.town ) {
            Message.error(player, "Este não é seu território")
            return
        }
        if ( town.home == territory.id ) {
            Message.error(player, "Este já é seu território natal")
            return
        }
        if ( town.moveHomeCooldown > 0 ) {
            val remainingTime = town.moveHomeCooldown
            val remainingTimeString = if ( remainingTime > 0 ) {
                val hour: Long = remainingTime/3600000L
                val min: Long = 1L + (remainingTime - hour * 3600000L)/60000L
                "${hour}hr ${min}min"
            }
            else {
                "0hr 0min"
            }

            Message.error(player, "Você não pode mover o território da cidade por: ${remainingTimeString} ")
            return
        }

        // move home territory
        Nodes.setTownHomeTerritory(town, territory)
        Message.print(player, "Você moveu o território da cidade para id = ${territory.id} (não se esqueça de atualizar /t setspawn)")
    }

    /**
     * @command /town annex
     * Annex an occupied territory and add it to your town
     */
    private fun annexTerritory(player: Player?, args: Array<String>) {
        if ( player == null ) {
            return
        }

        if ( Config.annexDisabled ) {
            Message.error(player, "Anexando desativado")
            return
        }

        if ( !Nodes.war.enabled || !Nodes.war.canAnnexTerritories ) {
            Message.error(player, "Você só pode anexar territórios durante a guerra")
            return
        }

        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        val town = resident.town
        if ( town == null ) {
            Message.error(player, "Você não é membro de uma cidade")
            return
        }

        // check if player is leader or officer
        val leader = town.leader
        if ( resident !== leader && !town.officers.contains(resident) ) {
            Message.error(player, "Somente líderes e oficiais podem anexar territórios")
            return
        }

        // check if territory belongs to town and isnt home already
        val territory = Nodes.getTerritoryFromPlayer(player)
        if ( territory == null ) {
            Message.error(player, "Esta região não tem território")
            return
        }

        val territoryTown = territory.town
        if ( territoryTown === null ) {
            Message.error(player, "Não há cidade aqui")
            return
        }
        
        // check blacklist
        if ( Config.warUseBlacklist && Config.warBlacklist.contains(territoryTown.uuid) ) {
            Message.error(player, "Não é possível anexar esta cidade (blacklisted)")
            return
        }
        if ( Config.useAnnexBlacklist && Config.annexBlacklist.contains(territoryTown.uuid) ) {
            Message.error(player, "Não é possível anexar esta cidade (blacklisted)")
            return
        }

        // check whitelist
        if ( Config.warUseWhitelist ) {
            if ( !Config.warWhitelist.contains(territoryTown.uuid) ) {
                Message.error(player, "Não é possível anexar esta cidade (not whitelisted)")
                return
            }
            else if ( Config.onlyWhitelistCanAnnex && !Config.warWhitelist.contains(town.uuid) ) {
                Message.error(player, "Não é possível anexar territórios porque sua cidade não está na lista de permissões")
                return
            }
        }

        if ( town === territoryTown ) {
            Message.error(player, "Este já é seu território")
            return
        }
        if ( territory.occupier !== town ) {
            Message.error(player, "Você não ocupou este território")
            return
        }
        if ( territoryTown.home == territory.id && territoryTown.territories.size > 1 ) {
            Message.error(player, "Você deve anexar todos os outros territórios desta cidade antes de poder anexar seu território natal")
            return
        }

        val result = Nodes.annexTerritory(town, territory)
        if ( result == true ) {
            Message.print(player, "Território anexado (id = ${territory.id})")
        }
        else {
            Message.error(player, "Falha ao anexar território")
        }
    }

    // =====================================
    // town outpost management subcommands
    // 
    // general usage: /town outpost [subcommand] [args]
    // =====================================
    
    /**
     * @command /town outpost
     * Commands to manage town outposts.
     */
    private fun manageOutpost(sender: CommandSender, args: Array<String>) {
        val player = if ( sender is Player ) sender else null
        if ( player == null ) {
            printOutpostHelp(sender)
            return
        }

        if ( args.size < 2 ) {
            printOutpostHelp(sender)
        }
        else {
            // route subcommand function
            when ( args[1].lowercase() ) {
                "list" -> outpostList(player, args)
                "setspawn" -> outpostSetSpawn(player, args)
                else -> { printOutpostHelp(sender) }
            }
        }
    }

    private fun printOutpostHelp(sender: CommandSender) {
        Message.print(sender, "${ChatColor.BOLD}[Nodes] Gestão de postos avançados da cidade:")
        Message.print(sender, "/town outpost list${ChatColor.WHITE}: Listar postos avançados da cidade")
        Message.print(sender, "/town outpost setspawn${ChatColor.WHITE}: Defina o spawn do posto avançado da cidade para sua localização atual")
        Message.print(sender, "Execute um comando sem argumentos para ver o uso.")
    }
    
    /**
     * @subcommand /town outpost list
     * Print list of town's outposts.
     */
    private fun outpostList(player: Player, args: Array<String>) {
        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        val town = resident.town
        if ( town == null ) {
            Message.error(player, "Você não é membro de uma cidade")
            return
        }

        if ( town.outposts.size > 0 ) {
            Message.print(player, "Postos avançados da cidade:")
            for ( (name, outpost) in town.outposts ) {
                val spawn = outpost.spawn
                Message.print(player, "- ${name}${ChatColor.WHITE}: Território (id=${outpost.territory}, Spawn = (${spawn.x}, ${spawn.y}, ${spawn.z})")
            }
        }
        else {
            Message.error(player, "A cidade não tem postos avançados")
        }
    }

    /**
     * @subcommand /town outpost setspawn
     * Set an outpost's spawn point. Player must be in the outpost territory.
     */
    private fun outpostSetSpawn(player: Player, args: Array<String>) {
        val resident = Nodes.getResident(player)
        if ( resident == null ) {
            return
        }

        val town = resident.town
        if ( town == null ) {
            Message.error(player, "Você não é membro de uma cidade")
            return
        }

        // check if player is leader or officer
        val leader = town.leader
        if ( resident !== leader && !town.officers.contains(resident) ) {
            Message.error(player, "Somente líderes e oficiais podem mover o local de spawn de um posto avançado")
            return
        }

        // check if territory belongs to town and isnt home already
        val territory = Nodes.getTerritoryFromPlayer(player)
        if ( territory == null ) {
            Message.error(player, "Esta região não tem território")
            return
        }
        if ( town !== territory.town ) {
            Message.error(player, "Este não é seu território")
            return
        }
        
        // match outpost to territory
        for ( outpost in town.outposts.values ) {
            if ( outpost.territory == territory.id ) {
                val result = Nodes.setOutpostSpawn(town, outpost, player.location)
                if ( result == true ) {
                    Message.print(player, "Defina o spawn do posto avançado \"${outpost.name}\" para o local atual")
                }
                else {
                    Message.error(player, "Falha ao definir o spawn do posto avançado no local atual")
                }
                return
            }
        }

        // failed to match, return error
        Message.error(player, "Sua cidade não tem nenhum posto avançado neste local")
    }
}