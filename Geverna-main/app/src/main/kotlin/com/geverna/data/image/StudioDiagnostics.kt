package com.geverna.data.image

internal object StudioDiagnostics {
    fun message(status: Int, provider: String, retryAfter: String?): String {
        val reason = when (status) {
            400 -> "Invalid generation parameters or unsupported model request."
            401 -> "Authentication rejected. Check credentials."
            403 -> "Access denied. Check model access and permissions."
            404 -> "Model or endpoint unavailable."
            429 -> "Rate limit or quota exceeded. Check project usage, model quota and billing."
            500 -> "Provider internal error."
            503 -> "Provider temporarily unavailable."
            else -> "Provider rejected the image request."
        }
        val delay = retryAfter?.trim()?.toLongOrNull()?.takeIf { it in 0..604800 }
        val hint = if (status == 429 && provider == "Google") " Check Gemini API rate limits in AI Studio." else ""
        return "$provider: HTTP $status. $reason$hint" +
            (delay?.let { " Provider suggests waiting $it seconds." } ?: "") + " No automatic retry."
    }
}
