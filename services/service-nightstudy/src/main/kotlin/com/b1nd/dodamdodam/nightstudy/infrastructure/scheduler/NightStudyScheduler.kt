package com.b1nd.dodamdodam.nightstudy.infrastructure.scheduler

import com.b1nd.dodamdodam.nightstudy.application.nightstudy.NightStudyDeadlineNotificationUseCase
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class NightStudyScheduler(
    private val deadlineNotificationUseCase: NightStudyDeadlineNotificationUseCase
) {

    @Scheduled(cron = "0 20 20 * * MON-THU", zone = "Asia/Seoul")
    fun notifyApplicationDeadlineApproaching() {
        deadlineNotificationUseCase.notifyNotAppliedStudents()
    }
}
