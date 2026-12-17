package com.b1nd.dodamdodam.nightstudy.domain.room.entity

import com.b1nd.dodamdodam.core.jpa.entity.BaseTimeEntity
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Table(name = "project_rooms")
class RoomEntity(
    @Column(length = 100, nullable = false, unique = true)
    var name: String,

    @Column(nullable = false)
    var floor: Int,

    @Enumerated(EnumType.STRING)
    @Column(length = 10, nullable = false)
    var type: NightStudyType = NightStudyType.PROJECT,

    @Column
    var grade: Int? = null,

    @Column
    var room: Int? = null
) : BaseTimeEntity() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null

    val apiRoomId: String
        get() = when(type) {
            NightStudyType.PROJECT -> "PROJECT_${requireNotNull(id)}"
            NightStudyType.PERSONAL ->
                if (room != null) "CLASS_${requireNotNull(grade)}_${room}"
                else "GRADE_${requireNotNull(grade)}"
        }

    fun update(name: String, floor: Int) {
        this.name = name
        this.floor = floor
    }
}