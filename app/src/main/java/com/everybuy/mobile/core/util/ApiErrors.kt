package com.everybuy.mobile.core.util

import com.everybuy.mobile.data.BusinessPermissions
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import retrofit2.HttpException

private val errorJson = Json { ignoreUnknownKeys = true }

/**
 * Reads the human-readable message from a Nest/Zod error response without
 * exposing transport or response details to the UI. Malformed bodies and
 * absent messages return null so callers can use their own fallback.
 */
fun HttpException.serverMessage(): String? = runCatching<String?> {
    val body = response()?.errorBody()?.string().orEmpty()
    if (body.isBlank()) {
        null
    } else {
        val payload = errorJson.parseToJsonElement(body) as? JsonObject ?: return@runCatching null
        when (val message = payload["message"]) {
            is JsonPrimitive -> message.contentOrNull?.takeIf { it.isNotBlank() }
            is JsonArray -> message.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .takeIf { it.isNotBlank() }
            else -> null
        }
    }
}.getOrNull()

const val SOLE_OWNER_DELETE_GUIDANCE: String =
    "You can’t delete your account while you’re the only owner of an active business. " +
        "Add another owner or transfer ownership first, then try again."

const val OWNER_LIMIT_GUIDANCE: String =
    "A business can have at most 2 owners, and a person can own at most 2 businesses. " +
        "Transfer ownership or choose a different admin."

const val SELF_TRANSFER_GUIDANCE: String = "Choose another team member to take ownership."

fun accountDeletionError(status: Int, serverMessage: String?): String = when (status) {
    401 -> "Your session has expired. Sign in again."
    403, 409 -> {
        val message = serverMessage.orEmpty()
        if (message.contains("ownership", ignoreCase = true) ||
            message.contains("only owner", ignoreCase = true) ||
            message.contains("sole owner", ignoreCase = true) ||
            message.contains("owner", ignoreCase = true)
        ) SOLE_OWNER_DELETE_GUIDANCE
        else message.takeIf { it.isNotBlank() } ?: SOLE_OWNER_DELETE_GUIDANCE
    }
    else -> serverMessage?.takeIf { it.isNotBlank() } ?: "Your account could not be deleted. Try again."
}

fun ownerPromotionError(status: Int, serverMessage: String?): String = when (status) {
    401 -> "Your session has expired. Sign in again."
    403 -> "Only a business owner can promote another owner."
    404 -> "This team member is no longer in the business. Refresh the team."
    409 -> OWNER_LIMIT_GUIDANCE
    else -> serverMessage?.takeIf { it.isNotBlank() } ?: "The member could not be promoted. Try again."
}

fun ownershipTransferError(status: Int, serverMessage: String?, isSelf: Boolean = false): String = when {
    isSelf -> SELF_TRANSFER_GUIDANCE
    status == 401 -> "Your session has expired. Sign in again."
    status == 403 -> "Only a business owner can transfer ownership."
    status == 404 -> "This team member is no longer in the business. Refresh the team."
    status == 409 && serverMessage.orEmpty().contains("Owner limit", ignoreCase = true) -> OWNER_LIMIT_GUIDANCE
    status == 400 || status == 409 -> serverMessage?.takeIf { it.isNotBlank() } ?: SELF_TRANSFER_GUIDANCE
    else -> serverMessage?.takeIf { it.isNotBlank() } ?: "Ownership could not be transferred. Try again."
}

fun teamInviteError(status: Int, actorRole: String?, targetRole: String?, serverMessage: String?): String = when (status) {
    401 -> "Your session has expired. Sign in again."
    403 -> {
        if (!BusinessPermissions.canInviteRole(actorRole, targetRole)) {
            val label = BusinessPermissions.roleLabel(targetRole).lowercase()
            val article = if (label.firstOrNull() in listOf('a', 'e', 'i', 'o', 'u')) "an" else "a"
            "Your role can’t invite $article $label."
        } else serverMessage?.takeIf { it.isNotBlank() } ?: "You don’t have permission to invite this role."
    }
    409 -> serverMessage?.takeIf { it.isNotBlank() } ?: "A user or invitation already exists for that email."
    503 -> "Invitation emails are unavailable right now. Try again shortly."
    else -> serverMessage?.takeIf { it.isNotBlank() } ?: "The invitation could not be sent. Try again."
}

fun teamRoleChangeError(status: Int, serverMessage: String?): String = when (status) {
    401 -> "Your session has expired. Sign in again."
    403 -> serverMessage?.takeIf { it.isNotBlank() }
        ?: "Your role can’t change this member’s role."
    409 -> serverMessage?.takeIf { it.isNotBlank() } ?: "That role change is not allowed."
    else -> serverMessage?.takeIf { it.isNotBlank() } ?: "The role could not be changed. Try again."
}

fun teamRemoveMemberError(status: Int, serverMessage: String?): String = when (status) {
    401 -> "Your session has expired. Sign in again."
    403 -> serverMessage?.takeIf { it.isNotBlank() }
        ?: "This member can’t be removed by your role."
    else -> serverMessage?.takeIf { it.isNotBlank() } ?: "The member could not be removed. Try again."
}

fun businessArchiveError(status: Int, serverMessage: String?): String = when (status) {
    401 -> "Your session has expired. Sign in again."
    403 -> "Only a business owner can close this business."
    else -> serverMessage?.takeIf { it.isNotBlank() } ?: "The business could not be closed. Try again."
}
