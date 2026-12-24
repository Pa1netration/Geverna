package com.geverna.data.agent.tool

import io.modelcontextprotocol.kotlin.sdk.client.StreamableHttpError

internal class McpDiagnosticException(val stage: String, cause: Throwable) : Exception(stage, cause)

/** Only fixed labels and numeric status codes; never expose remote messages, URLs or credentials. */
internal fun safeMcpDiagnostic(error: Throwable): String {
    val chain = generateSequence(error) { it.cause }.take(16).toList()
    val stage = chain.filterIsInstance<McpDiagnosticException>().firstOrNull()?.stage ?: "Connection / discovery"
    val code = chain.filterIsInstance<StreamableHttpError>().firstOrNull()?.code
    val reason = when (code) {
        401 -> "Authentication rejected. Reconnect or check credentials."
        403 -> "Access forbidden. Check account permissions."
        404 -> "Endpoint not found. Check server URL."
        429 -> "Rate limit reached. Try again later."
        else -> when {
            chain.any { it is java.net.UnknownHostException } -> "DNS lookup failed."
            chain.any { it is javax.net.ssl.SSLException } -> "TLS connection failed."
            chain.any { it is java.net.SocketTimeoutException } -> "Network timed out."
            chain.any { it is McpOAuthException } -> "OAuth credentials or token exchange failed. Reconnect."
            else -> "Check server compatibility, network and credentials."
        }
    }
    return "Connection failed · $stage" + (code?.let { " · HTTP $it" } ?: "") + "\n$reason"
}
