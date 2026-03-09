package com.magi.core.protocol

/** Serializes outbound messages to JSON for the coordinator. */
object ProtocolSerializer {

    fun serialize(msg: ProtocolMessage): String {
        return when (msg) {
            is ProtocolMessage.ClientHello -> serializeClientHello(msg)
            is ProtocolMessage.SessionListRequest -> """{"type":"session.list"}"""
            is ProtocolMessage.SessionSwitch -> serializeSessionSwitch(msg)
            is ProtocolMessage.ClientGrid -> serializeClientGrid(msg)
            is ProtocolMessage.SessionInput -> serializeSessionInput(msg)
            is ProtocolMessage.SessionSignal -> serializeSessionSignal(msg)
            is ProtocolMessage.AudioStreamStart -> serializeAudioStreamStart(msg)
            is ProtocolMessage.AudioChunk -> serializeAudioChunk(msg)
            is ProtocolMessage.AudioStreamEnd -> """{"type":"audio.stream.end"}"""
            is ProtocolMessage.InputConfirm -> serializeInputConfirm(msg)
            is ProtocolMessage.RoleClaim -> serializeRoleClaim(msg)
            is ProtocolMessage.SessionRaw -> serializeSessionRaw(msg)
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
        sb.append(""","deviceType":${jsonString(msg.deviceType)}""")
        sb.append("}")
        return sb.toString()
    }

    private fun serializeSessionSwitch(msg: ProtocolMessage.SessionSwitch): String {
        return """{"type":"session.switch","sessionId":${jsonString(msg.sessionId)}}"""
    }

    private fun serializeClientGrid(msg: ProtocolMessage.ClientGrid): String {
        return """{"type":"client.grid","cols":${msg.cols},"rows":${msg.rows}}"""
    }

    private fun serializeSessionInput(msg: ProtocolMessage.SessionInput): String {
        return """{"type":"session.input","sessionId":${jsonString(msg.sessionId)},"text":${jsonString(msg.text)},"source":${jsonString(msg.source)}}"""
    }

    private fun serializeSessionSignal(msg: ProtocolMessage.SessionSignal): String {
        return """{"type":"session.signal","sessionId":${jsonString(msg.sessionId)},"signal":${jsonString(msg.signal)}}"""
    }

    private fun serializeAudioStreamStart(msg: ProtocolMessage.AudioStreamStart): String {
        return """{"type":"audio.stream.start","sessionId":${jsonString(msg.sessionId)},"sampleRate":${msg.sampleRate},"encoding":${jsonString(msg.encoding)}}"""
    }

    private fun serializeAudioChunk(msg: ProtocolMessage.AudioChunk): String {
        return """{"type":"audio.chunk","data":${jsonString(msg.data)},"seq":${msg.seq}}"""
    }

    private fun serializeInputConfirm(msg: ProtocolMessage.InputConfirm): String {
        return """{"type":"input.confirm","transcriptSeq":${msg.transcriptSeq},"action":${jsonString(msg.action)}}"""
    }

    private fun serializeRoleClaim(msg: ProtocolMessage.RoleClaim): String {
        return """{"type":"role.claim","force":${msg.force}}"""
    }

    private fun serializeSessionRaw(msg: ProtocolMessage.SessionRaw): String {
        return """{"type":"session.raw","sessionId":${jsonString(msg.sessionId)},"data":${jsonString(msg.data)}}"""
    }

    fun serializeResync(sessionId: String): String {
        return """{"type":"session.resync","sessionId":${jsonString(sessionId)}}"""
    }

    fun serializeSessionRestart(sessionId: String): String {
        return """{"type":"session.restart","sessionId":${jsonString(sessionId)}}"""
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
