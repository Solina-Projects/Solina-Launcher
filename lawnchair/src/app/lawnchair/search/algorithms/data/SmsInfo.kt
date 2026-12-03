package app.lawnchair.search.algorithms.data

data class SmsInfo(
    val threadId: Long,
    val address: String,
    val senderName: String?,
    val snippet: String,
    val date: Long,
)
