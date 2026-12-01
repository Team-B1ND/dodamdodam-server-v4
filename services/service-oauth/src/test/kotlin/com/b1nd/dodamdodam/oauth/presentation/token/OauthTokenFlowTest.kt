package com.b1nd.dodamdodam.oauth.presentation.token

import com.b1nd.dodamdodam.oauth.application.usecase.OauthTokenUseCase
import com.b1nd.dodamdodam.oauth.domain.client.entity.OauthClient
import com.b1nd.dodamdodam.oauth.domain.client.repository.OauthClientRepository
import com.b1nd.dodamdodam.oauth.domain.client.service.OauthClientService
import com.b1nd.dodamdodam.oauth.domain.token.entity.OauthAuthorizationCode
import com.b1nd.dodamdodam.oauth.domain.token.entity.OauthToken
import com.b1nd.dodamdodam.oauth.domain.token.repository.OauthAuthorizationCodeRepository
import com.b1nd.dodamdodam.oauth.domain.token.repository.OauthTokenRepository
import com.b1nd.dodamdodam.oauth.domain.token.service.OauthTokenService
import com.b1nd.dodamdodam.oauth.infrastructure.exception.OauthExceptionHandler
import com.b1nd.dodamdodam.oauth.infrastructure.security.properties.OauthProperties
import com.b1nd.dodamdodam.oauth.presentation.internal.InternalTokenController
import com.b1nd.dodamdodam.oauth.support.AuthTokenClient
import com.b1nd.dodamdodam.oauth.support.AuthTokenResult
import com.b1nd.dodamdodam.oauth.support.JwtProvider
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.web.reactive.config.EnableWebFlux
import org.springframework.web.reactive.function.BodyInserters
import java.time.LocalDateTime
import java.util.Base64
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import java.util.function.Supplier

class OauthTokenFlowTest {

    private val passwordEncoder = BCryptPasswordEncoder(4)
    private val objectMapper = jacksonObjectMapper()
    private val userPublicId = UUID.randomUUID()

    private val tokenRepository = FakeTokenRepository()
    private val codeRepository = FakeCodeRepository()
    private val clientRepository = FakeClientRepository(
        OauthClient(
            id = 1,
            clientId = CLIENT_ID,
            clientSecret = passwordEncoder.encode(CLIENT_SECRET),
            ownerPublicId = UUID.randomUUID(),
            clientName = "테스트 앱",
            redirectUris = REDIRECT_URI,
            scopes = "profile:read nightstudy:read",
        )
    )

    private fun client(accessTokenExpirySeconds: Long = 3600): WebTestClient {
        val tokenService = OauthTokenService(tokenRepository, codeRepository)
        val clientService = OauthClientService(clientRepository)
        val useCase = OauthTokenUseCase(
            tokenService = tokenService,
            clientService = clientService,
            jwtProvider = JwtProvider(),
            authTokenClient = FakeAuthTokenClient(),
            properties = OauthProperties(
                issuer = "test-issuer",
                accessTokenExpirySeconds = accessTokenExpirySeconds,
                refreshTokenExpiryDays = 30,
                authorizationCodeExpiryMinutes = 10,
                rsaPrivateKey = "",
                rsaPublicKey = "",
            ),
            passwordEncoder = passwordEncoder,
        )
        val context = AnnotationConfigApplicationContext().apply {
            register(WebFluxTestConfig::class.java)
            registerBean(TokenController::class.java, Supplier { TokenController(useCase, clientService, passwordEncoder) })
            registerBean(InternalTokenController::class.java, Supplier { InternalTokenController(useCase) })
            registerBean(OauthExceptionHandler::class.java, Supplier { OauthExceptionHandler(objectMapper) })
            refresh()
        }
        return WebTestClient.bindToApplicationContext(context).build()
    }

    private fun seedCode(code: String = "code-1") = runBlocking {
        codeRepository.save(
            OauthAuthorizationCode(
                code = code,
                clientId = CLIENT_ID,
                userPublicId = userPublicId,
                redirectUri = REDIRECT_URI,
                scopes = "profile:read",
                expiresAt = LocalDateTime.now().plusMinutes(5),
            )
        )
    }

    private fun WebTestClient.exchangeCode(code: String = "code-1", secret: String = CLIENT_SECRET): WebTestClient.ResponseSpec =
        post().uri("/token")
            .body(
                BodyInserters.fromFormData("grant_type", "authorization_code")
                    .with("code", code)
                    .with("redirect_uri", REDIRECT_URI)
                    .with("client_id", CLIENT_ID)
                    .with("client_secret", secret)
            )
            .exchange()

    private fun WebTestClient.issueTokens(): Map<String, Any> {
        seedCode()
        return exchangeCode().expectStatus().isOk
            .expectBody(Map::class.java).returnResult().responseBody!!
            .mapKeys { it.key.toString() }
            .mapValues { it.value as Any }
    }

    private fun WebTestClient.introspectInternal(token: String): WebTestClient.BodyContentSpec =
        post().uri("/internal/tokens/introspect")
            .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            .exchange()
            .expectStatus().isOk
            .expectBody()

    private fun WebTestClient.introspectPublic(token: String): WebTestClient.BodyContentSpec =
        post().uri("/token/introspect")
            .header(HttpHeaders.AUTHORIZATION, "Basic " + Base64.getEncoder().encodeToString("$CLIENT_ID:$CLIENT_SECRET".toByteArray()))
            .body(BodyInserters.fromFormData("token", token))
            .exchange()
            .expectStatus().isOk
            .expectBody()

    @Test
    fun `인가 코드로 토큰을 교환하면 내용 없는 불투명 access token을 발급한다`() {
        val webClient = client()
        seedCode()

        val body = webClient.exchangeCode()
            .expectStatus().isOk
            .expectBody()
            .jsonPath("$.token_type").isEqualTo("Bearer")
            .jsonPath("$.scope").isEqualTo("profile:read")
            .jsonPath("$.refresh_token").isNotEmpty
            .jsonPath("$.expires_in").isEqualTo(3600)
            .returnResult().responseBody!!.toString(Charsets.UTF_8)

        val accessToken = objectMapper.readTree(body)["access_token"].asText()
        assertTrue(accessToken.startsWith("doa_"), accessToken)
        assertFalse(accessToken.contains("."), "JWT 형식이면 안 된다: $accessToken")
        assertFalse(body.contains(INNER_TOKEN_PREFIX), "응답에 내부 토큰이 들어가면 안 된다")
    }

    @Test
    fun `발급한 access token을 내부 조회하면 사용자와 scope와 내부 토큰을 돌려준다`() {
        val webClient = client()
        val accessToken = webClient.issueTokens()["access_token"] as String

        webClient.introspectInternal(accessToken)
            .jsonPath("$.active").isEqualTo(true)
            .jsonPath("$.userPublicId").isEqualTo(userPublicId.toString())
            .jsonPath("$.clientId").isEqualTo(CLIENT_ID)
            .jsonPath("$.scopes[0]").isEqualTo("profile:read")
            .jsonPath("$.innerToken").isEqualTo(INNER_TOKEN_PREFIX + userPublicId)
            .jsonPath("$.expiresAt").isNumber
    }

    @Test
    fun `모르는 토큰을 내부 조회하면 inactive이고 내부 토큰을 주지 않는다`() {
        client().introspectInternal("doa_unknown")
            .jsonPath("$.active").isEqualTo(false)
            .jsonPath("$.innerToken").doesNotExist()
            .jsonPath("$.userPublicId").doesNotExist()
    }

    @Test
    fun `내부 조회에 Bearer 형식이 아닌 Authorization을 보내면 inactive다`() {
        client().post().uri("/internal/tokens/introspect")
            .header(HttpHeaders.AUTHORIZATION, "Basic abc")
            .exchange()
            .expectStatus().isOk
            .expectBody()
            .jsonPath("$.active").isEqualTo(false)
            .jsonPath("$.innerToken").doesNotExist()
    }

    @Test
    fun `공개 introspect는 RFC 7662 형식으로 활성 토큰 정보를 돌려준다`() {
        val webClient = client()
        val accessToken = webClient.issueTokens()["access_token"] as String

        webClient.introspectPublic(accessToken)
            .jsonPath("$.active").isEqualTo(true)
            .jsonPath("$.sub").isEqualTo(userPublicId.toString())
            .jsonPath("$.client_id").isEqualTo(CLIENT_ID)
            .jsonPath("$.scope").isEqualTo("profile:read")
            .jsonPath("$.token_type").isEqualTo("Bearer")
            .jsonPath("$.exp").isNumber
            .jsonPath("$.innerToken").doesNotExist()
    }

    @Test
    fun `revoke한 access token은 내부 조회와 공개 introspect 모두 inactive다`() {
        val webClient = client()
        val accessToken = webClient.issueTokens()["access_token"] as String

        webClient.post().uri("/token/revoke")
            .body(BodyInserters.fromFormData("token", accessToken))
            .exchange()
            .expectStatus().isOk

        webClient.introspectInternal(accessToken).jsonPath("$.active").isEqualTo(false)
        webClient.introspectPublic(accessToken).jsonPath("$.active").isEqualTo(false)
    }

    @Test
    fun `refresh하면 새 access token은 활성이고 이전 access token은 inactive다`() {
        val webClient = client()
        val issued = webClient.issueTokens()
        val oldAccessToken = issued["access_token"] as String

        val refreshed = webClient.post().uri("/token")
            .body(
                BodyInserters.fromFormData("grant_type", "refresh_token")
                    .with("refresh_token", issued["refresh_token"] as String)
                    .with("client_id", CLIENT_ID)
                    .with("client_secret", CLIENT_SECRET)
            )
            .exchange()
            .expectStatus().isOk
            .expectBody(Map::class.java).returnResult().responseBody!!
        val newAccessToken = refreshed["access_token"] as String

        assertNotEquals(oldAccessToken, newAccessToken)
        assertTrue(newAccessToken.startsWith("doa_"))
        webClient.introspectInternal(newAccessToken).jsonPath("$.active").isEqualTo(true)
        webClient.introspectInternal(oldAccessToken).jsonPath("$.active").isEqualTo(false)
    }

    @Test
    fun `만료된 access token은 내부 조회에서 inactive다`() {
        val webClient = client(accessTokenExpirySeconds = -1)
        val accessToken = webClient.issueTokens()["access_token"] as String

        webClient.introspectInternal(accessToken).jsonPath("$.active").isEqualTo(false)
    }

    @Test
    fun `같은 인가 코드로 두 번 교환하면 두 번째는 invalid_grant로 거부한다`() {
        val webClient = client()
        webClient.issueTokens()

        webClient.exchangeCode()
            .expectStatus().isEqualTo(HttpStatus.BAD_REQUEST)
            .expectBody()
            .jsonPath("$.error").isEqualTo("invalid_grant")
    }

    @Test
    fun `클라이언트 시크릿이 틀리면 invalid_client로 거부하고 토큰을 발급하지 않는다`() {
        val webClient = client()
        seedCode()

        webClient.exchangeCode(secret = "wrong-secret")
            .expectStatus().isEqualTo(HttpStatus.UNAUTHORIZED)
            .expectBody()
            .jsonPath("$.error").isEqualTo("invalid_client")
            .jsonPath("$.access_token").doesNotExist()
    }

    @Configuration
    @EnableWebFlux
    class WebFluxTestConfig

    private class FakeAuthTokenClient : AuthTokenClient() {
        override suspend fun issueToken(userPublicId: UUID): AuthTokenResult =
            AuthTokenResult(accessToken = INNER_TOKEN_PREFIX + userPublicId, roles = emptyList())
    }

    private class FakeTokenRepository(
        delegate: OauthTokenRepository = mock(OauthTokenRepository::class.java),
    ) : OauthTokenRepository by delegate {
        private val sequence = AtomicLong()
        private val store = mutableMapOf<Long, OauthToken>()

        @Suppress("UNCHECKED_CAST")
        override suspend fun <S : OauthToken> save(entity: S): S {
            val saved = if (entity.id == null) {
                entity.copy(id = sequence.incrementAndGet(), createdAt = LocalDateTime.now())
            } else {
                entity
            }
            store[saved.id!!] = saved
            return saved as S
        }

        override suspend fun findByAccessTokenHash(accessTokenHash: String): OauthToken? =
            store.values.firstOrNull { it.accessTokenHash == accessTokenHash }

        override suspend fun findByRefreshTokenHash(refreshTokenHash: String): OauthToken? =
            store.values.firstOrNull { it.refreshTokenHash == refreshTokenHash }
    }

    private class FakeCodeRepository(
        delegate: OauthAuthorizationCodeRepository = mock(OauthAuthorizationCodeRepository::class.java),
    ) : OauthAuthorizationCodeRepository by delegate {
        private val sequence = AtomicLong()
        private val store = mutableMapOf<Long, OauthAuthorizationCode>()

        @Suppress("UNCHECKED_CAST")
        override suspend fun <S : OauthAuthorizationCode> save(entity: S): S {
            val saved = if (entity.id == null) entity.copy(id = sequence.incrementAndGet()) else entity
            store[saved.id!!] = saved
            return saved as S
        }

        override suspend fun findByCode(code: String): OauthAuthorizationCode? =
            store.values.firstOrNull { it.code == code }
    }

    private class FakeClientRepository(
        private val client: OauthClient,
        delegate: OauthClientRepository = mock(OauthClientRepository::class.java),
    ) : OauthClientRepository by delegate {
        override suspend fun findByClientId(clientId: String): OauthClient? =
            client.takeIf { it.clientId == clientId }

        override suspend fun findByClientIdAndIsActiveTrue(clientId: String): OauthClient? =
            client.takeIf { it.clientId == clientId && it.isActive }
    }

    companion object {
        private const val CLIENT_ID = "dodam_test"
        private const val CLIENT_SECRET = "dcs_test_secret"
        private const val REDIRECT_URI = "https://app.example.com/callback"
        private const val INNER_TOKEN_PREFIX = "INNER-"
    }
}
