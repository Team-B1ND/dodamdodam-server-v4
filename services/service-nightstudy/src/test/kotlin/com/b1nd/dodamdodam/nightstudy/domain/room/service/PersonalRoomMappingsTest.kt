package com.b1nd.dodamdodam.nightstudy.domain.room.service

import com.b1nd.dodamdodam.nightstudy.support.personalRoom
import com.b1nd.dodamdodam.nightstudy.support.seededPersonalRooms
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PersonalRoomMappingsTest {

    @Test
    fun `학년과 반이 일치하는 심자실을 찾는다`() {
        val rooms = seededPersonalRooms()

        assertEquals("1학년 1반", rooms.resolve(1, 1)?.name)
        assertEquals(3, rooms.resolve(1, 4)?.floor)
        assertEquals("2학년 4반", rooms.resolve(2, 4)?.name)
    }

    @Test
    fun `3학년은 어느 반이든 3학년 심자실을 찾는다`() {
        val rooms = seededPersonalRooms()

        (1..7).forEach { assertEquals("3학년 심자실", rooms.resolve(3, it)?.name) }
    }

    @Test
    fun `없는 반이나 없는 학년은 null이다`() {
        val rooms = seededPersonalRooms()

        assertNull(rooms.resolve(2, 5))
        assertNull(rooms.resolve(1, 5))
        assertNull(rooms.resolve(4, 1))
        assertNull(PersonalRoomMappings(emptyList()).resolve(1, 1))
    }

    @Test
    fun `학년 공용실이 먼저 나와도 반이 일치하는 심자실이 우선한다`() {
        val rooms = PersonalRoomMappings(
            listOf(
                personalRoom(1L, "공용", floor = 2, grade = 1, classNo = 0),
                personalRoom(2L, "1반", floor = 3, grade = 1, classNo = 1),
            )
        )

        assertEquals("1반", rooms.resolve(1, 1)?.name)
        assertEquals("공용", rooms.resolve(1, 2)?.name)
    }

    @Test
    fun `3학년 공용실과 반 심자실이 함께 있으면 해당 반만 반 심자실을 쓴다`() {
        val rooms = PersonalRoomMappings(
            listOf(
                personalRoom(1L, "3학년 심자실", floor = 2, grade = 3, classNo = 0),
                personalRoom(2L, "3학년 1반", floor = 3, grade = 3, classNo = 1),
            )
        )

        assertEquals("CLASS_3_1", rooms.resolve(3, 1)?.apiRoomId)
        assertEquals("GRADE_3", rooms.resolve(3, 2)?.apiRoomId)
    }
}
