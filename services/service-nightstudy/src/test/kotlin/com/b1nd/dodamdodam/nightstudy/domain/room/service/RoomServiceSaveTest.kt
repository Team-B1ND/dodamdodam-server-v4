package com.b1nd.dodamdodam.nightstudy.domain.room.service

import com.b1nd.dodamdodam.core.common.exception.BasicException
import com.b1nd.dodamdodam.nightstudy.application.room.data.request.SaveProjectRoomRequest
import com.b1nd.dodamdodam.nightstudy.application.room.data.toEntity
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.repository.nightStudy.NightStudyQueryRepository
import com.b1nd.dodamdodam.nightstudy.domain.room.entity.RoomEntity
import com.b1nd.dodamdodam.nightstudy.domain.room.exception.ProjectRoomExceptionCode
import com.b1nd.dodamdodam.nightstudy.domain.room.repository.RoomRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import org.springframework.http.HttpStatus

class RoomServiceSaveTest {
    private val repository = mock(RoomRepository::class.java)
    private val service = RoomService(mock(NightStudyQueryRepository::class.java), repository)

    @Test
    fun `프로젝트실은 이름 중복만 확인하고 저장한다`() {
        val room = RoomEntity(name = "LAB20", floor = 5)

        service.save(room)

        verify(repository).existsByName("LAB20")
        verify(repository).save(room)
        verifyNoMoreInteractions(repository)
    }

    @Test
    fun `프로젝트실 요청의 학년과 반은 저장하지 않는다`() {
        val room = SaveProjectRoomRequest("LAB20", 5, NightStudyType.PROJECT, grade = 9, classNo = -1).toEntity()

        service.save(room)

        assertEquals(NightStudyType.PROJECT, room.type)
        assertNull(room.grade)
        assertNull(room.classNo)
        verify(repository).save(room)
    }

    @ParameterizedTest
    @CsvSource("1, 1, 2", "2, 5, 3", "2, 100, 3", "3, 0, 2")
    fun `올바른 개인 심자실은 저장한다`(grade: Int, classNo: Int, floor: Int) {
        val room = personal(grade, classNo, floor)

        service.save(room)

        verify(repository).save(room)
    }

    @ParameterizedTest
    @CsvSource(
        ", 1, 2, PERSONAL_ROOM_CLASS_REQUIRED",
        "1, , 2, PERSONAL_ROOM_CLASS_REQUIRED",
        "0, 1, 2, INVALID_PERSONAL_ROOM_CLASS",
        "4, 1, 2, INVALID_PERSONAL_ROOM_CLASS",
        "1, 0, 2, INVALID_PERSONAL_ROOM_CLASS",
        "2, 0, 2, INVALID_PERSONAL_ROOM_CLASS",
        "3, 1, 2, INVALID_PERSONAL_ROOM_CLASS",
        "1, -1, 2, INVALID_PERSONAL_ROOM_CLASS",
        "3, -1, 2, INVALID_PERSONAL_ROOM_CLASS",
        "1, 1, 1, INVALID_PERSONAL_ROOM_FLOOR",
        "1, 1, 4, INVALID_PERSONAL_ROOM_FLOOR",
    )
    fun `잘못된 개인 심자실은 중복 확인 전에 400으로 거부한다`(
        grade: Int?,
        classNo: Int?,
        floor: Int,
        code: ProjectRoomExceptionCode,
    ) {
        assertSaveFails(personal(grade, classNo, floor), code, HttpStatus.BAD_REQUEST)
        verifyNoInteractions(repository)
    }

    @Test
    fun `같은 학년과 반의 개인 심자실이 있으면 409로 거부한다`() {
        val room = personal(2, 5, 3)
        `when`(repository.existsByTypeAndGradeAndClassNo(NightStudyType.PERSONAL, 2, 5)).thenReturn(true)

        assertSaveFails(room, ProjectRoomExceptionCode.PERSONAL_ROOM_ALREADY_EXISTS, HttpStatus.CONFLICT)
        verify(repository, never()).save(room)
    }

    @Test
    fun `이름 중복은 학년과 반 중복보다 먼저 409로 거부한다`() {
        val room = personal(2, 5, 3)
        `when`(repository.existsByName(room.name)).thenReturn(true)
        `when`(repository.existsByTypeAndGradeAndClassNo(NightStudyType.PERSONAL, 2, 5)).thenReturn(true)

        assertSaveFails(room, ProjectRoomExceptionCode.PROJECT_ROOM_ALREADY_EXISTS, HttpStatus.CONFLICT)
        verify(repository, never()).save(room)
    }

    private fun assertSaveFails(room: RoomEntity, code: ProjectRoomExceptionCode, status: HttpStatus) {
        val exception = assertThrows(BasicException::class.java) { service.save(room) }
        assertEquals(code, exception.exceptionCode)
        assertEquals(status, exception.exceptionCode.status)
    }

    private fun personal(grade: Int?, classNo: Int?, floor: Int) =
        RoomEntity(name = "새 심자실", floor = floor, type = NightStudyType.PERSONAL, grade = grade, classNo = classNo)
}
