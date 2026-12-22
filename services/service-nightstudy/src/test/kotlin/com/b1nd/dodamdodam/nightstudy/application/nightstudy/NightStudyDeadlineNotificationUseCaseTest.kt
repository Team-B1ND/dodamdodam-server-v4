package com.b1nd.dodamdodam.nightstudy.application.nightstudy

import com.b1nd.dodamdodam.core.kafka.constants.KafkaTopics
import com.b1nd.dodamdodam.core.kafka.event.notification.NotificationSendEvent
import com.b1nd.dodamdodam.core.kafka.producer.KafkaMessageProducer
import com.b1nd.dodamdodam.grpc.user.GetUsersResponse
import com.b1nd.dodamdodam.grpc.user.UserResponse
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.entity.NightStudyBannedEntity
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.service.NightStudyBannedService
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.service.NightStudyService
import com.b1nd.dodamdodam.nightstudy.infrastructure.user.client.UserQueryClient
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockingDetails
import org.mockito.Mockito.verifyNoInteractions
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class NightStudyDeadlineNotificationUseCaseTest {
    private val nightStudyService = mock(NightStudyService::class.java)
    private val nightStudyBannedService = mock(NightStudyBannedService::class.java)
    private val userQueryClient = mock(UserQueryClient::class.java)
    private val kafkaMessageProducer = mock(KafkaMessageProducer::class.java)
    private val useCase = NightStudyDeadlineNotificationUseCase(
        nightStudyService,
        nightStudyBannedService,
        userQueryClient,
        kafkaMessageProducer,
    )
    private val today = LocalDate.now(ZoneId.of("Asia/Seoul"))

    @Test
    fun `신청하지 않은 재학 학생에게만 알림을 보낸다`() {
        val target = UUID.randomUUID()
        val applied = UUID.randomUUID()
        val banned = UUID.randomUUID()
        givenUsers(
            user(target),
            user(applied),
            user(banned),
            user(UUID.randomUUID(), role = "TEACHER"),
            user(UUID.randomUUID(), status = "DEACTIVATED"),
        )
        `when`(nightStudyService.getAppliedUserIds(today)).thenReturn(listOf(applied))
        `when`(nightStudyBannedService.getAll())
            .thenReturn(listOf(NightStudyBannedEntity(banned, "사유", today)))

        useCase.notifyNotAppliedStudents()

        val invocation = mockingDetails(kafkaMessageProducer).invocations.single()
        assertEquals(KafkaTopics.NOTIFICATION_SEND, invocation.arguments[0])
        val event = invocation.arguments[1] as NotificationSendEvent
        assertEquals(listOf(target.toString()), event.targetUserPublicIds)
    }

    @Test
    fun `대상 학생이 없으면 알림을 발행하지 않는다`() {
        val applied = UUID.randomUUID()
        givenUsers(user(applied))
        `when`(nightStudyService.getAppliedUserIds(today)).thenReturn(listOf(applied))

        useCase.notifyNotAppliedStudents()

        verifyNoInteractions(kafkaMessageProducer)
    }

    private fun givenUsers(vararg users: UserResponse) {
        val response = GetUsersResponse.newBuilder().addAllUsers(users.toList()).build()
        runBlocking { `when`(userQueryClient.getUsersByNameKeyword("")).thenReturn(response) }
    }

    private fun user(id: UUID, role: String = "STUDENT", status: String = "ACTIVE"): UserResponse =
        UserResponse.newBuilder()
            .setPublicId(id.toString())
            .setStatus(status)
            .addRoles(role)
            .build()
}
