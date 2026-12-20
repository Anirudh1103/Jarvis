package com.jarvis.assistant.cloud

import com.jarvis.assistant.security.CloudProviderKind

/**
 * Lightweight, dependency-free SSE payload parser supporting both Gemini
 * (`streamGenerateContent?alt=sse`) and OpenAI-compatible (`/v1/chat/completions`) streams.
 * Pure Kotlin so it runs identically on Android and JVM unit tests.
 */
object SseEventParser {
    private val GEMINI_TEXT_REGEX = Regex(""""text"\s*:\s*"((?:\\.|[^"\\])*)"""")
    private val OPENAI_CONTENT_REGEX = Regex(""""content"\s*:\s*"((?:\\.|[^"\\])*)"""")
    private val DELTA_BLOCK_REGEX = Regex(""""delta"\s*:\s*\{([^}]*)\}""")

    fun parseDataLine(provider: CloudProviderKind, rawLine: String): String? {
        val line = rawLine.trim()
        if (!line.startsWith("data:")) return null
        val payload = line.removePrefix("data:").trim()
        if (payload.isEmpty() || payload == "[DONE]") return null

        val rawEscaped = when (provider) {
            CloudProviderKind.GEMINI -> GEMINI_TEXT_REGEX.find(payload)?.groupValues?.getOrNull(1)
            CloudProviderKind.OPENAI_COMPATIBLE -> {
                val deltaScope = DELTA_BLOCK_REGEX.find(payload)?.groupValues?.getOrNull(1) ?: payload
                OPENAI_CONTENT_REGEX.find(deltaScope)?.groupValues?.getOrNull(1)
            }
        } ?: return null

        return unescapeJsonString(rawEscaped).takeIf { it.isNotEmpty() }
    }

    internal fun unescapeJsonString(input: String): String {
        val out = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (c == '\\' && i + 1 < input.length) {
                when (val next = input[i + 1]) {
                    'n' -> out.append('\n')
                    'r' -> out.append('\r')
                    't' -> out.append('\t')
                    '"' -> out.append('"')
                    '\\' -> out.append('\\')
                    '/' -> out.append('/')
                    'u' -> {
                        if (i + 5 < input.length) {
                            val hex = input.substring(i + 2, i + 6)
                            val code = hex.toIntOrNull(16)
                            if (code != null) {
                                out.append(code.toChar())
                                i += 4
                            }
                        }
                    }

                    else -> out.append(next)
                }
                i += 2
            } else {
                out.append(c)
                i += 1
            }
        }
        return out.toString()
    }

    fun escapeJsonString(input: String): String {
        val out = StringBuilder(input.length + 8)
        for (c in input) {
            when (c) {
                '\\' -> out.append("\\\\")
                '"' -> out.append("\\\"")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> out.append(c)
            }
        }
        return out.toString()
    }
}
