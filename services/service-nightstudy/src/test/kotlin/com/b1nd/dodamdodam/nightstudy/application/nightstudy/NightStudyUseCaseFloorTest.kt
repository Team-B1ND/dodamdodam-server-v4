package com.b1nd.dodamdodam.nightstudy.application.nightstudy

import com.b1nd.dodamdodam.grpc.outsleeping.GetOutSleepingResponse
import com.b1nd.dodamdodam.grpc.user.GetUsersResponse
import com.b1nd.dodamdodam.grpc.user.StudentInfo
import com.b1nd.dodamdodam.grpc.user.UserResponse
import com.b1nd.dodamdodam.nightstudy.application.nightstudy.data.response.NightStudyTotalCountResponse.CategoryCount
import com.b1nd.dodamdodam.nightstudy.domain.deadline.service.NightStudyDeadlineService
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.entity.NightStudyEntity
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.service.NightStudyAttendanceService
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.service.NightStudyService
import com.b1nd.dodamdodam.nightstudy.domain.room.entity.RoomEntity
import com.b1nd.dodamdodam.nightstudy.domain.room.service.RoomService
import com.b1nd.dodamdodam.nightstudy.infrastructure.outSleeping.client.OutSleepingClient
import com.b1nd.dodamdodam.nightstudy.infrastructure.user.client.UserQueryClient
import com.b1nd.dodamdodam.nightstudy.support.projectRoom
import com.b1nd.dodamdodam.nightstudy.support.seededPersonalRooms
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyList
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import java.util.UUID

class NightStudyUseCaseFloorTest {
    private val nightStudyService = mock(NightStudyService::class.java)
    private val roomService = mock(RoomService::class.java)
    private val userQueryClient = mock(UserQueryClient::class.java)
    private val outSleepingClient = mock(OutSleepingClient::class.java)
    private val useCase = NightStudyUseCase(
        nightStudyService = nightStudyService,
        nightStudyAttendanceService = mock(NightStudyAttendanceService::class.java),
        roomService = roomService,
        userQueryClient = userQueryClient,
        outSleepingClient = outSleepingClient,
        deadlineService = mock(NightStudyDeadlineService::class.java),
    )

    @Test
    fun `개인 심자는 학년과 반의 심자실 층으로 집계한다`() {
        val expected = mapOf(
            (1 to 1) to 2, (1 to 2) to 2, (1 to 3) to 2, (1 to 4) to 3,
            (2 to 1) to 3, (2 to 2) to 3, (2 to 3) to 3, (2 to 4) to 3,
            (3 to 1) to 2, (3 to 4) to 2,
        )

        expected.forEach { (student, floor) ->
            assertEquals(floor, countedFloor(NightStudyType.PERSONAL, student.first, student.second), "$student")
        }
    }

    @Test
    fun `없는 반은 기본 2층으로 집계한다`() {
        assertEquals(2, countedFloor(NightStudyType.PERSONAL, grade = 2, room = 5))
    }

    @Test
    fun `프로젝트 심자는 학생의 반이 아니라 배정된 방의 층으로 집계한다`() {
        assertEquals(3, countedFloor(NightStudyType.PROJECT, 1, 1, projectRoom(1L, "LAB13", 3)))
        assertEquals(2, countedFloor(NightStudyType.PROJECT, 2, 1, projectRoom(2L, "LAB1", 2)))
    }

    @Test
    fun `방이 없는 프로젝트 심자는 기본 2층으로 집계한다`() {
        assertEquals(2, countedFloor(NightStudyType.PROJECT, grade = 2, room = 1))
    }

    @Test
    fun `1학년부터 3학년까지만 집계한다`() {
        (1..3).forEach { assertEquals(1, countedMembers(grade = it), "$it") }
        listOf(0, 4).forEach { assertEquals(0, countedMembers(grade = it), "$it") }
    }

    private fun countedMembers(grade: Int): Int =
        count(NightStudyType.PERSONAL, grade, room = 1, assigned = null).floors.sumOf { it.male }

    private fun countedFloor(type: NightStudyType, grade: Int, room: Int, assigned: RoomEntity? = null): Int =
        count(type, grade, room, assigned).floors.single { it.male == 1 }.floor

    private fun count(type: NightStudyType, grade: Int, room: Int, assigned: RoomEntity?): CategoryCount {
        val userId = UUID.randomUUID()
        val nightStudy = mock(NightStudyEntity::class.java)
        `when`(nightStudy.id).thenReturn(1L)
        `when`(nightStudy.type).thenReturn(type)
        `when`(nightStudy.period).thenReturn(1)
        `when`(nightStudy.room).thenReturn(assigned)
        `when`(nightStudyService.getAllAllowed()).thenReturn(listOf(nightStudy))
        `when`(nightStudyService.getMembersByNightStudies(listOf(nightStudy))).thenReturn(mapOf(1L to listOf(userId)))
        `when`(roomService.loadPersonalMappings()).thenReturn(seededPersonalRooms())
        val user = UserResponse.newBuilder().setPublicId(userId.toString()).setName("학생").setGender("MALE")
            .setStudent(StudentInfo.newBuilder().setGrade(grade).setRoom(room).setNumber(1)).build()
        runBlocking {
            `when`(userQueryClient.getUsers(anyList())).thenReturn(GetUsersResponse.newBuilder().addUsers(user).build())
            `when`(outSleepingClient.getOutSleeping(anyList())).thenReturn(GetOutSleepingResponse.getDefaultInstance())
        }

        val result = useCase.countTotalMembers().data!!
        val counts = if (type == NightStudyType.PROJECT) result.project else result.personal
        return counts.period1
    }
}
