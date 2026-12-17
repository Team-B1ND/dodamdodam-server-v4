package com.b1nd.dodamdodam.oauth.support

import org.springframework.stereotype.Component
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

@Component
class JwtProvider {

    private val secureRandom = SecureRandom()

    fun createAccessToken(): String {
        val bytes = ByteArray(ACCESS_TOKEN_BYTES)
        secureRandom.nextBytes(bytes)
        return ACCESS_TOKEN_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun createRefreshToken(): String = "drt_${UUID.randomUUID().toString().replace("-", "")}"

    companion object {
        const val ACCESS_TOKEN_PREFIX = "doa_"
        private const val ACCESS_TOKEN_BYTES = 32
    }
}
