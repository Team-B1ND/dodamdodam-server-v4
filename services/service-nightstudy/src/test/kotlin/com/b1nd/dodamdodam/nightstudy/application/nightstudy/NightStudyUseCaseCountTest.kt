package com.b1nd.dodamdodam.nightstudy.application.nightstudy

import com.b1nd.dodamdodam.grpc.outsleeping.GetOutSleepingResponse
import com.b1nd.dodamdodam.grpc.outsleeping.OutSleeping
import com.b1nd.dodamdodam.grpc.user.GetUsersResponse
import com.b1nd.dodamdodam.grpc.user.StudentInfo
import com.b1nd.dodamdodam.grpc.user.UserResponse
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.entity.NightStudyEntity
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import com.b1nd.dodamdodam.nightstudy.domain.deadline.service.NightStudyDeadlineService
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.service.NightStudyAttendanceService
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.service.NightStudyService
import com.b1nd.dodamdodam.nightstudy.domain.room.entity.RoomEntity
import com.b1nd.dodamdodam.nightstudy.domain.room.service.RoomService
import com.b1nd.dodamdodam.nightstudy.infrastructure.outSleeping.client.OutSleepingClient
import com.b1nd.dodamdodam.nightstudy.infrastructure.user.client.UserQueryClient
import com.b1nd.dodamdodam.nightstudy.support.seededPersonalRooms
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyList
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import java.time.LocalDate
import java.util.UUID

class NightStudyUseCaseCountTest {
    private val nightStudyService = mock(NightStudyService::class.java)
    private val nightStudyAttendanceService = mock(NightStudyAttendanceService::class.java)
    private val projectRoomService = mock(RoomService::class.java)
    private val userQueryClient = mock(UserQueryClient::class.java)
    private val outSleepingClient = mock(OutSleepingClient::class.java)
    private val useCase = NightStudyUseCase(
        nightStudyService = nightStudyService,
        nightStudyAttendanceService = nightStudyAttendanceService,
        roomService = projectRoomService,
        userQueryClient = userQueryClient,
        outSleepingClient = outSleepingClient,
        deadlineService = mock(NightStudyDeadlineService::class.java),
    )

    @BeforeEach
    fun stubPersonalRooms() {
        `when`(projectRoomService.loadPersonalMappings()).thenReturn(seededPersonalRooms())
    }

    @Test
    fun `개인과 프로젝트 심자가 겹쳐도 사용자와 차수별로 한 번만 집계한다`() {
        val userId = UUID.randomUUID()
        val personal = nightStudy(id = 1L, type = NightStudyType.PERSONAL, period = 2)
        val projectRoom = mock(RoomEntity::class.java)
        val project = nightStudy(id = 2L, type = NightStudyType.PROJECT, period = 1, room = projectRoom)

        `when`(projectRoom.floor).thenReturn(3)
        `when`(nightStudyService.getAllAllowed()).thenReturn(listOf(personal, project))
        `when`(nightStudyService.getMembersByNightStudies(listOf(personal, project))).thenReturn(
            mapOf(
                1L to listOf(userId),
                2L to listOf(userId),
            )
        )
        stubUsers(student(userId, grade = 1, room = 1, number = 1))
        stubOutSleeping()

        val result = useCase.countTotalMembers().data!!

        assertEquals(1, result.project.period1.grades.single { it.grade == 1 }.male)
        assertEquals(1, result.project.period1.floors.single { it.floor == 3 }.male)
        assertEquals(0, result.personal.period1.grades.single { it.grade == 1 }.male)
        assertEquals(0, result.project.period2.grades.single { it.grade == 1 }.male)
        assertEquals(1, result.personal.period2.grades.single { it.grade == 1 }.male)
        assertEquals(1, result.personal.period2.floors.single { it.floor == 2 }.male)
    }

    @Test
    fun `외박 중인 학생은 인원수에서 제외한다`() {
        val outSleepingUserId = UUID.randomUUID()
        val attendingUserId = UUID.randomUUID()
        val personal = nightStudy(id = 1L, type = NightStudyType.PERSONAL, period = 2)

        `when`(nightStudyService.getAllAllowed()).thenReturn(listOf(personal))
        `when`(nightStudyService.getMembersByNightStudies(listOf(personal))).thenReturn(
            mapOf(1L to listOf(outSleepingUserId, attendingUserId))
        )
        stubUsers(
            student(outSleepingUserId, grade = 1, room = 1, number = 1),
            student(attendingUserId, grade = 1, room = 1, number = 2),
        )
        stubOutSleeping(outSleeping(outSleepingUserId, endAt = LocalDate.now().plusDays(1)))

        val result = useCase.countTotalMembers().data!!

        assertEquals(1, result.personal.period1.grades.single { it.grade == 1 }.male)
        assertEquals(1, result.personal.period2.grades.single { it.grade == 1 }.male)
    }

    @Test
    fun `외박 기간이 오늘이 아니면 인원수에 포함한다`() {
        val userId = UUID.randomUUID()
        val personal = nightStudy(id = 1L, type = NightStudyType.PERSONAL, period = 1)

        `when`(nightStudyService.getAllAllowed()).thenReturn(listOf(personal))
        `when`(nightStudyService.getMembersByNightStudies(listOf(personal))).thenReturn(
            mapOf(1L to listOf(userId))
        )
        stubUsers(student(userId, grade = 1, room = 1, number = 1))
        stubOutSleeping(
            outSleeping(userId, startAt = LocalDate.now().minusDays(3), endAt = LocalDate.now().minusDays(1))
        )

        val result = useCase.countTotalMembers().data!!

        assertEquals(1, result.personal.period1.grades.single { it.grade == 1 }.male)
    }

    @Test
    fun `외박 마지막 날에는 인원수에 포함한다`() {
        val userId = UUID.randomUUID()
        val personal = nightStudy(id = 1L, type = NightStudyType.PERSONAL, period = 1)

        `when`(nightStudyService.getAllAllowed()).thenReturn(listOf(personal))
        `when`(nightStudyService.getMembersByNightStudies(listOf(personal))).thenReturn(
            mapOf(1L to listOf(userId))
        )
        stubUsers(student(userId, grade = 1, room = 1, number = 1))
        stubOutSleeping(
            outSleeping(userId, startAt = LocalDate.now().minusDays(2), endAt = LocalDate.now())
        )

        val result = useCase.countTotalMembers().data!!

        assertEquals(1, result.personal.period1.grades.single { it.grade == 1 }.male)
    }

    @Test
    fun `승인되지 않은 외박은 인원수에서 제외하지 않는다`() {
        val userId = UUID.randomUUID()
        val personal = nightStudy(id = 1L, type = NightStudyType.PERSONAL, period = 1)

        `when`(nightStudyService.getAllAllowed()).thenReturn(listOf(personal))
        `when`(nightStudyService.getMembersByNightStudies(listOf(personal))).thenReturn(
            mapOf(1L to listOf(userId))
        )
        stubUsers(student(userId, grade = 1, room = 1, number = 1))
        stubOutSleeping(outSleeping(userId, status = "PENDING"))

        val result = useCase.countTotalMembers().data!!

        assertEquals(1, result.personal.period1.grades.single { it.grade == 1 }.male)
    }

    @Test
    fun `학년과 층별로 성별 인원수를 집계한다`() {
        val maleUserId = UUID.randomUUID()
        val femaleUserId = UUID.randomUUID()
        val personal = nightStudy(id = 1L, type = NightStudyType.PERSONAL, period = 1)

        `when`(nightStudyService.getAllAllowed()).thenReturn(listOf(personal))
        `when`(nightStudyService.getMembersByNightStudies(listOf(personal))).thenReturn(
            mapOf(1L to listOf(maleUserId, femaleUserId))
        )
        stubUsers(
            student(maleUserId, grade = 1, room = 1, number = 1, gender = "MALE"),
            student(femaleUserId, grade = 2, room = 1, number = 2, gender = "FEMALE"),
        )
        stubOutSleeping()

        val result = useCase.countTotalMembers().data!!

        assertEquals(1, result.personal.period1.grades.single { it.grade == 1 }.male)
        assertEquals(0, result.personal.period1.grades.single { it.grade == 1 }.female)
        assertEquals(0, result.personal.period1.grades.single { it.grade == 2 }.male)
        assertEquals(1, result.personal.period1.grades.single { it.grade == 2 }.female)
        assertEquals(1, result.personal.period1.floors.single { it.floor == 2 }.male)
        assertEquals(1, result.personal.period1.floors.single { it.floor == 3 }.female)
        assertEquals(0, result.personal.period1.grades.single { it.grade == 3 }.male)
        assertEquals(0, result.personal.period2.floors.single { it.floor == 3 }.female)
        assertEquals(0, result.personal.period2.grades.single { it.grade == 1 }.male)
    }

    private fun nightStudy(
        id: Long,
        type: NightStudyType,
        period: Int,
        room: RoomEntity? = null,
    ): NightStudyEntity = mock(NightStudyEntity::class.java).also { nightStudy ->
        `when`(nightStudy.id).thenReturn(id)
        `when`(nightStudy.type).thenReturn(type)
        `when`(nightStudy.period).thenReturn(period)
        `when`(nightStudy.room).thenReturn(room)
    }

    private fun student(
        userId: UUID,
        grade: Int,
        room: Int,
        number: Int,
        gender: String = "MALE",
    ): UserResponse = UserResponse.newBuilder()
        .setPublicId(userId.toString())
        .setName("학생")
        .setGender(gender)
        .setStudent(
            StudentInfo.newBuilder()
                .setGrade(grade)
                .setRoom(room)
                .setNumber(number)
        )
        .build()

    private fun outSleeping(
        userId: UUID,
        startAt: LocalDate = LocalDate.now(),
        endAt: LocalDate = LocalDate.now(),
        status: String = "ALLOWED",
    ): OutSleeping = OutSleeping.newBuilder()
        .setUserId(userId.toString())
        .setStartAt(startAt.toString())
        .setEndAt(endAt.toString())
        .setStatus(status)
        .build()

    private fun stubOutSleeping(vararg outSleepings: OutSleeping) {
        val response = GetOutSleepingResponse.newBuilder().addAllOutSleepings(outSleepings.toList()).build()
        runBlocking {
            `when`(outSleepingClient.getOutSleeping(anyList())).thenReturn(response)
        }
    }

    private fun stubUsers(vararg users: UserResponse) {
        val response = GetUsersResponse.newBuilder().addAllUsers(users.toList()).build()
        runBlocking {
            `when`(userQueryClient.getUsers(anyList())).thenReturn(response)
        }
    }
}
