/**
 * Admin commands to manage world
 * - modify towns, nations
 * - war enable/disable 
 * 
 *    /nodesadmin command ...
 *    /na command
 */

package phonon.nodes.commands

import java.util.EnumMap
import kotlin.system.measureTimeMillis
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.ChatColor
import org.bukkit.inventory.ItemStack
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import phonon.nodes.Nodes
import phonon.nodes.Config
import phonon.nodes.Message
import phonon.nodes.objects.*
import phonon.nodes.war.*
import phonon.nodes.serdes.Serializer
import phonon.nodes.serdes.Deserializer
import phonon.nodes.utils.sanitizeString
import phonon.nodes.utils.stringInputIsValid
import phonon.nodes.utils.string.*

// list of all subcommands, used for onTabComplete
private val SUBCOMMANDS: List<String> = listOf(
    "help",
    "reload",
    "war",
    "resident",
    "town",
    "nation",
    "enemy",
    "peace",
    "ally",
    "allyremove",
    "truce",
    "truceremove",
    "treaty",
    "save",
    "load",
    "runincome",
    "playersonline",
    "debug"
)

private val RELOAD_SUBCOMMANDS: List<String> = listOf(
    "config",
    "managers",
    "resources",
    "territory",
)

// war subcommands
private val WAR_SUBCOMMANDS: List<String> = listOf(
    "enable",
    "skirmish",
    "disable",
    "whitelist",
    "blacklist",
)

// resident/player subcommands
private val RESIDENT_SUBCOMMANDS: List<String> = listOf(
    "towncooldown",
)

// town subcommands
private val TOWN_SUBCOMMANDS: List<String> = listOf(
    "create",
    "delete",
    "addplayer",
    "removeplayer",
    "addterritory",
    "removeterritory",
    "captureterritory",
    "releaseterritory",
    "addofficer",
    "removeofficer",
    "leader",
    "removeleader",
    "claimsbonus",
    "claimsannex",
    "claimspenalty",
    "open",
    "income",
    "setspawn",
    "spawn",
    "sethome",
    "sethomecooldown",
    "addoutpost",
    "removeoutpost",
)

// nation subcommands
private val NATION_SUBCOMMANDS: List<String> = listOf(
    "create",
    "delete",
    "addtown",
    "removetown",
    "capital"
)

// debug subcommands
private val DEBUG_SUBCOMMANDS: List<String> = listOf(
    "resource",
    "chunk",
    "territory",
    "resident",
    "town",
    "nation"
)

public class NodesAdminCommand : CommandExecutor, TabCompleter {

    override fun onCommand(sender: CommandSender, cmd: Command, commandLabel: String, args: Array<String>): Boolean {
            
        // no args, print plugin info
        if ( args.size == 0 ) {
            Message.print(sender, "${ChatColor.BOLD}Nodes ${Nodes.version}")
            printHelp(sender)
            return true
        }

        // parse subcommand
        when ( args[0].lowercase() ) {
            "help" -> printHelp(sender)
            "reload" -> reload(sender, args)
            "war" -> war(sender, args)
            "resident" -> manageResident(sender, args)
            "town" -> manageTown(sender, args)
            "nation" -> manageNation(sender, args)
            "enemy" -> setEnemy(sender, args)
            "peace" -> setPeace(sender, args)
            "ally" -> setAlly(sender, args)
            "allyremove" -> removeAlly(sender, args)
            "truce" -> setTruce(sender, args)
            "truceremove" -> removeTruce(sender, args)
            "treaty" -> manageTreaty(sender, args)
            "save" -> saveWorld(sender)
            "load" -> loadWorld(sender)
            "runincome" -> Nodes.runIncome()
            "playersonline" -> Nodes.refreshPlayersOnline()
            "debug" -> debugger(sender, args)
            else -> { Message.error(sender, "Comando inválido, use \"/nodesadmin help\"") }
        }

        return true
    }

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<String>): List<String> {
        // match subcommand
        if ( args.size == 1 ) {
            return filterByStart(SUBCOMMANDS, args[0])
        }
        // match each subcommand format
        else if ( args.size > 1 ) {
            // handle specific subcommands
            when ( args[0].lowercase() ) {
                "reload" -> {
                    if ( args.size == 2 ) {
                        return filterByStart(RELOAD_SUBCOMMANDS, args[1])
                    }
                }

                // /nodesadmin war enable/disable
                "war" -> {
                    if ( args.size == 2 ) {
                        return filterByStart(WAR_SUBCOMMANDS, args[1])
                    }
                }

                // /nodesadmin resident [subcommand]
                "resident" -> {
                    if ( args.size == 2 ) {
                        return filterByStart(RESIDENT_SUBCOMMANDS, args[1])
                    }
                    else if ( args.size > 2 ) {
                        when ( args[1].lowercase() ) {
                            // /nodesadmin resident [subcommand] [player]
                            "towncooldown" -> {
                                if ( args.size == 3 ) {
                                    return filterResident(args[2])
                                }
                            }
                        }
                    }
                }

                // /nodesadmin town [subcommand]
                "town" -> {
                    if ( args.size == 2 ) {
                        return filterByStart(TOWN_SUBCOMMANDS, args[1])
                    }
                    // handle subcommand
                    else if ( args.size > 2 ) {
                        when ( args[1].lowercase() ) {

                            // /nodesadmin town [subcommand] [town] ...
                            "delete",
                            "addterritory",
                            "removeterritory",
                            "captureterritory",
                            "releaseterritory",
                            "claimsbonus",
                            "claimsannex",
                            "claimspenalty",
                            "open",
                            "income",
                            "setspawn",
                            "spawn",
                            "sethome",
                            "sethomecooldown",
                            "removeleader" -> {
                                if ( args.size == 3 ) {
                                    return filterTown(args[2])
                                }
                            }

                            // /nodesadmin town subcommand [town] [name1] [name2] ...
                            "addplayer",
                            "removeplayer" -> {
                                if ( args.size == 3 ) {
                                    return filterTown(args[2])
                                }
                                else {
                                    return filterPlayer(args[args.size-1])
                                }
                            }

                            // /nodesadmin town subcommand [town] [resident]
                            "leader" -> {
                                if ( args.size == 3 ) {
                                    return filterTown(args[2])
                                }
                                else if ( args.size == 4 ) {
                                    val town = Nodes.getTownFromName(args[2])
                                    if ( town !== null ) {
                                        return filterTownResident(town, args[3])
                                    }
                                }
                            }

                            // /nodesadmin town subcommand [town] [resident1] [resident2] ...
                            "addofficer",
                            "removeofficer" -> {
                                if ( args.size == 3 ) {
                                    return filterTown(args[2])
                                }
                                else if ( args.size >= 4 ) {
                                    val town = Nodes.getTownFromName(args[2])
                                    if ( town !== null ) {
                                        return filterTownResident(town, args[args.size-1])
                                    }
                                }
                            }

                            // outpost
                            "addoutpost" -> {
                                if ( args.size == 3 ) {
                                    return filterTown(args[2])
                                }
                            }

                            // /nodesadmin town subcommand [town] [outpost] ...
                            "removeoutpost" -> {
                                if ( args.size == 3 ) {
                                    return filterTown(args[2])
                                }
                                else if ( args.size >= 4 ) {
                                    val town = Nodes.getTownFromName(args[2])
                                    if ( town !== null ) {
                                        return filterByStart(town.outposts.keys.toList(), args[3])
                                    }
                                }
                            }
                        }
                    }
                }

                // /nodesadmin town [subcommand]
                "nation" -> {
                    if ( args.size == 2 ) {
                        return filterByStart(NATION_SUBCOMMANDS, args[1])
                    }
                    // handle subcommand
                    else if ( args.size > 2 ) {
                        when ( args[1].lowercase() ) {
                            
                            // /nodesadmin nation [subcommand] [nation] ...
                            "delete" -> {
                                if ( args.size == 3 ) {
                                    return filterNation(args[2])
                                }
                            }

                            // /nodesadmin nation subcommand [nation] [town1] [town2] ...
                            "addtown",
                            "removetown" -> {
                                if ( args.size == 3 ) {
                                    return filterNation(args[2])
                                }
                                else {
                                    return filterTown(args[args.size-1])
                                }
                            }

                            // /nodesadmin nation subcommand [nation] [town1]
                            "capital" -> {
                                if ( args.size == 3 ) {
                                    return filterNation(args[2])
                                }
                                else if ( args.size == 4 ) {
                                    val nation = Nodes.getNationFromName(args[2])
                                    if ( nation !== null ) {
                                        return filterNationTown(nation, args[3])
                                    }
                                }
                            }
                        }
                    }
                }

                // /nodesadmin subcommand [town/nation] [town/nation]
                "enemy",
                "peace",
                "ally",
                "allyremove",
                "truce",
                "truceremove" -> {
                    if ( args.size == 2 ) {
                        return filterTownOrNation(args[1])
                    }
                    else if ( args.size == 3 ) {
                        return filterTownOrNation(args[2])
                    }
                }

                "treaty" -> {
                    if ( args.size == 2 ) {
                        return filterTownOrNation(args[1])
                    }
                    else if ( args.size == 3 ) {
                        return filterTownOrNation(args[2])
                    }
                }

                // /nodesadmin debug [subcommand]
                "debug" -> {
                    if ( args.size == 2 ) {
                        return filterByStart(DEBUG_SUBCOMMANDS, args[1])
                    }
                    // handle subcommand
                    else if ( args.size > 2 ) {
                        when ( args[1].lowercase() ) {
                            "resident" -> {
                                if ( args.size == 3 ) {
                                    return filterResident(args[2])
                                }
                            }

                            "town" -> {
                                if ( args.size == 3 ) {
                                    return filterTown(args[2])
                                }
                            }

                            "nation" -> {
                                if ( args.size == 3 ) {
                                    return filterNation(args[2])
                                }
                            }
                        }
                    }
                }

            }
        }

        return listOf()
    }

    private fun printHelp(sender: CommandSender) {
        Message.print(sender, "[Nodes] Comandos de administração:")
        Message.print(sender, "/nodesadmin reload${ChatColor.WHITE}: Recarrega módulos do plugin")
        Message.print(sender, "/nodesadmin war${ChatColor.WHITE}: Enable/disable war")
        Message.print(sender, "/nodesadmin town${ChatColor.WHITE}: Gerenciar cidades (veja \"/nodesadmin town help\")")
        Message.print(sender, "/nodesadmin nation${ChatColor.WHITE}: Gerenciar nações (veja \"/nodesadmin nation help\")")
        Message.print(sender, "/nodesadmin enemy${ChatColor.WHITE}: Faça duas cidades/nações inimigas")
        Message.print(sender, "/nodesadmin peace${ChatColor.WHITE}: Estabelece a paz entre duas cidades/nações")
        Message.print(sender, "/nodesadmin ally${ChatColor.WHITE}: Estabelece aliança entre duas cidades/nações")
        Message.print(sender, "/nodesadmin allyremove${ChatColor.WHITE}: Remove aliança entre duas cidades/nações")
        Message.print(sender, "/nodesadmin truce${ChatColor.WHITE}: Estabelece trégua entre duas cidades/nações")
        Message.print(sender, "/nodesadmin truceremove${ChatColor.WHITE}: Remove a trégua entre duas cidades/nações")
        Message.print(sender, "/nodesadmin save${ChatColor.WHITE}: Força salvar world")
        Message.print(sender, "/nodesadmin load${ChatColor.WHITE}: Força de carga mundial")
        Message.print(sender, "/nodesadmin runincome${ChatColor.WHITE}: Gera renda para todas as cidades")
        Message.print(sender, "/nodesadmin debug${ChatColor.WHITE}: Debugger de objetos do mundo")
        return
    }

    /**
     * @command /nodesadmin reload [config|managers|territory]
     * Reload components of Nodes engine
     */
    private fun reload(sender: CommandSender, args: Array<String>) {
        // print general war state
        if ( args.size < 2 ) {
            Message.print(sender, "Possibilidades de recarga: \"/nodesadmin reload [config|managers|resources|territory]\"")
            return
        }

        val subcommand = args[1].lowercase()
        if ( subcommand == "config" ) {
            Nodes.reloadConfig()
            Message.print(sender, "[Nodes] reloaded configs")
        }
        else if ( subcommand == "managers" ) {
            Nodes.reloadManagers()
            Message.print(sender, "[Nodes] reloaded manager tasks")
        }
        else if ( subcommand == "resources" ) {
            val success = Nodes.reloadWorldJson(
                reloadResources = true,
                reloadTerritories = false,
            )
            if ( success ) {
                Message.print(sender, "[Nodes] reloaded resources and territories")
            } else {
                Message.error(sender, "[Nodes] failed to reload resources and territories")
            }
        }
        else if ( subcommand == "territory" ) {
            // parse territory ids
            if ( args.size < 3 ) {
                Message.print(sender, "Usa: \"/nodesadmin reload territory *\"${ChatColor.WHITE}: recarrega TODOS os territórios")
                Message.print(sender, "Usa: \"/nodesadmin reload territory id1 id2 id3 ...\"${ChatColor.WHITE}: recarrega ids específicos")
                return
            }

            val terrIds: List<TerritoryId>? = if ( args[2] == "*" ) { // reload ALL territories (don't specify ids)
                null
            } else { // load specific ids: parse from chat input
                val ids = HashSet<TerritoryId>()
                
                // validate id exists in territories (don't allow reloading NEW territories,
                // since this can cause issues and instability if ids/neighbors are changing)
                for ( i in 2 until args.size ) {
                    try {
                        val id = TerritoryId(args[i].toInt())
                        val terr = Nodes.getTerritoryFromId(id)
                        if ( terr == null ) {
                            Message.error(sender, "O id do território \"${id}\" não existe. Isso só pode recarregar territórios existentes.")
                            return
                        }
                        ids.add(id)
                    } catch ( err: Exception ) {
                        Message.error(sender, "ID inválido: \"${args[i]}\"")
                        return
                    }
                }

                ids.toList()
            }

            val success = Nodes.reloadWorldJson(
                reloadResources = false,
                reloadTerritories = true,
                territoryIds = terrIds,
            )

            val terrIdsString = terrIds?.let { ids -> "territórios ${ids}" } ?: "todos os territórios"

            if ( success ) {
                Message.print(sender, "[Nodes] reloaded ${terrIdsString}")
            } else {
                Message.error(sender, "[Nodes] failed to reload ${terrIdsString}")
            }
        }
        else {
            Message.print(sender, "Reload possibilities: \"/nodesadmin reload [config|managers|resources|territory]\"")
        }
    }

    /**
     * @command /nodesadmin war [enable|disable]
     * Enables/disables war
     */
    private fun war(sender: CommandSender, args: Array<String>) {
        // print general war state
        if ( args.size < 2 ) {
            Nodes.war.printInfo(sender, true)
            Message.print(sender, "Alternar estado: \"/nodesadmin war [enable|disable]\"")
        }
        // war subcommands
        else {
            val function = args[1].lowercase()
            // full war: allow annex, can attack any territory
            when ( function ) {
                "enable" -> {
                    Nodes.enableWar(true, false, true)
                    Message.broadcast("${ChatColor.DARK_RED}${ChatColor.BOLD}NodesWar/Guerra habilitado")

                    // play MENACING wither spawn sound
                    for ( p in Bukkit.getOnlinePlayers() ) {
                        p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1.0f, 0.0f);
                    }
                }

                // cannot annex, cannot attack home territory, can only hit borders
                "skirmish" -> {
                    Nodes.enableWar(false, true, Config.allowDestructionDuringSkirmish)
                    Message.broadcast("${ChatColor.DARK_RED}${ChatColor.BOLD}Conflitos de fronteira de Nodes habilitadas")

                    // play MENACING wither spawn sound
                    for ( p in Bukkit.getOnlinePlayers() ) {
                        p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1.0f, 0.0f);
                    }
                }

                "disable" -> {
                    if ( Nodes.war.enabled == true ) {
                        Nodes.disableWar()
                        Message.broadcast("${ChatColor.BOLD}NodesWar/Guerra desabilitado")
                    }
                    else {
                        Message.error(sender, "NodesWar/Guerra já desabilitados")
                    }
                }

                // prints config whitelist
                "whitelist" -> {
                    if ( Config.warUseWhitelist ) {
                        Message.print(sender, "[War/Guerra] Lista de permissões de ataques à cidade:")
                        for ( town in Nodes.towns.values ) {
                            if ( Config.warWhitelist.contains(town.uuid) ) {
                                Message.print(sender, "${ChatColor.GRAY}- ${town.name}")
                            }
                        }
                    }
                    else {
                        Message.print(sender, "${ChatColor.GRAY}[War/Guerra] Nenhuma lista de permissões de cidades")
                    }
                }

                // print config blacklist
                "blacklist" -> {
                    if ( Config.warUseBlacklist ) {
                        Message.print(sender, "[War/Guerra] Lista negra de ataques à cidade:")
                        for ( town in Nodes.towns.values ) {
                            if ( Config.warBlacklist.contains(town.uuid) ) {
                                Message.print(sender, "${ChatColor.GRAY}- ${town.name}")
                            }
                        }
                    }
                    else {
                        Message.print(sender, "${ChatColor.GRAY}[War/Guerra] Nenhuma lista negra de cidades")
                    }
                }

                else -> {
                    Message.print(sender, "War/Guerra: \"/nodesadmin war [enable|disable]\"")
                }
            }
        }
    }

    // =============================================================
    // resident management commands
    // - change town create cooldown
    // =============================================================

    // route command to further subcommands
    private fun manageResident(sender: CommandSender, args: Array<String>) {
        if ( args.size < 2 ) {
            printTownHelp(sender)
        }
        else {
            // route subcommand function
            when ( args[1].lowercase() ) {
                "help" -> printResidentHelp(sender)
                "towncooldown" -> setResidentTownCooldown(sender, args)
                else -> { printResidentHelp(sender) }
            }
        }
    }

    private fun printResidentHelp(sender: CommandSender) {
        Message.print(sender, "${ChatColor.BOLD}[War/Guerra] Administração da cidade:")
        Message.print(sender, "/nodesadmin resident towncooldown${ChatColor.WHITE}: Alterar tempo de espera da cidade residente")
        Message.print(sender, "Execute um comando sem argumentos para ver o uso.")
    }

    private fun setResidentTownCooldown(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin resident towncooldown [player] [number]")
            return
        }

        val residentName = args[2]
        val resident = Nodes.getResidentFromName(residentName)
        if ( resident === null ) {
            Message.error(sender, "O residente \"${residentName}\" não existe")
            return
        }

        val cooldown: Long = Math.max(0, args[3].toLong())

        Nodes.setResidentTownCreateCooldown(resident, cooldown)
    }

    // =============================================================
    // town management commands
    // - create/delete towns
    // - toggle town properties, players
    // - modify town territories, claims bonus, ...
    // =============================================================

    // route command to further subcommands
    private fun manageTown(sender: CommandSender, args: Array<String>) {
        if ( args.size < 2 ) {
            printTownHelp(sender)
        }
        else {
            // route subcommand function
            when ( args[1].lowercase() ) {
                "create" -> createTown(sender, args)
                "delete" -> deleteTown(sender, args)
                "addplayer" -> addPlayerToTown(sender, args)
                "removeplayer" -> removePlayerFromTown(sender, args)
                "addterritory" -> addTerritoryToTown(sender, args)
                "removeterritory" -> removeTerritoryFromTown(sender, args)
                "captureterritory" -> captureTerritory(sender, args)
                "releaseterritory" -> releaseTerritory(sender, args)
                "claimsbonus" -> setClaimsBonus(sender, args)
                "claimsannex" -> setClaimsAnnexed(sender, args)
                "claimspenalty" -> setClaimsPenalty(sender, args)
                "setspawn" -> townSetSpawn(sender, args)
                "spawn" -> townSpawn(sender, args)
                "addofficer" -> addTownOfficer(sender, args)
                "removeofficer" -> removeTownOfficer(sender, args)
                "leader" -> setTownLeader(sender, args)
                "open" -> setTownOpen(sender, args)
                "income" -> townIncome(sender, args)
                "sethome" -> setTownHome(sender, args)
                "sethomecooldown" -> setTownMoveHomeCooldown(sender, args)
                "addoutpost" -> addOutpostToTown(sender, args)
                "removeoutpost" -> removeOutpostFromTown(sender, args)
                else -> { printTownHelp(sender) }
            }
        }
    }

    private fun printTownHelp(sender: CommandSender) {
        Message.print(sender, "${ChatColor.BOLD}[Nodes] Administração da cidade:")
        Message.print(sender, "/nodesadmin town create${ChatColor.WHITE}: Crie uma nova cidade")
        Message.print(sender, "/nodesadmin town delete${ChatColor.WHITE}: Excluir cidade existente")
        Message.print(sender, "/nodesadmin town addplayer${ChatColor.WHITE}: Adicionar jogadores à cidade")
        Message.print(sender, "/nodesadmin town removeplayer${ChatColor.WHITE}: Remover jogadores da cidade")
        Message.print(sender, "/nodesadmin town addterritory${ChatColor.WHITE}: Adicionar territórios à cidade")
        Message.print(sender, "/nodesadmin town removeterritory${ChatColor.WHITE}: Remover territórios da cidade")
        Message.print(sender, "/nodesadmin town captureterritory${ChatColor.WHITE}: Adicionar territórios capturados à cidade")
        Message.print(sender, "/nodesadmin town releaseterritory${ChatColor.WHITE}: Liberte territórios capturados")
        Message.print(sender, "/nodesadmin town claimsbonus${ChatColor.WHITE}: Definir reivindicações de bônus da cidade")
        Message.print(sender, "/nodesadmin town claimsannex${ChatColor.WHITE}: Definir penalidade de reivindicações anexas da cidade")
        Message.print(sender, "/nodesadmin town setspawn${ChatColor.WHITE}: Defina o local de geração da cidade")
        Message.print(sender, "/nodesadmin town spawn${ChatColor.WHITE}: Vá para o spawn da cidade")
        Message.print(sender, "/nodesadmin town addofficer${ChatColor.WHITE}: Adicionar oficial à cidade")
        Message.print(sender, "/nodesadmin town removeofficer${ChatColor.WHITE}:Remover oficial da cidade")
        Message.print(sender, "/nodesadmin town leader${ChatColor.WHITE}: Definir líder da cidade para jogador")
        Message.print(sender, "/nodesadmin town open${ChatColor.WHITE}: A cidade de Toggle está aberta para participar")
        Message.print(sender, "/nodesadmin town income${ChatColor.WHITE}: Ver o inventário de renda de uma cidade")
        Message.print(sender, "/nodesadmin town addoutpost${ChatColor.WHITE}: Adicionar um posto avançado a uma cidade")
        Message.print(sender, "/nodesadmin town removeoutpost${ChatColor.WHITE}: Remover um posto avançado de uma cidade")
        Message.print(sender, "Execute um comando sem argumentos para ver o uso.")
    }

    /**
     * @command /nodesadmin town create [name] [id1] [id2] ...
     * Creates a town from name and list of territory ids.
     * The first id is required and becomes the home territory.
     * This town is created without any residents or leader.
     */
    private fun createTown(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin town create [name] [id1] [id2] ...")
            Message.error(sender, "Cada id é um id de território (primeiro id necessário)")
            return
        }

        // get town name
        if ( !stringInputIsValid(args[2]) ) {
            Message.error(sender, "Nome da cidade inválido")
            return
        }
        val name = sanitizeString(args[2])

        // map ids to territories
        val territories: MutableList<Territory> = mutableListOf()
        for ( i in 3 until args.size ) {
            val id = TerritoryId(args[i].toInt())
            val terr = Nodes.territories[id]
            if ( terr == null || terr.town != null ) {
                Message.error(sender, "Território inválido id=${id}: não existe ou já tem cidade")
                return
            }
            else {
                territories.add(terr)
            }
        }

        // first territory is new town home
        val town = Nodes.createTown(name, territories[0], null).getOrElse({ err ->
            Message.error(sender, "Falha ao criar cidade: ${err.message}")
            return
        })

        // add the other territories
        for ( i in 1 until territories.size ) {
            Nodes.addTerritoryToTown(town, territories[i])
        }

        Message.print(sender, "Criou a cidade \"${name}\" com ${territories.size} territórios")
    }

    /**
     * @command /nodesadmin town delete [name]
     * Deletes town with given name.
     */
    private fun deleteTown(sender: CommandSender, args: Array<String>) {
        if ( args.size < 3 ) {
            Message.error(sender, "Usa: \"/nodesadmin town delete [name]")
            return
        }

        val name = args[2]
        val town = Nodes.towns.get(name)
        if ( town != null ) {
            Nodes.destroyTown(town)
            Message.print(sender, "A cidade \"${name}\" foi excluída")
        }
        else {
            Message.error(sender, "A cidade \"${name}\" não existe")
        }
    }
    
    /**
     * @command /nodesadmin town addplayer [name] [player1] [player2] ...
     * Add list of player names [player] to town from [name].
     */
    private fun addPlayerToTown(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin town addplayer [name] [player1] [player2] ...")
            Message.error(sender, "O nome do primeiro jogador é obrigatório")
            return
        }

        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        // get residents from player names, error out if any do not exist
        val residents: MutableList<Resident> = mutableListOf()
        for ( i in 3 until args.size ) {
            val res = Nodes.getResidentFromName(args[i])
            if ( res == null ) {
                Message.error(sender, "O jogador \"${args[i]}\" não existe")
                return
            }
            residents.add(res)
        }

        // add residents to town
        for ( r in residents ) {
            Nodes.addResidentToTown(town, r)
            Message.print(sender, "Adicionado \"${r.name}\" à cidade \"${town.name}\"")
        }
    }

    /**
     * @command /nodesadmin town removeplayer [name] [player1] [player2] ...
     * Remove list of player names [player] from town from [name].
     */
    private fun removePlayerFromTown(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin town removeplayer [name] [player1] [player2] ...")
            Message.error(sender, "O nome do primeiro jogador é obrigatório")
            return
        }

        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        // get residents from player names, error out if any do not exist
        val residents: MutableList<Resident> = mutableListOf()
        for ( i in 3 until args.size ) {
            val res = Nodes.getResidentFromName(args[i])
            if ( res == null ) {
                Message.error(sender, "O jogador \"${args[i]}\" não existe")
                return
            }
            residents.add(res)
        }

        // add residents to town
        for ( r in residents ) {
            Nodes.removeResidentFromTown(town, r)
            Message.print(sender, "Removido \"${r.name}\" da cidade \"${town.name}\"")
        }
    }

    /**
     * @command /nodesadmin town addterritory [name] [id1] [id2] ...
     * Add list of territory from their ids to town from [name].
     * This ignores chunk claiming limits for a town.
     */
    private fun addTerritoryToTown(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin town addterritory [name] [id1] [id2] ...")
            Message.error(sender, "O primeiro ID do território é obrigatório")
            return
        }

        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        // map ids to territories
        val territories: MutableList<Territory> = mutableListOf()
        for ( i in 3 until args.size ) {
            val id = TerritoryId(args[i].toInt())
            val terr = Nodes.territories[id]
            if ( terr == null || terr.town != null ) {
                Message.error(sender, "Território inválido id=${id}: não existe ou já tem cidade")
                return
            }
            else {
                territories.add(terr)
            }
        }

        // add territories
        for ( terr in territories ) {
            Nodes.addTerritoryToTown(town, terr)
        }

        Message.print(sender, "Adicionados ${territories.size} territórios à cidade \"${town.name}\"")
    }

    /**
     * @command /nodesadmin town removeterritory [name] [id1] [id2] ...
     * Remove list of territory from their ids to town from [name].
     */
    private fun removeTerritoryFromTown(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin town removeterritory [name] [id1] [id2] ...")
            Message.error(sender, "O primeiro ID do território é obrigatório")
            return
        }

        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        // map ids to territories
        val territories: MutableList<Territory> = mutableListOf()
        for ( i in 3 until args.size ) {
            val id = TerritoryId(args[i].toInt())
            val terr = Nodes.territories[id]
            if ( terr == null || terr?.town != town ) {
                Message.error(sender, "Território inválido id=${id}: não pertence à cidade")
                return
            }
            else if ( town.home == terr.id ) {
                Message.error(sender, "Não é possível remover o território de origem da cidade id=${id}")
                return
            }
            else {
                territories.add(terr)
            }
        }

        // remove territories
        for ( terr in territories ) {
            Nodes.unclaimTerritory(town, terr)
        }

        Message.print(sender, "Removidos ${territories.size} territórios para a cidade \"${town.name}\"")
    }

    /**
     * @command /nodesadmin town captureterritory [town] [id1] [id2] ...
     * Makes town capture list of territory from their ids
     */
    private fun captureTerritory(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin town captureterritory [name] [id1] [id2] ...")
            Message.error(sender, "O primeiro ID do território é obrigatório")
            return
        }

        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        // map ids to territories
        val territories: MutableList<Territory> = mutableListOf()
        for ( i in 3 until args.size ) {
            val id = TerritoryId(args[i].toInt())
            val terr = Nodes.territories[id]
            if ( terr == null || terr.town == town ) {
                Message.error(sender, "Território inválido id=${id}: não existe ou pertence à cidade")
                return
            }
            else {
                territories.add(terr)
            }
        }

        // add territories
        for ( terr in territories ) {
            Nodes.captureTerritory(town, terr)
        }

        Message.print(sender, "Capturados ${territories.size} territórios para a cidade \"${town.name}\"")
    }
    
    /**
     * @command /nodesadmin town releaseterritory [id1] [id2] ...
     * Releases list of territory ids from their current occupier
     */
    private fun releaseTerritory(sender: CommandSender, args: Array<String>) {
        if ( args.size < 3 ) {
            Message.error(sender, "Usa: /nodesadmin town releaseterritory [id1] [id2] ...")
            Message.error(sender, "O primeiro ID do território é obrigatório")
            return
        }

        // map ids to territories
        val territories: MutableList<Territory> = mutableListOf()
        for ( i in 2 until args.size ) {
            val id = TerritoryId(args[i].toInt())
            val terr = Nodes.territories[id]
            if ( terr == null ) {
                Message.error(sender, "Território inválido id=${id}: não existe")
                return
            }
            else {
                territories.add(terr)
            }
        }

        // add territories
        for ( terr in territories ) {
            Nodes.releaseTerritory(terr)
        }

        Message.print(sender, "Libertou ${territories.size} territórios sob ocupação")
    }

    /**
     * @command /nodesadmin town claimsbonus [town] [#]
     * Set town bonus claims.
     */
    private fun setClaimsBonus(sender: CommandSender, args: Array<String>) {
        if ( args.size < 3 ) {
            Message.error(sender, "Usa: /nodesadmin town claimsbonus [town] [#]")
            return
        }

        // get town
        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }
        
        // print bonus claims for town
        if ( args.size == 3 ) {
            Message.print(sender, "Reivindicações de bônus da cidade \"${townName}\": ${town.claimsBonus}")
        }
        // set town bonus claims
        else if ( args.size > 3 ) {
            val bonus = args[3].toInt()

            // set claims
            Nodes.setClaimsBonus(town, bonus)

            Message.print(sender, "Os pedidos de bônus da cidade \"${townName}\" serão definidos como ${bonus}")
        }
    }

    /**
     * @command /nodesadmin town claimspenalty [town] [#]
     * Set town penalty claims.
     */
    private fun setClaimsPenalty(sender: CommandSender, args: Array<String>) {
        if ( args.size < 3 ) {
            Message.error(sender, "Usa: /nodesadmin town claimspenalty [town] [#]")
            return
        }

        // get town
        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }
        
        // print bonus claims for town
        if ( args.size == 3 ) {
            Message.print(sender, "A cidade \"${townName}\" reivindica a penalidade: ${town.claimsPenalty}")
        }
        // set town bonus claims
        else if ( args.size > 3 ) {
            val num = args[3].toInt()

            // set claims
            Nodes.setClaimsPenalty(town, num)

            Message.print(sender, "Cidade \"${townName}\" reivindica multa definida para ${num}")
        }
    }

    /**
     * @command /nodesadmin town claimsannex [town] [#]
     * Set town bonus claims.
     */
    private fun setClaimsAnnexed(sender: CommandSender, args: Array<String>) {
        if ( args.size < 3 ) {
            Message.error(sender, "Usa: /nodesadmin town claimsannex [town] [#]")
            return
        }

        // get town
        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }
        
        // print bonus claims for town
        if ( args.size == 3 ) {
            Message.print(sender, "Cidade \"${townName}\" anexa reivindicações de penalidade: ${town.claimsAnnexed}")
        }
        // set town bonus claims
        else if ( args.size > 3 ) {
            val value = args[3].toInt()

            // set claims
            Nodes.setClaimsAnnexed(town, value)

            Message.print(sender, "A cidade \"${townName}\" anexou reivindicações de multa definida para ${value}")
        }
    }

    /**
     * @command /nodesadmin town addofficer [town] [player]
     * Add officer to town
     */
    private fun addTownOfficer(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin town addofficer [town] [player]")
            return
        }

        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        // get residents from player names, error out if any do not exist
        val residents: MutableList<Resident> = mutableListOf()
        for ( i in 3 until args.size ) {
            val res = Nodes.getResidentFromName(args[i])
            if ( res === null ) {
                Message.error(sender, "O jogador \"${args[i]}\" não existe")
                return
            }
            if ( res.town !== town ) {
                Message.error(sender, "O jogador \"${args[i]}\" não pertence a ${town.name}")
                return
            }
            residents.add(res)
        }

        // make residents officers
        for ( r in residents ) {
            Nodes.townAddOfficer(town, r)
            Message.print(sender, "Nomeou \"${r.name}\" oficial de \"${town.name}\"")
        }
    }

    /**
     * @command /nodesadmin town removeofficer [town] [player]
     * Remove officer from town
     */
    private fun removeTownOfficer(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin town removeofficer [town] [player]")
            return
        }

        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        // get residents from player names, error out if any do not exist
        val residents: MutableList<Resident> = mutableListOf()
        for ( i in 3 until args.size ) {
            val res = Nodes.getResidentFromName(args[i])
            if ( res === null ) {
                Message.error(sender, "O jogador \"${args[i]}\" não existe")
                return
            }
            if ( res.town !== town ) {
                Message.error(sender, "O jogador \"${args[i]}\" não pertence a ${town.name}")
                return
            }
            residents.add(res)
        }

        // make residents officers
        for ( r in residents ) {
            Nodes.townRemoveOfficer(town, r)
            Message.print(sender, "Removido \"${r.name}\" como oficial de \"${town.name}\"")
        }
    }

    /**
     * @command /nodesadmin town leader [town] [player]
     * Set town resident as new town leader
     */
    private fun setTownLeader(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin town leader [town] [player]")
            return
        }

        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town === null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        val playerName = args[3]
        val resident = Nodes.getResidentFromName(playerName)
        if ( resident === null ) {
            Message.error(sender, "O jogador \"${playerName}\" não existe")
            return
        }
        if ( resident.town !== town ) {
            Message.error(sender, "O jogador \"${playerName}\" não é membro de \"${town.name}\"")
            return
        }

        Nodes.townSetLeader(town, resident)
        Message.print(sender, "O jogador \"${playerName}\" agora é o líder de \"${town.name}\"")
    }

    /**
     * @command /nodesadmin town removeleader [town]
     * Remove town's leader (makes town leaderless)
     */
    private fun removeTownLeader(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin town leader [town] [player]")
            return
        }

        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town === null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        Nodes.townSetLeader(town, null)
        Message.print(sender, "Líder removido de \"${town.name}\"")
    }

    /**
     * @command /nodesadmin town open [town]
     * Toggle whether town is open to join
     */
    private fun setTownOpen(sender: CommandSender, args: Array<String>) {
        if ( args.size < 3 ) {
            Message.error(sender, "Usa: /nodesadmin town open [town]")
            return
        }

        // get town
        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        // set town open state
        Nodes.setTownOpen(town, !town.isOpen)

        Message.print(sender, "A cidade \"${townName}\" está aberta definida como ${town.isOpen}")
    }

    /**
     * @command /nodesadmin town income [town]
     * View a town's income inventory gui (must run ingame).
     */
    private fun townIncome(sender: CommandSender, args: Array<String>) {
        val player: Player? = if ( sender is Player ) sender else null
        if ( player == null ) {
            Message.print(sender, "Deve ser executado no jogo")
            return
        }

        if ( args.size < 3 ) {
            Message.error(sender, "Usa: /nodesadmin town income [town]")
            return
        }

        // get town
        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        // open town inventory
        player.openInventory(Nodes.getTownIncomeInventory(town))
    }

    /**
     * @command /nodesadmin town setspawn [town]
     * Set town spawn to player location (must run ingame).
     */
    private fun townSetSpawn(sender: CommandSender, args: Array<String>) {
        val player: Player? = if ( sender is Player ) sender else null
        if ( player == null ) {
            Message.print(sender, "Deve ser executado no jogo")
            return
        }

        if ( args.size < 3 ) {
            Message.error(sender, "Usa: /nodesadmin town setspawn [town]")
            return
        }

        // get town
        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        val result = Nodes.setTownSpawn(town, player.location)
        
        if ( result == true ) {
            Message.print(player, "Cidade \"${townName}\" spawn definida para o local atual")
        }
        else {
            Message.error(player, "O local de spawn deve ser dentro do território da cidade")
        }

    }

    /**
     * @command /nodesadmin town spawn [town]
     * Spawn at a town's spawn
     */
    private fun townSpawn(sender: CommandSender, args: Array<String>) {
        val player: Player? = if ( sender is Player ) sender else null
        if ( player == null ) {
            Message.print(sender, "Deve ser executado no jogo")
            return
        }

        if ( args.size < 3 ) {
            Message.error(sender, "Usa: /nodesadmin town spawn [town]")
            return
        }

        // get town
        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town === null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        player.teleport(town.spawnpoint)
    }

    /**
     * @command /nodesadmin town sethome [town] [id]
     * Set a town's home territory
     */
    private fun setTownHome(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin town sethome [name] [id]")
            return
        }

        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        // get new home territory
        val id = TerritoryId(args[3].toInt())
        val terr = Nodes.territories[id]
        if ( terr == null ) {
            Message.error(sender, "Território inválido id=${id}: não existe")
            return
        }

        // set town home territory
        if ( town !== terr.town ) {
            Message.error(sender, "Território inválido id=${id}: não pertence à cidade")
            return
        }

        if ( town.home == terr.id ) {
            Message.error(sender, "Território inválido id=${id}: já é território de origem")
            return
        }

        Nodes.setTownHomeTerritory(town, terr)
        Message.print(sender, "Território inicial \"${townName}\" movido para id = ${terr.id}")
    }

    /**
     * @command /nodesadmin town setHomeCooldown [town] [int]
     * Set a town's move home cooldown
     */
    private fun setTownMoveHomeCooldown(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin town sethome [name] [id]")
            return
        }

        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        // get new home territory
        val cooldown: Long = Math.max(0L, args[3].toLong())
        
        Nodes.setTownHomeMoveCooldown(town, cooldown)
        Message.print(sender, "Defina o tempo de espera do movimento da cidade \"${townName}\" para ${cooldown} ms")
    }

    /**
     * @command /nodesadmin town addoutpost [town] [name] [id]
     * Add an outpost with name to town at territory id
     */
    private fun addOutpostToTown(sender: CommandSender, args: Array<String>) {
        if ( args.size < 5 ) {
            Message.error(sender, "Usa: /nodesadmin town addoutpost [town] [name] [id]")
            return
        }

        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        // get outpost name
        val name = args[3]
        if ( town.outposts.contains(name) ) {
            Message.error(sender, "A cidade já tem um posto avançado chamado: \"${name}\"")
            return
        }
        
        // get outpost territory
        val id = TerritoryId(args[4].toInt())
        val terr = Nodes.territories.get(id)
        if ( terr == null ) {
            Message.error(sender, "Território inválido id=${id}: não existe")
            return
        }

        // set town home territory
        if ( town !== terr.town ) {
            Message.error(sender, "Território inválido id=${id}: não pertence à cidade")
            return
        }

        val result = Nodes.createTownOutpost(town, name, terr)
        if ( result == true ) {
            Message.print(sender, "Criado posto avançado \"${name}\" para \"${townName}\" no território id = ${terr.id}")
        }
        else {
            Message.error(sender, "Falha ao criar posto avançado \"${name}\" para \"${townName}\"")
        }
    }

    /**
     * @command /nodesadmin town removeoutpost [town] [name]
     * Remove outpost from town with given name
     */
    private fun removeOutpostFromTown(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin town removeoutpost [town] [name]")
            return
        }

        val townName = args[2]
        val town = Nodes.towns.get(townName)
        if ( town == null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }

        // get outpost name
        val name = args[3]
        if ( !town.outposts.contains(name) ) {
            Message.error(sender, "A cidade não tem posto avançado chamado: \"${name}\"")
            return
        }

        val result = Nodes.destroyTownOutpost(town, name)
        if ( result == true ) {
            Message.print(sender, "Posto avançado \"${name}\" removido de \"${townName}\"")
        }
        else {
            Message.error(sender, "Falha ao remover o posto avançado \"${name}\" de \"${townName}\"")
        }
    }

    // TODO: town perm toggles

    // =============================================================
    // nation management commands:
    // - create/delete nations
    // - toggle nation properties, alliances, towns, ...
    // =============================================================

    // route command to further subcommands
    private fun manageNation(sender: CommandSender, args: Array<String>) {
        if ( args.size < 2 ) {
            printNationHelp(sender)
        }
        else {
            // route subcommand function
            when ( args[1].lowercase() ) {
                "create" -> createNation(sender, args)
                "delete" -> deleteNation(sender, args)
                "addtown" -> addTownToNation(sender, args)
                "removetown" -> removeTownFromNation(sender, args)
                "capital" -> setNationCapital(sender, args)
                else -> { printNationHelp(sender) }
            }
        }
    }

    private fun printNationHelp(sender: CommandSender) {
        Message.print(sender, "${ChatColor.BOLD}[Nodes] Gerenciamento de nação administrativa:")
        Message.print(sender, "/nodesadmin nation create${ChatColor.WHITE}: Crie uma nova nação")
        Message.print(sender, "/nodesadmin nation delete${ChatColor.WHITE}: Excluir nação existente")
        Message.print(sender, "/nodesadmin nation addtown${ChatColor.WHITE}: Adicionar cidades à nação")
        Message.print(sender, "/nodesadmin nation removetown${ChatColor.WHITE}: Remover cidades da nação")
        Message.print(sender, "/nodesadmin nation capital${ChatColor.WHITE}: Defina a capital do país")
        Message.print(sender, "Execute um comando sem argumentos para ver o uso.")
    }

    /**
     * @command /nodesadmin nation create [name] [town1] [town2] ...
     * Creates a new nation with [name] with list of towns.
     * [town1] required (cannot have empty nations).
     */
    private fun createNation(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin nation create [name] [town1] [town2] ...")
            Message.error(sender, "Lista de nomes de cidades")
            return
        }

        // get nation name
        if ( !stringInputIsValid(args[2]) ) {
            Message.error(sender, "Nome de nação inválido")
            return
        }
        val nationName = sanitizeString(args[2])

        // get towns
        val towns: MutableList<Town> = mutableListOf()
        for ( i in 3 until args.size ) {
            val townName = args[i]
            val town = Nodes.towns.get(townName)
            if ( town == null || town.nation != null ) {
                Message.error(sender, "Cidade inválida \"${townName}\": não existe ou já tem nação")
                return
            }
            else {
                towns.add(town)
            }
        }

        // create new nation from town
        val nation = Nodes.createNation(nationName, towns[0], towns[0].leader).getOrElse({ err ->
            Message.error(sender, "Falha ao criar nação: ${err.message}")
            return
        })

        // add other towns
        for ( i in 1 until towns.size ) {
            Nodes.addTownToNation(nation, towns[i])
        }

        Message.print(sender, "Criou a nação \"${nationName}\" com ${towns.size} cidades")
    }

    /**
     * @command /nodesadmin nation delete [name]
     * Deletes nation [name].
     */
    private fun deleteNation(sender: CommandSender, args: Array<String>) {
        if ( args.size < 3 ) {
            Message.error(sender, "Usa: /nodesadmin nation delete [name]")
            return
        }

        val name = args[2]
        val nation = Nodes.nations.get(name)
        if ( nation != null ) {
            Nodes.destroyNation(nation)
            Message.print(sender, "A nação \"${name}\" foi excluída")
        }
        else {
            Message.error(sender, "A nação \"${name}\" não existe")
        }
    }

    /**
     * @command /nodesadmin nation addtown [name] [town1] [town2] ...
     * Add list of towns to nation [name].
     */
    private fun addTownToNation(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin nation addtown [name] [town1] [town2] ...")
            Message.error(sender, "O primeiro nome da cidade é obrigatório")
            return
        }

        val nationName = args[2]
        val nation = Nodes.nations.get(nationName)
        if ( nation == null ) {
            Message.error(sender, "A nação \"${nationName}\" não existe")
            return
        }

        // get residents from player names, error out if any do not exist
        val towns: MutableList<Town> = mutableListOf()
        for ( i in 3 until args.size ) {
            val town = Nodes.towns.get(args[i])
            if ( town == null || town.nation != null ) {
                Message.error(sender, "Cidade inválida \"${args[i]}\": não existe ou já tem uma nação")
                return
            }
            towns.add(town)
        }

        // add towns
        for ( town in towns ) {
            Nodes.addTownToNation(nation, town)
            Message.print(sender, "Adicionada a cidade \"${town.name}\" à nação \"${nation.name}\"")
        }
    }

    /**
     * @command /nodesadmin nation removetown [name] [town1] [town2] ...
     * Remove list of towns from nation [name].
     */
    private fun removeTownFromNation(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin nation removetown [name] [town1] [town2] ...")
            Message.error(sender, "O primeiro nome da cidade é obrigatório")
            return
        }

        val nationName = args[2]
        val nation = Nodes.nations.get(nationName)
        if ( nation == null ) {
            Message.error(sender, "A nação \"${nationName}\" não existe")
            return
        }

        // get towns, error out if any do not exist or do not belong to nation
        val towns: MutableList<Town> = mutableListOf()
        for ( i in 3 until args.size ) {
            val town = Nodes.towns.get(args[i])
            if ( town == null || town.nation != nation ) {
                Message.error(sender, "Cidade inválida \"${args[i]}\": não pertence à nação")
                return
            }
            towns.add(town)
        }

        // remove towns
        for ( town in towns ) {
            Nodes.removeTownFromNation(nation, town)
            Message.print(sender, "Cidade removida \"${town.name}\" da nação \"${nation.name}\"")
        }
    }

    /**
     * @command /nodesadmin nation capital [nation] [town]
     * Make input town the new capital of nation. Town must already
     * be part of the nation.
     */
    private fun setNationCapital(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            Message.error(sender, "Usa: /nodesadmin nation capital [nation] [town]")
            return
        }

        val nationName = args[2]
        val nation = Nodes.nations.get(nationName)
        if ( nation === null ) {
            Message.error(sender, "A nação \"${nationName}\" não existe")
            return
        }

        val townName = args[3]
        val town = Nodes.getTownFromName(townName)
        if ( town === null ) {
            Message.error(sender, "A cidade \"${townName}\" não existe")
            return
        }
        if ( town.nation !== nation ) {
            Message.error(sender, "A cidade não pertence a esta nação")
            return
        }
        if ( town === nation.capital ) {
            Message.error(sender, "A cidade já é a capital do país")
            return
        }

        Nodes.setNationCapital(nation, town)
        
        // broadcast message
        Message.print(sender, "${town.name} é agora a capital de ${nation.name}")
    }

    // =============================================================
    // Diplomacy commands
    // force add/remove war, peace, ally
    // =============================================================

    /**
     * @command /nodesadmin enemy [name1] [name2]
     * Sets enemy status between [name1] and [name2]
     * (either town or nation names)
     */
    private fun setEnemy(sender: CommandSender, args: Array<String>) {
        if ( args.size < 3 ) {
            Message.error(sender, "Usa: /nodesadmin enemy [name1] [name2]")
            return
        }

        val name1 = args[1]
        val name2 = args[2]
        
        // try getting nations first
        val nation1 = Nodes.nations.get(name1)
        val nation2 = Nodes.nations.get(name2)

        // if either null, get towns, else use nation capital
        val town1 = if ( nation1 !== null ) {
            nation1.capital
        } else {
            Nodes.towns.get(name1)
        }

        val town2 = if ( nation2 !== null ) {
            nation2.capital
        } else {
            Nodes.towns.get(name2)
        }

        if ( town1 == null ) {
            Message.error(sender, "\"${name1}\" não existe")
            return
        }
        if ( town2 == null ) {
            Message.error(sender, "\"${name2}\" não existe")
            return
        }

        Nodes.addEnemy(town1, town2)

        Message.print(sender, "Defina guerra entre ${name1} e ${name2}")
    }

    /**
     * @command /nodesadmin peace [name1] [name2]
     * Removes enemy status between [name1] and [name2]
     * (either town or nation names)
     */
    private fun setPeace(sender: CommandSender, args: Array<String>) {
        if ( args.size < 3 ) {
            Message.error(sender, "Usa: /nodesadmin peace [name1] [name2]")
            return
        }

        val name1 = args[1]
        val name2 = args[2]
        
        // try getting nations first
        val nation1 = Nodes.nations.get(name1)
        val nation2 = Nodes.nations.get(name2)

        // if either null, get towns, else use nation capital
        val town1 = if ( nation1 !== null ) {
            nation1.capital
        } else {
            Nodes.towns.get(name1)
        }

        val town2 = if ( nation2 !== null ) {
            nation2.capital
        } else {
            Nodes.towns.get(name2)
        }

        if ( town1 == null ) {
            Message.error(sender, "\"${name1}\" não existe")
            return
        }
        if ( town2 == null ) {
            Message.error(sender, "\"${name2}\" não existe")
            return
        }

        Nodes.removeEnemy(town1, town2)

        Message.print(sender, "Estabeleça a paz entre ${name1} e ${name2}")
    }

    /**
     * @command /nodesadmin ally [name1] [name2]
     * Makes [name1] and [name2] allies (either town or nation names).
     */
    private fun setAlly(sender: CommandSender, args: Array<String>) {
        if ( args.size < 3 ) {
            Message.error(sender, "Usa: /nodesadmin ally [name1] [name2]")
            return
        }

        val name1 = args[1]
        val name2 = args[2]
        
        // try getting nations first
        val nation1 = Nodes.nations.get(name1)
        val nation2 = Nodes.nations.get(name2)

        // if either null, get towns, else use nation capital
        val town1 = if ( nation1 !== null ) {
            nation1.capital
        } else {
            Nodes.towns.get(name1)
        }

        val town2 = if ( nation2 !== null ) {
            nation2.capital
        } else {
            Nodes.towns.get(name2)
        }

        if ( town1 == null ) {
            Message.error(sender, "\"${name1}\" não existe")
            return
        }
        if ( town2 == null ) {
            Message.error(sender, "\"${name2}\" não existe")
            return
        }

        Nodes.addAlly(town1, town2)

        Message.print(sender, "Defina a aliança entre ${name1} e ${name2}")
    }

    /**
     * @command /nodesadmin allyremove [name1] [name2]
     * Removes alliance between [name1] and [name2] (either town or nation names).
     */
    private fun removeAlly(sender: CommandSender, args: Array<String>) {
        if ( args.size < 3 ) {
            Message.error(sender, "Usa: /nodesadmin ally [name1] [name2]")
            return
        }

        val name1 = args[1]
        val name2 = args[2]
        
        // try getting nations first
        val nation1 = Nodes.nations.get(name1)
        val nation2 = Nodes.nations.get(name2)

        // if either null, get towns, else use nation capital
        val town1 = if ( nation1 !== null ) {
            nation1.capital
        } else {
            Nodes.towns.get(name1)
        }

        val town2 = if ( nation2 !== null ) {
            nation2.capital
        } else {
            Nodes.towns.get(name2)
        }

        if ( town1 == null ) {
            Message.error(sender, "\"${name1}\" não existe")
            return
        }
        if ( town2 == null ) {
            Message.error(sender, "\"${name2}\" não existe")
            return
        }

        Nodes.removeAlly(town1, town2)

        Message.print(sender, "Removida qualquer aliança entre ${name1} e ${name2}")
    }

    /**
     * @command /nodesadmin truce [name1] [name2]
     * Sets a truce between [name1] and [name2] (either town or nation names).
     */
    private fun setTruce(sender: CommandSender, args: Array<String>) {
        if ( args.size < 3 ) {
            Message.error(sender, "Usa: /nodesadmin ally [name1] [name2]")
            return
        }

        val name1 = args[1]
        val name2 = args[2]
        
        // try getting nations first
        val nation1 = Nodes.nations.get(name1)
        val nation2 = Nodes.nations.get(name2)

        // if either null, get towns, else use nation capital
        val town1 = if ( nation1 !== null ) {
            nation1.capital
        } else {
            Nodes.towns.get(name1)
        }

        val town2 = if ( nation2 !== null ) {
            nation2.capital
        } else {
            Nodes.towns.get(name2)
        }

        if ( town1 == null ) {
            Message.error(sender, "\"${name1}\" não existe")
            return
        }
        if ( town2 == null ) {
            Message.error(sender, "\"${name2}\" não existe")
            return
        }

        Nodes.addTruce(town1, town2)

        Message.print(sender, "Set truce between ${name1} and ${name2}")
    }   

    /**
     * @command /nodesadmin truceremove [name1] [name2]
     * Removes any truce between [name1] and [name2] (either town or nation names).
     */
    private fun removeTruce(sender: CommandSender, args: Array<String>) {
        if ( args.size < 3 ) {
            Message.error(sender, "Usa: /nodesadmin ally [name1] [name2]")
            return
        }

        val name1 = args[1]
        val name2 = args[2]
        
        // try getting nations first
        val nation1 = Nodes.nations.get(name1)
        val nation2 = Nodes.nations.get(name2)

        // if either null, get towns, else use nation capital
        val town1 = if ( nation1 !== null ) {
            nation1.capital
        } else {
            Nodes.towns.get(name1)
        }

        val town2 = if ( nation2 !== null ) {
            nation2.capital
        } else {
            Nodes.towns.get(name2)
        }

        if ( town1 == null ) {
            Message.error(sender, "\"${name1}\" não existe")
            return
        }
        if ( town2 == null ) {
            Message.error(sender, "\"${name2}\" não existe")
            return
        }

        Nodes.removeTruce(town1, town2)

        Message.print(sender, "Removida qualquer trégua entre ${name1} e ${name2}")
    }

    // =============================================================
    // treaty manipulation commands
    // - add/remove terms from active peace treaties (mostly for debug)
    // - main form:
    //   /nda treaty [name1] [name2] [add/remove] [term] [side: 0 or 1] [args...]
    // 
    //   for term side, 0 == name1 and 1 == name2
    // =============================================================
    private fun manageTreaty(sender: CommandSender, args: Array<String>) {
        if ( args.size < 6 ) {
            Message.error(sender, "Usa: /nodesadmin treaty [name1] [name2] [add/remove] [term] [side] [args...]")
            return
        }

        val name1 = args[1]
        val name2 = args[2]
        
        // try getting nations first
        val nation1 = Nodes.nations.get(name1)
        val nation2 = Nodes.nations.get(name2)

        // if either null, get towns, else use nation capital
        val town1 = if ( nation1 !== null ) {
            nation1.capital
        } else {
            Nodes.towns.get(name1)
        }

        val town2 = if ( nation2 !== null ) {
            nation2.capital
        } else {
            Nodes.towns.get(name2)
        }

        if ( town1 == null ) {
            Message.error(sender, "\"${name1}\" não existe")
            return
        }
        if ( town2 == null ) {
            Message.error(sender, "\"${name2}\" não existe")
            return
        }

        // get treaty
        val treaty = Treaty.get(town1, town2)
        if ( treaty === null ) {
            Message.error(sender, "Não existe tratado entre ${town1.name} e ${town2.name}")
            return
        }

        // get town side the term belongs to
        var provider: Town? = null
        var receiver: Town? = null
        if ( args[5] == "0" ) {
            provider = town1
            receiver = town2
        } else if ( args[5] == "1" ) {
            provider = town2
            receiver = town1
        } else {
            Message.error(sender, "O lado do termo arg[5] deve ser \"0\" ou \"1\"")
            return
        }
        provider = provider as Town
        receiver = receiver as Town

        // get add/remove term
        if ( args[3] == "add" ) {
            // match term type
            when ( args[4] ) {
                "occupy" -> {
                    if ( args.size < 7 ) {
                        Message.error(sender, "Usa: /nodesadmin treaty [name1] [name2] [add/remove] occupy [side] [id]")
                        return
                    }
                    
                    // get territory
                    val territory = Nodes.getTerritoryFromId(TerritoryId(args[6].toInt()))
                    if ( territory === null ) {
                        Message.error(sender, "ID de território inválido")
                        return
                    }
                    
                    treaty.add(TreatyTermOccupation(provider, receiver, territory.id))

                    Message.print(sender, "Termo de ocupação adicionado ao tratado entre ${town1.name} e ${town2.name}")
                }
                "item" -> {
                    if ( args.size < 8 ) {
                        Message.error(sender, "Usa: /nodesadmin treaty [name1] [name2] [add/remove] item [side] [type] [count]")
                        return
                    }

                    val itemType = Material.matchMaterial(args[6])
                    if ( itemType == null ) {
                        return
                    }
                    val itemCount = args[7].toInt()

                    treaty.add(TreatyTermItems(provider, receiver, ItemStack(itemType, itemCount), null))

                    Message.print(sender, "Termo de item adicionado ao tratado entre ${town1.name} e ${town2.name}")
                }
            }
        }
        else if ( args[3] == "remove" ) {
            // TODO
        }
        else {
            Message.error(sender, "arg[3] deve ser \"adicionar\" ou \"remover\"")
        }
    }

    // =============================================================
    // World save/load commands:
    // - Force world save/load
    // TODO: - better print out
    //       - add backupWorld command to force backup
    //       - allow loading from backups folder?
    // =============================================================

    // force save the world
    private fun saveWorld(sender: CommandSender) {
        Message.print(sender, "[Nodes] Salvando world")
        Nodes.saveWorldAsync(false)
    }

    // force reload the world
    // TODO: add optional path name for world data to load?
    private fun loadWorld(sender: CommandSender) {
        Message.print(sender, "[Nodes] Carregando world")
        Nodes.loadWorld()
    }

    // =============================================================
    // Debug commands:
    // Commands to print fields from resident, town, nation objects
    // using reflection. Only intended for developer use.
    // =============================================================

    /**
     * @command /nodesadmin debug
     * Console command to debug runtime world object state.
     * General usage is /nodesadmin debug [type] [name/id] [field]
     * 
     * @subcommand /nodesadmin debug resource [name] [field]
     * 
     * @subcommand /nodesadmin debug chunk [x,z] [field]
     * To input coord, format is "x,z" with no spaces
     * 
     * @subcommand /nodesadmin debug territory [id] [field]
     * 
     * @subcommand /nodesadmin debug resident [name] [field]
     * 
     * @subcommand /nodesadmin debug town [name] [field]
     * 
     * @subcommand /nodesadmin debug nation [name] [field]
     */
    private fun debugger(sender: CommandSender, args: Array<String>) {
        if ( args.size < 4 ) {
            printDebuggerHelp(sender)
            return
        }

        // get object instance
        val instance: Any? = when ( args[1].lowercase() ) {
            "resource" -> Nodes.resourceNodes.get(args[2])
            "chunk" -> Nodes.territoryChunks.get(Coord.fromString(args[2]))
            "territory" -> Nodes.territories.get(TerritoryId(args[2].toInt()))
            "resident" -> Nodes.getResidentFromName(args[2])
            "town" -> Nodes.towns.get(args[2])
            "nation" -> Nodes.nations.get(args[2])
            else -> null
        }

        if ( instance == null ) {
            Message.error(sender, "Objeto inválido: ${args[2]}")
            return
        }

        val classType = instance.javaClass
        val fieldName = args[3]
        try {
            val classField = classType.getDeclaredField(fieldName)
            classField.setAccessible(true)
            println(classField.get(instance))
        } catch ( e: NoSuchFieldException ) {
            Message.error(sender, "Nenhum campo desse tipo: ${fieldName}")
        }
    }

    private fun printDebuggerHelp(sender: CommandSender) {
        Message.print(sender, "${ChatColor.BOLD}[Nodes] Debugger de tempo de execução:")
        Message.print(sender, "/nodesadmin debug resource${ChatColor.WHITE}: Obter dados do recurso nodes")
        Message.print(sender, "/nodesadmin debug chunk${ChatColor.WHITE}: Obter datos chunk")
        Message.print(sender, "/nodesadmin debug territory${ChatColor.WHITE}: Obter dados de território")
        Message.print(sender, "/nodesadmin debug resident${ChatColor.WHITE}: Obter dados de residentes")
        Message.print(sender, "/nodesadmin debug town${ChatColor.WHITE}: Obter dados da cidade")
        Message.print(sender, "/nodesadmin debug nation${ChatColor.WHITE}: Obter dados nacionais")
        Message.print(sender, "Usado para imprimir informações de depuração no console do sistema a partir de campos de dados do objeto.")
        Message.print(sender, "O uso geral é \"/nodesadmin debug [tipo] [nome/id] [campo]\"")
    }

    // =============================================================
    /* test function for ore sampler, uncomment if needed
    private fun testOreSampler() {
        val ore1 = OreDeposit(Material.DIAMOND, 0.1, 1, 1)
        val ore2 = OreDeposit(Material.EMERALD, 0.1, 1, 1)
        val ore3 = OreDeposit(Material.GOLD_ORE, 0.3, 1, 1)
        val ore4 = OreDeposit(Material.IRON_ORE, 0.3, 1, 1)
        println(ore1)
        println(ore2)
        println(ore3)
        println(ore4)

        // create ore sampler from ores
        val arrOre: ArrayList<OreDeposit> = arrayListOf(ore1, ore2, ore3, ore4)
        val oreSampler = OreSampler(arrOre)

        // try sampling
        val COUNT = 10000

        println("Running sampleAll: ${COUNT} counts")
        val allDrops: EnumMap<Material, Int> = EnumMap<Material, Int>(Material::class.java)
        val timeSampleAll = measureTimeMillis {
            for ( i in 0 until COUNT ) {
                val drops = oreSampler.sampleAll(128)
                drops.forEach { itemStack ->
                    val mat = itemStack.getType()
                    val amount = itemStack.getAmount()
                    allDrops.get(mat)?.let { currentAmount ->
                        allDrops.put(mat, currentAmount + amount)
                    } ?: run {
                        allDrops.put(mat, amount)
                    }
                }
            }
        }
        println(allDrops)
        println("Time sampleAll: ${timeSampleAll}ms")

        println("================================")
        println("Test at different heights")
        val ore_y_1 = OreDeposit(Material.DIAMOND, 0.6, 1, 1, 0, 255)
        val ore_y_2 = OreDeposit(Material.EMERALD, 0.6, 1, 1, 50, 100)
        val ore_y_3 = OreDeposit(Material.GOLD_ORE, 0.6, 1, 1, 51, 51)
        val ore_y_4 = OreDeposit(Material.IRON_ORE, 0.6, 1, 1, 70, 255)
        println(ore_y_1)
        println(ore_y_2)
        println(ore_y_3)
        println(ore_y_4)

        // create ore sampler from ores
        val arrOre2: ArrayList<OreDeposit> = arrayListOf(ore_y_1, ore_y_2, ore_y_3, ore_y_4)
        val oreSamplerHeight = OreSampler(arrOre2)
        
        // test samples at different y levels
        val yToTest = arrayOf(25, 50, 51, 69, 80, 150)
        yToTest.forEach { y -> 
            println("SAMPLING AT y=${y}")
            val currentDrops: EnumMap<Material, Int> = EnumMap<Material, Int>(Material::class.java)
            val timeSample = measureTimeMillis {
                for ( i in 0 until COUNT ) {
                    val drops = oreSamplerHeight.sample(y)
                    drops.forEach { itemStack ->
                        val mat = itemStack.getType()
                        val amount = itemStack.getAmount()
                        currentDrops.get(mat)?.let { currentAmount ->
                            currentDrops.put(mat, currentAmount + amount)
                        } ?: run {
                            currentDrops.put(mat, amount)
                        }
                    }
                }
            }
            println(currentDrops)
            println("Time sampleAll: ${timeSample}ms")
        }
    }
    */
}
