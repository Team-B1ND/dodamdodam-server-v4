package com.b1nd.dodamdodam.nightstudy.application.openapi.data

import com.b1nd.dodamdodam.grpc.user.StudentInfo
import com.b1nd.dodamdodam.grpc.user.UserResponse
import com.b1nd.dodamdodam.nightstudy.application.openapi.data.response.OpenApiNightStudyResponse.Room
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.command.NightStudyWithMembersCommand.Assignment
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.command.NightStudyWithMembersCommand.Attendance
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.command.NightStudyWithMembersCommand.Participation
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.command.NightStudyWithMembersCommand.PeriodAssignment
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyAttendanceStatus.NOT_APPLIED
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import com.b1nd.dodamdodam.nightstudy.support.seededPersonalRooms
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class OpenApiPersonalRoomTest {

    @Test
    fun `모든 반 심자실은 CLASS ID와 층을 내려준다`() {
        val floors = mapOf(
            (1 to 1) to 2, (1 to 2) to 2, (1 to 3) to 2, (1 to 4) to 3,
            (2 to 1) to 3, (2 to 2) to 3, (2 to 3) to 3, (2 to 4) to 3,
        )

        assertEquals(
            floors.map { (key, floor) -> Room("CLASS_${key.first}_${key.second}", floor) },
            floors.keys.map { (grade, room) -> personalStudyRoom(grade, room) },
        )
    }

    @Test
    fun `3학년은 GRADE_3을 내려준다`() {
        assertEquals(Room("GRADE_3", 2), personalStudyRoom(3, 1))
    }

    @Test
    fun `없는 반은 심자실이 null이다`() {
        assertNull(personalStudyRoom(2, 5))
    }

    private fun personalStudyRoom(grade: Int, room: Int): Room? = UserResponse.newBuilder()
        .setName("학생")
        .setStudent(StudentInfo.newBuilder().setGrade(grade).setRoom(room).setNumber(1))
        .build()
        .toStudent(
            Participation(
                attendance = Attendance(NOT_APPLIED, NOT_APPLIED),
                assignment = Assignment(PeriodAssignment(NightStudyType.PERSONAL, null, null), null),
            ),
            seededPersonalRooms(),
        )!!.studyRoom.period1
}
