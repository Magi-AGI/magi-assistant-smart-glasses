package com.magi.core.protocol

import org.json.JSONArray
import org.json.JSONObject

/** Parses inbound JSON messages from the coordinator. */
object ProtocolParser {

    fun parse(json: String): ProtocolMessage? {
        return try {
            val obj = JSONObject(json)
            when (obj.getString("type")) {
                "hello.ok" -> parseHelloOk(obj)
                "session.screen" -> parseSessionScreen(obj)
                "session.list.result" -> parseSessionListResult(obj)
                "session.switched" -> parseSessionSwitched(obj)
                "error" -> parseError(obj)
                "input.accepted" -> parseInputAccepted(obj)
                "audio.stream.ready" -> ProtocolMessage.AudioStreamReady()
                "transcript" -> parseTranscript(obj)
                "audio.stream.closed" -> parseAudioStreamClosed(obj)
                "role.granted" -> parseRoleGranted(obj)
                "role.revoked" -> parseRoleRevoked(obj)
                "client.joined" -> parseClientJoined(obj)
                "client.left" -> parseClientLeft(obj)
                "signal.accepted" -> parseSignalAccepted(obj)
                "session.exited" -> parseSessionExited(obj)
                "session.screen.delta" -> parseSessionScreenDelta(obj)
                "session.restarted" -> parseSessionRestarted(obj)
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun parseHelloOk(obj: JSONObject): ProtocolMessage.HelloOk {
        val sessions = parseSessionArray(obj.getJSONArray("sessions"))
        val clients = if (obj.has("clients")) parseClientArray(obj.getJSONArray("clients")) else emptyList()
        return ProtocolMessage.HelloOk(
            sessions = sessions,
            activeSessionId = obj.getString("activeSessionId"),
            role = obj.optString("role", "operator"),
            clients = clients,
            roleVersion = obj.optInt("roleVersion", 0),
        )
    }

    private fun parseSessionScreen(obj: JSONObject): ProtocolMessage.SessionScreen {
        val linesArray = obj.getJSONArray("lines")
        val lines = mutableListOf<String>()
        for (i in 0 until linesArray.length()) {
            lines.add(linesArray.getString(i))
        }
        val cursor = obj.getJSONObject("cursor")
        val scrollback = obj.getJSONObject("scrollback")
        return ProtocolMessage.SessionScreen(
            sessionId = obj.getString("sessionId"),
            lines = lines,
            version = obj.getInt("version"),
            cursorRow = cursor.getInt("row"),
            cursorCol = cursor.getInt("col"),
            seq = obj.getInt("seq"),
            scrollbackTotalLines = scrollback.getInt("totalLines"),
            scrollbackViewportRow = scrollback.getInt("viewportRow"),
        )
    }

    private fun parseSessionListResult(obj: JSONObject): ProtocolMessage.SessionListResult {
        return ProtocolMessage.SessionListResult(
            sessions = parseSessionArray(obj.getJSONArray("sessions")),
        )
    }

    private fun parseSessionSwitched(obj: JSONObject): ProtocolMessage.SessionSwitched {
        return ProtocolMessage.SessionSwitched(
            sessionId = obj.getString("sessionId"),
        )
    }

    private fun parseError(obj: JSONObject): ProtocolMessage.Error {
        return ProtocolMessage.Error(
            code = obj.getString("code"),
            message = obj.getString("message"),
        )
    }

    private fun parseInputAccepted(obj: JSONObject): ProtocolMessage.InputAccepted {
        return ProtocolMessage.InputAccepted(
            sessionId = obj.getString("sessionId"),
            text = obj.getString("text"),
            source = obj.getString("source"),
        )
    }

    private fun parseTranscript(obj: JSONObject): ProtocolMessage.Transcript {
        return ProtocolMessage.Transcript(
            text = obj.getString("text"),
            confidence = obj.getDouble("confidence").toFloat(),
            isFinal = obj.getBoolean("isFinal"),
            seq = obj.getInt("seq"),
            classification = obj.getString("classification"),
        )
    }

    private fun parseAudioStreamClosed(obj: JSONObject): ProtocolMessage.AudioStreamClosed {
        return ProtocolMessage.AudioStreamClosed(
            reason = obj.getString("reason"),
        )
    }

    private fun parseRoleGranted(obj: JSONObject): ProtocolMessage.RoleGranted {
        return ProtocolMessage.RoleGranted(
            role = obj.getString("role"),
            roleVersion = obj.getInt("roleVersion"),
        )
    }

    private fun parseRoleRevoked(obj: JSONObject): ProtocolMessage.RoleRevoked {
        return ProtocolMessage.RoleRevoked(
            newRole = obj.getString("newRole"),
            reason = obj.getString("reason"),
            roleVersion = obj.getInt("roleVersion"),
        )
    }

    private fun parseClientJoined(obj: JSONObject): ProtocolMessage.ClientJoined {
        return ProtocolMessage.ClientJoined(
            clientId = obj.getString("clientId"),
            deviceType = obj.getString("deviceType"),
            role = obj.getString("role"),
        )
    }

    private fun parseClientLeft(obj: JSONObject): ProtocolMessage.ClientLeft {
        return ProtocolMessage.ClientLeft(
            clientId = obj.getString("clientId"),
        )
    }

    private fun parseSignalAccepted(obj: JSONObject): ProtocolMessage.SignalAccepted {
        return ProtocolMessage.SignalAccepted(
            sessionId = obj.getString("sessionId"),
            signal = obj.getString("signal"),
        )
    }

    private fun parseSessionExited(obj: JSONObject): ProtocolMessage.SessionExited {
        return ProtocolMessage.SessionExited(
            sessionId = obj.getString("sessionId"),
            exitCode = obj.getInt("exitCode"),
        )
    }

    private fun parseSessionScreenDelta(obj: JSONObject): ProtocolMessage.SessionScreenDelta {
        val changedObj = obj.getJSONObject("changedLines")
        val changedLines = mutableMapOf<Int, String>()
        val keys = changedObj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            changedLines[key.toInt()] = changedObj.getString(key)
        }
        return ProtocolMessage.SessionScreenDelta(
            sessionId = obj.getString("sessionId"),
            changedLines = changedLines,
            cursorRow = obj.getInt("cursorRow"),
            cursorCol = obj.getInt("cursorCol"),
            totalLines = obj.getInt("totalLines"),
            baseSeq = obj.getInt("baseSeq"),
            seq = obj.getInt("seq"),
            version = obj.getInt("version"),
        )
    }

    private fun parseSessionRestarted(obj: JSONObject): ProtocolMessage.SessionRestarted {
        return ProtocolMessage.SessionRestarted(
            sessionId = obj.getString("sessionId"),
        )
    }

    private fun parseClientArray(arr: JSONArray): List<ClientInfo> {
        val list = mutableListOf<ClientInfo>()
        for (i in 0 until arr.length()) {
            val c = arr.getJSONObject(i)
            list.add(
                ClientInfo(
                    id = c.getString("id"),
                    deviceType = c.getString("deviceType"),
                    role = c.getString("role"),
                )
            )
        }
        return list
    }

    private fun parseSessionArray(arr: JSONArray): List<SessionInfo> {
        val list = mutableListOf<SessionInfo>()
        for (i in 0 until arr.length()) {
            val s = arr.getJSONObject(i)
            list.add(
                SessionInfo(
                    id = s.getString("id"),
                    name = s.getString("name"),
                    state = s.getString("state"),
                )
            )
        }
        return list
    }
}
