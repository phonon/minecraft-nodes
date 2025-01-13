package phonon.nodes

import org.bukkit.Bukkit
import org.bukkit.ChatColor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import net.md_5.bungee.api.ChatMessageType
import net.md_5.bungee.api.chat.TextComponent

public object Message {

    public val PREFIX = "[Nodes]"
    public val COL_MSG = ChatColor.AQUA
    public val COL_ERROR = ChatColor.RED

    // print generic message to chat
    public fun print(sender: Any?, s: String) {
        if (sender === null) {
            System.out.println("${PREFIX} Mensagem chamada com remetente nulo: ${s}")
            return
        }

        val msg = "${COL_MSG}${s}"
        if (sender is Player) {
            sender.sendMessage(msg)
        } else if (sender is CommandSender) {
            sender.sendMessage(msg)
        }
    }

    // print error message to chat
    public fun error(sender: Any?, s: String) {
        if (sender === null) {
            System.out.println("${PREFIX} Mensagem chamada com remetente nulo: ${s}")
            return
        }

        val msg = "${COL_ERROR}${s}"
        if (sender is Player) {
            sender.sendMessage(msg)
        } else if (sender is CommandSender) {
            sender.sendMessage(msg)
        }
    }

    // wrapper around Bukkit.broadcast to send
    // messages to all players
    public fun broadcast(s: String) {
        val msg = "${COL_MSG}${s}"
        Bukkit.broadcastMessage(msg)
    }

    // print text to the player action bar
    public fun announcement(player: Player, s: String) {
        player.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent(s))
    }

    // Envia mensagem para o jogador OP quando ele entra no servidor
    public fun sendLoginMessageToOp(player: Player) {
        if (player.isOp) {
            val msg = "${PREFIX} ${ChatColor.YELLOW}Cuidado!!! Você pode ser chamado de Plagiador. kkkkk É UMA PIADA, SÓ PODE KKKKK "
            // Enviar para o jogador OP que entrou
            player.sendMessage(msg)
        }
    }
}
