package com.b1nd.dodamdodam.nightstudy.domain.room.entity

import com.b1nd.dodamdodam.nightstudy.support.personalRoom
import com.b1nd.dodamdodam.nightstudy.support.seededPersonalRoomList
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** V20261216 시드 SQL을 직접 읽어, 저장돼 있던 room_key와 계산된 apiRoomId가 같은지 확인한다. */
class RoomSeedCompatibilityTest {
    private data class Seed(val grade: Int, val classNo: Int?, val roomKey: String, val name: String, val floor: Int, val order: Int)

    private val seeds = checkNotNull(
        javaClass.getResource("/database/migration/V20261216__create_personal_study.sql")
    ).readText().let { sql ->
        Regex("""\(NOW\(\), NOW\(\), (\d+), (\d+|NULL), '([^']+)', '([^']+)', (\d+),\s*(\d+)\)""").findAll(sql).map {
            val (grade, classNo, key, name, floor, order) = it.destructured
            Seed(grade.toInt(), classNo.toIntOrNull(), key, name, floor.toInt(), order.toInt())
        }.toList()
    }

    @Test
    fun `apiRoomId는 시드의 room_key와 같다`() {
        assertEquals(9, seeds.size)
        seeds.forEach {
            assertEquals(it.roomKey, personalRoom(1L, it.name, it.floor, it.grade, it.classNo).apiRoomId)
        }
    }

    @Test
    fun `학년과 반 정렬은 시드의 sort_order와 같은 순서다`() {
        val byGradeAndRoom = seeds.sortedWith(compareBy({ it.grade }, { it.classNo ?: 0 }))

        assertEquals(seeds.sortedBy { it.order }, byGradeAndRoom)
    }

    @Test
    fun `테스트 픽스처는 시드와 일치한다`() {
        assertEquals(
            seeds.map { listOf(it.grade, it.classNo, it.name, it.floor) },
            seededPersonalRoomList().map { listOf(it.grade, it.room, it.name, it.floor) },
        )
    }
}
