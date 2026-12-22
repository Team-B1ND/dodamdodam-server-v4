package com.b1nd.dodamdodam.nightstudy.support

import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import com.b1nd.dodamdodam.nightstudy.domain.room.entity.RoomEntity
import com.b1nd.dodamdodam.nightstudy.domain.room.service.PersonalRoomMappings

fun projectRoom(id: Long, name: String, floor: Int = 2): RoomEntity =
    RoomEntity(name = name, floor = floor).withId(id)

fun personalRoom(id: Long, name: String, floor: Int, grade: Int, classNo: Int): RoomEntity =
    RoomEntity(name = name, floor = floor, type = NightStudyType.PERSONAL, grade = grade, classNo = classNo).withId(id)

/** V20261216 시드 데이터를 V20261217로 옮긴 결과와 같은 개인 심자실 목록 */
fun seededPersonalRoomList(): List<RoomEntity> = listOf(
    personalRoom(101L, "1학년 1반", floor = 2, grade = 1, classNo = 1),
    personalRoom(102L, "1학년 2반", floor = 2, grade = 1, classNo = 2),
    personalRoom(103L, "1학년 3반", floor = 2, grade = 1, classNo = 3),
    personalRoom(104L, "1학년 4반", floor = 3, grade = 1, classNo = 4),
    personalRoom(105L, "2학년 1반", floor = 3, grade = 2, classNo = 1),
    personalRoom(106L, "2학년 2반", floor = 3, grade = 2, classNo = 2),
    personalRoom(107L, "2학년 3반", floor = 3, grade = 2, classNo = 3),
    personalRoom(108L, "2학년 4반", floor = 3, grade = 2, classNo = 4),
    personalRoom(109L, "3학년 심자실", floor = 2, grade = 3, classNo = 0),
)

fun seededPersonalRooms() = PersonalRoomMappings(seededPersonalRoomList())

private fun RoomEntity.withId(id: Long): RoomEntity = apply {
    RoomEntity::class.java.getDeclaredField("id").apply { isAccessible = true }.set(this, id)
}
