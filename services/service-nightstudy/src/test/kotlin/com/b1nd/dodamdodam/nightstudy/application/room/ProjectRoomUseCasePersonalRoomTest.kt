package com.b1nd.dodamdodam.nightstudy.application.room

import com.b1nd.dodamdodam.grpc.user.GetUsersResponse
import com.b1nd.dodamdodam.grpc.user.StudentInfo
import com.b1nd.dodamdodam.grpc.user.UserResponse
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.command.NightStudyRoomMemberCommand
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.exception.InvalidNightStudyTypeException
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.service.NightStudyAttendanceService
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.service.NightStudyService
import com.b1nd.dodamdodam.nightstudy.domain.room.command.RoomPeriodCommand
import com.b1nd.dodamdodam.nightstudy.domain.room.exception.ProjectRoomNotFoundException
import com.b1nd.dodamdodam.nightstudy.domain.room.service.RoomService
import com.b1nd.dodamdodam.nightstudy.infrastructure.user.client.UserQueryClient
import com.b1nd.dodamdodam.nightstudy.support.projectRoom
import com.b1nd.dodamdodam.nightstudy.support.seededPersonalRooms
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyList
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import java.time.LocalDate
import java.util.UUID

class ProjectRoomUseCasePersonalRoomTest {
    private val date = LocalDate.of(2026, 12, 17)
    private val roomService = mock(RoomService::class.java)
    private val nightStudyService = mock(NightStudyService::class.java)
    private val attendanceService = mock(NightStudyAttendanceService::class.java)
    private val userQueryClient = mock(UserQueryClient::class.java)
    private val useCase = ProjectRoomUseCase(roomService, nightStudyService, attendanceService, userQueryClient)

    @BeforeEach
    fun stubRooms() {
        `when`(roomService.loadPersonalMappings()).thenReturn(seededPersonalRooms())
        `when`(roomService.getAll()).thenReturn(listOf(projectRoom(2L, "LAB2", 3), projectRoom(1L, "LAB1")))
    }

    @Test
    fun `방 목록은 프로젝트실의 숫자 ID와 사용 여부만 내려준다`() {
        `when`(roomService.getInUsePeriods()).thenReturn(listOf(RoomPeriodCommand(2L, 1)))

        val rooms = useCase.getAll().data!!

        assertEquals(listOf(2L, 1L), rooms.map { it.id })
        assertEquals(listOf("LAB2", "LAB1"), rooms.map { it.name })
        assertEquals(listOf(3, 2), rooms.map { it.floor })
        assertEquals(listOf(true, false), rooms.map { it.inUse.period1 })
        assertEquals(listOf(false, false), rooms.map { it.inUse.period2 })
    }

    @Test
    fun `실별 현황은 기존 ID와 이름을 기존 순서대로 내려준다`() {
        val rooms = useCase.getAllWithStatus(date, 1).data!!

        assertEquals(
            listOf(
                "CLASS_1_1" to "1학년 1반", "CLASS_1_2" to "1학년 2반",
                "CLASS_1_3" to "1학년 3반", "CLASS_1_4" to "1학년 4반",
                "CLASS_2_1" to "2학년 1반", "CLASS_2_2" to "2학년 2반",
                "CLASS_2_3" to "2학년 3반", "CLASS_2_4" to "2학년 4반",
                "GRADE_3" to "3학년 심자실",
                "PROJECT_1" to "LAB1", "PROJECT_2" to "LAB2",
            ),
            rooms.map { it.roomId to it.roomName },
        )
    }

    @Test
    fun `3학년은 GRADE_3 상세에서 조회된다`() {
        stubPersonalStudent(grade = 3, room = 2)

        assertEquals(1, useCase.getByRoomId("GRADE_3", date, 1).data!!.roomMember.size)
    }

    @Test
    fun `반 학생은 CLASS ID 상세에서 조회된다`() {
        stubPersonalStudent(grade = 2, room = 3)

        assertEquals(1, useCase.getByRoomId("CLASS_2_3", date, 1).data!!.roomMember.size)
    }

    @Test
    fun `없는 반 학생은 어느 실에도 집계하지 않는다`() {
        stubPersonalStudent(grade = 2, room = 5)

        assertEquals(0, useCase.getAllWithStatus(date, 1).data!!.sumOf { it.memberCount })
        assertThrows(ProjectRoomNotFoundException::class.java) { useCase.getByRoomId("CLASS_2_5", date, 1) }
    }

    @Test
    fun `실별 현황은 1교시와 2교시만 조회할 수 있다`() {
        listOf(1, 2).forEach { assertEquals(11, useCase.getAllWithStatus(date, it).data!!.size) }
        listOf(0, 3).forEach {
            assertThrows(InvalidNightStudyTypeException::class.java) { useCase.getAllWithStatus(date, it) }
        }
    }

    private fun stubPersonalStudent(grade: Int, room: Int) {
        val userId = UUID.randomUUID()
        val user = UserResponse.newBuilder().setPublicId(userId.toString()).setName("학생")
            .setStudent(StudentInfo.newBuilder().setGrade(grade).setRoom(room).setNumber(1)).build()
        `when`(nightStudyService.getAllowedRoomMembers(date, 1))
            .thenReturn(listOf(NightStudyRoomMemberCommand(userId, NightStudyType.PERSONAL, 1, null)))
        `when`(attendanceService.getAttendedUserIds(setOf(userId), date, 1)).thenReturn(emptySet())
        runBlocking {
            `when`(userQueryClient.getUsers(anyList()))
                .thenReturn(GetUsersResponse.newBuilder().addUsers(user).build())
        }
    }
}
