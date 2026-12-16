package com.b1nd.dodamdodam.nightstudy.application.nightstudy

import com.b1nd.dodamdodam.core.kafka.constants.KafkaTopics
import com.b1nd.dodamdodam.core.kafka.event.notification.NotificationSendEvent
import com.b1nd.dodamdodam.core.kafka.producer.KafkaMessageProducer
import com.b1nd.dodamdodam.core.security.passport.enumerations.RoleType
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.service.NightStudyBannedService
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.service.NightStudyService
import com.b1nd.dodamdodam.nightstudy.infrastructure.user.client.UserQueryClient
import kotlinx.coroutines.runBlocking
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

@Component
class NightStudyDeadlineNotificationUseCase(
    private val nightStudyService: NightStudyService,
    private val nightStudyBannedService: NightStudyBannedService,
    private val userQueryClient: UserQueryClient,
    private val kafkaMessageProducer: KafkaMessageProducer,
) {

    companion object {
        private const val ACTIVE_STATUS = "ACTIVE"
    }

    fun notifyNotAppliedStudents() {
        val targetUserIds = findNotAppliedStudentIds()
        if (targetUserIds.isEmpty()) return

        kafkaMessageProducer.send(
            KafkaTopics.NOTIFICATION_SEND,
            NotificationSendEvent(
                appName = "nightstudy",
                title = "심야자습 신청 마감 시간 임박!!!",
                body = "심야자습 신청 마감 시간이 10분 남았습니다.",
                targetUserPublicIds = targetUserIds,
            )
        )
    }

    private fun findNotAppliedStudentIds(): List<String> {
        val studentIds = runBlocking { userQueryClient.getUsersByNameKeyword("") }
            .usersList
            .filter { it.status == ACTIVE_STATUS && RoleType.STUDENT.name in it.rolesList }
            .map { UUID.fromString(it.publicId) }

        val today = LocalDate.now(ZoneId.of("Asia/Seoul"))
        val excludedIds = nightStudyService.getAppliedUserIds(today).toSet() +
            nightStudyBannedService.getAll().map { it.userId }

        return studentIds
            .filterNot { it in excludedIds }
            .map { it.toString() }
    }
}
