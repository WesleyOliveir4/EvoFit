package com.guaracode.evofit.presentation.mapper

class AuthErrorMapper {
    fun map(throwable: Throwable): String {
        val msg = throwable.message ?: ""
        return when {
            msg.contains("invalid-email", true) || msg.contains("wrong-password", true) || msg.contains("user-not-found", true) -> "Credenciais Invalidas."
            msg.contains("email-already-in-use", true) -> "Credenciais Invalidas."
            msg.contains("user-disabled", true) -> "Credenciais Invalidas."
            msg.contains("too-many-requests", true) -> "Muitas tentativas. Tente novamente mais tarde."
            msg.contains("weak-password", true) -> "A senha é muito fraca."
            else -> "Credenciais Invalidas."
        }
    }
}
