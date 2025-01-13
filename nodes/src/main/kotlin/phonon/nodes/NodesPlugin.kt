/*
 * Implement bukkit plugin interface
 */

package phonon.nodes

import org.bukkit.command.TabCompleter
import org.bukkit.plugin.java.JavaPlugin
import phonon.nodes.commands.*
import phonon.nodes.listeners.*
import phonon.nodes.objects.Nametag
import phonon.nodes.tasks.*
import phonon.nodes.utils.loadLongFromFile
import java.io.File
import me.clip.placeholderapi.PlaceholderAPI
import me.clip.placeholderapi.expansion.PlaceholderExpansion
import org.phonon.nodes.NodesPlaceholderAPIExtension

public class NodesPlugin : JavaPlugin() {
    
    override fun onEnable() {

        server.pluginManager.registerEvents(PlayerJoinListener(), this)
        
        // measure load time
        val timeStart = System.currentTimeMillis()

        val logger = this.getLogger()
        val pluginManager = this.getServer().getPluginManager()

        // initialize nodes
        Nodes.initialize(this)

        // ===================================
        // save hooks to external plugins
        // ===================================
        // dynmap hook, just flag that dynmap exists
        val dynmap = pluginManager.getPlugin("dynmap")
        if ( dynmap !== null ) {
            Nodes.hookDynmap()
            logger.info("Usando Dynmap v${dynmap.getDescription().getVersion()}")
        }

        // protocol lib, may be needed?
        val protocolLib = pluginManager.getPlugin("ProtocolLib")
        if ( protocolLib !== null && Config.useNametags ) {
            Nodes.hookProtocolLib()
            logger.info("Usando ProtocolLib v${protocolLib.getDescription().getVersion()}")
        }

        // ===================================
        // load config
        // ===================================
        Nodes.reloadConfig()

        Nodes.war.initialize(Config.flagMaterials)

        // try load world
        val pluginPath = Config.pathPlugin
        logger.info("Carregando mundo: ${pluginPath}")
        try {
            if ( Nodes.loadWorld() == true ) { // successful load
                // print number of resource nodes and territories loaded
                logger.info("- Resource Nodes: ${Nodes.getResourceNodeCount()}")
                logger.info("- Territories: ${Nodes.getTerritoryCount()}")
                logger.info("- Residents: ${Nodes.getResidentCount()}")
                logger.info("- Towns: ${Nodes.getTownCount()}")
                logger.info("- Nations: ${Nodes.getNationCount()}")
            } else {
                logger.severe("Erro ao carregar o mundo: arquivo de mundo inválido em ${pluginPath}/${Config.pathWorld}")
                if ( Config.disableWorldWhenLoadFails ) {
                    logger.severe("Desabilitando interações mundiais devido a erro de carregamento mundial")
                    pluginManager.registerEvents(DisabledWorldListener(), this)
                    return
                }
            }
        } catch (err: Exception) {
            err.printStackTrace()
            logger.severe("Erro ao carregar o mundo: ${err}")
            if ( Config.disableWorldWhenLoadFails ) {
                logger.severe("Desabilitando interações mundiais devido a erro de carregamento mundial")
                pluginManager.registerEvents(DisabledWorldListener(), this)
                return
            }
        }

        // register listeners
        pluginManager.registerEvents(NodesBlockGrowListener(), this)
        pluginManager.registerEvents(NodesChatListener(), this)
        pluginManager.registerEvents(NodesChestProtectionListener(), this)
        pluginManager.registerEvents(NodesChestProtectionDestroyListener(), this)
        pluginManager.registerEvents(NodesDiplomacyAllianceListener(), this)
        pluginManager.registerEvents(NodesDiplomacyTruceExpiredListener(), this)
        pluginManager.registerEvents(NodesEntityBreedListener(), this)
        pluginManager.registerEvents(NodesGuiListener(), this)
        pluginManager.registerEvents(NodesIncomeInventoryListener(), this)
        pluginManager.registerEvents(NodesWorldListener(), this)
        pluginManager.registerEvents(NodesPlayerAFKKickListener(), this)
        pluginManager.registerEvents(NodesPlayerJoinQuitListener(), this)
        pluginManager.registerEvents(NodesPlayerMoveListener(), this)
        pluginManager.registerEvents(NodesSheepShearListener(), this)
        pluginManager.registerEvents(NodesNametagListener(), this)

        if (server.pluginManager.getPlugin("PlaceholderAPI") != null) {
            NodesPlaceholderAPIExtension(this).register()
        }

        // register commands
        this.getCommand("town")?.setExecutor(TownCommand())
        this.getCommand("nation")?.setExecutor(NationCommand())
        this.getCommand("nodes")?.setExecutor(NodesCommand())
        this.getCommand("nodesadmin")?.setExecutor(NodesAdminCommand())
        this.getCommand("ally")?.setExecutor(AllyCommand())
        this.getCommand("unally")?.setExecutor(UnallyCommand())
        this.getCommand("war")?.setExecutor(WarCommand())
        this.getCommand("peace")?.setExecutor(PeaceCommand())
        this.getCommand("truce")?.setExecutor(TruceCommand())
        this.getCommand("globalchat")?.setExecutor(GlobalChatCommand())
        this.getCommand("townchat")?.setExecutor(TownChatCommand())
        this.getCommand("nationchat")?.setExecutor(NationChatCommand())
        this.getCommand("allychat")?.setExecutor(AllyChatCommand())
        this.getCommand("player")?.setExecutor(PlayerCommand())
        this.getCommand("territory")?.setExecutor(TerritoryCommand())
        
        // override command aliases tab complete if they exist
        this.getCommand("t")?.setTabCompleter(this.getCommand("town")?.getExecutor() as TabCompleter)
        this.getCommand("n")?.setTabCompleter(this.getCommand("nation")?.getExecutor() as TabCompleter)
        this.getCommand("nd")?.setTabCompleter(this.getCommand("nodes")?.getExecutor() as TabCompleter)
        this.getCommand("nda")?.setTabCompleter(this.getCommand("nodesadmin")?.getExecutor() as TabCompleter)
        this.getCommand("gc")?.setTabCompleter(this.getCommand("globalchat")?.getExecutor() as TabCompleter)
        this.getCommand("p")?.setTabCompleter(this.getCommand("player")?.getExecutor() as TabCompleter)
        
        // load current income tick
        val currTime = System.currentTimeMillis()
        Nodes.lastBackupTime = loadLongFromFile(Config.pathLastBackupTime) ?: currTime
        Nodes.lastIncomeTime = loadLongFromFile(Config.pathLastIncomeTime) ?: currTime

        // run background schedulers/tasks
        CopyClaimsConfigToDynmap.run(this)
        Nodes.reloadManagers()

        // initialize all players online
        Nodes.initializeOnlinePlayers()

        // set final initialized flag
        Nodes.initialized = true
        Nodes.enabled = true

        // print load time
        val timeEnd = System.currentTimeMillis()
        val timeLoad = timeEnd - timeStart
        logger.info("Ativado em ${timeLoad}ms")

        NodesPlaceholderAPIExtension(this).register()

        // print success message
        logger.info("agora isso é épico")

        // INDIRETAS
        logger.info("Façam seus servers nodes genéricos, copiem o Crusalis, copiem o Limbo, e se disserem que é cópia, digam que o MaMatheus07 copiou um servidor que acha que é dono do plugin!")
    }

    override fun onDisable() {
        logger.info("wtf eu odeio xeth agora")

        Nodes.enabled = false

        // world cleanup
        Nodes.cleanup()
        
        // final save of world
        // -> only save when world was properly initialized,
        //    to avoid saving junk empty data when plugin fails load
        if ( Nodes.initialized ) {
            Nodes.saveWorldSync()
        }
    }
}
