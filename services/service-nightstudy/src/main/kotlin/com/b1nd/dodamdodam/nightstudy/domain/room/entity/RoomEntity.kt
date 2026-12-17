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
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
    name = "project_rooms",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_project_rooms_type_name",
            columnNames = ["type", "name"]
        )
    ]
)
class RoomEntity(
    @Column(length = 100, nullable = false)
    var name: String,

    @Column(nullable = false)
    var floor: Int,

    @Enumerated(EnumType.STRING)
    @Column(length = 10, nullable = false)
    var type: NightStudyType = NightStudyType.PROJECT,

    @Column
    var grade: Int? = null,

    @Column(name = "class_no")
    var classNo: Int? = null
) : BaseTimeEntity() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null

    val apiRoomId: String
        get() = when(type) {
            NightStudyType.PROJECT -> "PROJECT_${requireNotNull(id)}"
            NightStudyType.PERSONAL -> {
                val grade = requireNotNull(grade)
                val classNo = requireNotNull(classNo)
                if (classNo == GRADE_COMMON_CLASS_NO) "GRADE_$grade" else "CLASS_${grade}_$classNo"
            }
        }

    fun update(name: String, floor: Int) {
        this.name = name
        this.floor = floor
    }

    companion object {
        const val GRADE_COMMON_CLASS_NO = 0
    }
}