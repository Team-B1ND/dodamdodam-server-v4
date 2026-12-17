package com.b1nd.dodamdodam.nightstudy.domain.room.entity

import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import com.b1nd.dodamdodam.nightstudy.support.projectRoom
import com.b1nd.dodamdodam.nightstudy.support.seededPersonalRoomList
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class RoomEntityApiRoomIdTest {

    @Test
    fun `기본 타입은 PROJECT이고 학년과 반이 없다`() {
        val room = RoomEntity(name = "LAB1", floor = 2)

        assertEquals(NightStudyType.PROJECT, room.type)
        assertNull(room.grade)
        assertNull(room.classNo)
    }

    @Test
    fun `프로젝트실 API ID는 PROJECT_id 형식이다`() {
        assertEquals("PROJECT_12", projectRoom(12L, "LAB13").apiRoomId)
    }

    @Test
    fun `학년 공용 심자실 API ID는 GRADE_학년 형식이다`() {
        assertEquals("GRADE_3", seededPersonalRoomList().single { it.classNo == RoomEntity.GRADE_COMMON_CLASS_NO }.apiRoomId)
    }

    @Test
    fun `반 심자실 API ID는 기존 room_key와 같은 CLASS_학년_반 형식이다`() {
        assertEquals(
            listOf(
                "CLASS_1_1", "CLASS_1_2", "CLASS_1_3", "CLASS_1_4",
                "CLASS_2_1", "CLASS_2_2", "CLASS_2_3", "CLASS_2_4",
            ),
            seededPersonalRoomList().filter { it.classNo != RoomEntity.GRADE_COMMON_CLASS_NO }.map { it.apiRoomId },
        )
    }
}
