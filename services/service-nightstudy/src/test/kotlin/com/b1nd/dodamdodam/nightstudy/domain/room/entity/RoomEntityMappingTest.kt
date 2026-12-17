package com.b1nd.dodamdodam.nightstudy.domain.room.entity

import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.entity.NightStudyEntity
import jakarta.persistence.Column
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.JoinColumn
import jakarta.persistence.Table
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class RoomEntityMappingTest {

    @Test
    fun `RoomEntity는 project_rooms 테이블에 매핑된다`() {
        assertEquals("project_rooms", RoomEntity::class.java.getAnnotation(Table::class.java).name)
    }

    @Test
    fun `type은 문자열로 저장되고 방 이름은 type별로 유일하다`() {
        val type = RoomEntity::class.java.getDeclaredField("type")
        val name = RoomEntity::class.java.getDeclaredField("name")
        val uniqueConstraint = RoomEntity::class.java.getAnnotation(Table::class.java).uniqueConstraints
            .single { it.name == "uk_project_rooms_type_name" }

        assertEquals(EnumType.STRING, type.getAnnotation(Enumerated::class.java).value)
        assertEquals(listOf("type", "name"), uniqueConstraint.columnNames.toList())
        assertFalse(name.getAnnotation(Column::class.java).unique)
    }

    @Test
    fun `심자의 배정 방과 희망 방 FK는 RoomEntity를 가리킨다`() {
        mapOf("room" to "fk_room_id", "wishRoom" to "fk_wish_room_id").forEach { (property, column) ->
            val field = NightStudyEntity::class.java.getDeclaredField(property)

            assertEquals(RoomEntity::class.java, field.type)
            assertEquals(column, field.getAnnotation(JoinColumn::class.java).name)
        }
    }
}
