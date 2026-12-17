package com.b1nd.dodamdodam.nightstudy.application.room

import com.b1nd.dodamdodam.nightstudy.application.nightstudy.NightStudyUseCase
import com.b1nd.dodamdodam.nightstudy.application.room.data.request.SaveProjectRoomRequest
import com.b1nd.dodamdodam.nightstudy.application.room.data.toEntity
import com.b1nd.dodamdodam.nightstudy.domain.deadline.service.NightStudyDeadlineService
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.repository.nightStudy.NightStudyQueryRepository
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.service.NightStudyAttendanceService
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.service.NightStudyService
import com.b1nd.dodamdodam.nightstudy.domain.room.exception.ProjectRoomNotFoundException
import com.b1nd.dodamdodam.nightstudy.domain.room.repository.RoomRepository
import com.b1nd.dodamdodam.nightstudy.domain.room.service.RoomService
import com.b1nd.dodamdodam.nightstudy.infrastructure.outSleeping.client.OutSleepingClient
import com.b1nd.dodamdodam.nightstudy.infrastructure.user.client.UserQueryClient
import com.b1nd.dodamdodam.nightstudy.support.projectRoom
import com.b1nd.dodamdodam.nightstudy.support.seededPersonalRoomList
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import java.util.Optional
import java.util.UUID

class PersonalRoomBoundaryTest {
    private val repository = mock(RoomRepository::class.java)
    private val nightStudyService = mock(NightStudyService::class.java)
    private val useCase = NightStudyUseCase(
        nightStudyService = nightStudyService,
        nightStudyAttendanceService = mock(NightStudyAttendanceService::class.java),
        roomService = RoomService(mock(NightStudyQueryRepository::class.java), repository),
        userQueryClient = mock(UserQueryClient::class.java),
        outSleepingClient = mock(OutSleepingClient::class.java),
        deadlineService = mock(NightStudyDeadlineService::class.java),
    )

    @Test
    fun `개인 심자실 ID로는 방을 배정할 수 없다`() {
        val personal = seededPersonalRoomList().first()
        val id = personal.id!!
        `when`(repository.findById(id)).thenReturn(Optional.of(personal))

        assertThrows(ProjectRoomNotFoundException::class.java) { useCase.assignRoom(UUID.randomUUID(), id) }
        verifyNoInteractions(nightStudyService)
    }

    @Test
    fun `프로젝트실 ID로는 방을 배정할 수 있다`() {
        val nightStudyId = UUID.randomUUID()
        val room = projectRoom(1L, "LAB1")
        `when`(repository.findByIdAndType(1L, NightStudyType.PROJECT)).thenReturn(room)

        useCase.assignRoom(nightStudyId, 1L)

        verify(nightStudyService).assignRoom(nightStudyId, room)
    }

    @Test
    fun `type이 없는 생성 요청은 프로젝트실을 만든다`() {
        val room = SaveProjectRoomRequest(name = "LAB20", floor = 3).toEntity()

        assertEquals(NightStudyType.PROJECT, room.type)
        assertEquals("LAB20" to 3, room.name to room.floor)
        assertNull(room.grade)
        assertNull(room.classNo)
    }

    @Test
    fun `프로젝트실 생성 요청의 학년과 반은 무시한다`() {
        listOf(null, NightStudyType.PROJECT).forEach { type ->
            val room = SaveProjectRoomRequest("LAB20", 3, type, grade = 2, classNo = 5).toEntity()

            assertEquals(NightStudyType.PROJECT, room.type)
            assertNull(room.grade)
            assertNull(room.classNo)
        }
    }

    @Test
    fun `개인 심자실 생성 요청은 학년과 반을 가진 개인 심자실을 만든다`() {
        val room = SaveProjectRoomRequest("2학년 5반", 3, NightStudyType.PERSONAL, grade = 2, classNo = 5).toEntity()

        assertEquals(NightStudyType.PERSONAL, room.type)
        assertEquals("2학년 5반" to 3, room.name to room.floor)
        assertEquals(2 to 5, room.grade to room.classNo)
        assertEquals("CLASS_2_5", room.apiRoomId)
    }
}
