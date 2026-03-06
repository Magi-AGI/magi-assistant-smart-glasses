package com.magi.glasses.protocol

/** Serializes outbound messages to JSON for the coordinator. */
object ProtocolSerializer {

    fun serialize(msg: ProtocolMessage): String {
        return when (msg) {
            is ProtocolMessage.ClientHello -> serializeClientHello(msg)
            is ProtocolMessage.SessionListRequest -> """{"type":"session.list"}"""
            is ProtocolMessage.SessionSwitch -> serializeSessionSwitch(msg)
            is ProtocolMessage.ClientGrid -> serializeClientGrid(msg)
            else -> throw IllegalArgumentException("Cannot serialize server message: ${msg::class.simpleName}")
        }
    }

    private fun serializeClientHello(msg: ProtocolMessage.ClientHello): String {
        val sb = StringBuilder()
        sb.append("""{"type":"client.hello","token":""")
        sb.append(jsonString(msg.token))
        sb.append(""","grid":{"cols":${msg.cols},"rows":${msg.rows}}""")
        if (msg.resumeFromSeq != null) {
            sb.append(""","resumeFromSeq":${msg.resumeFromSeq}""")
        }
        sb.append("}")
        return sb.toString()
    }

    private fun serializeSessionSwitch(msg: ProtocolMessage.SessionSwitch): String {
        return """{"type":"session.switch","sessionId":${jsonString(msg.sessionId)}}"""
    }

    private fun serializeClientGrid(msg: ProtocolMessage.ClientGrid): String {
        return """{"type":"client.grid","cols":${msg.cols},"rows":${msg.rows}}"""
    }

    private fun jsonString(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")
        return "\"$escaped\""
    }
}
