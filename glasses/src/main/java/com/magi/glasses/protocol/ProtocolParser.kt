package com.magi.glasses.protocol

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
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun parseHelloOk(obj: JSONObject): ProtocolMessage.HelloOk {
        val sessions = parseSessionArray(obj.getJSONArray("sessions"))
        return ProtocolMessage.HelloOk(
            sessions = sessions,
            activeSessionId = obj.getString("activeSessionId"),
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
