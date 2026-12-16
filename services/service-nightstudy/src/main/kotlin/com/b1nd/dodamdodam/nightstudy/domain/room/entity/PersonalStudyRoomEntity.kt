package com.b1nd.dodamdodam.nightstudy.domain.room.entity

import com.b1nd.dodamdodam.core.jpa.entity.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Table(name = "personal_study_rooms")
class PersonalStudyRoomEntity(
    @Column(nullable = false)
    var grade: Int,

    @Column(name = "class_no")
    var classNo: Int?,

    @Column(name = "room_key", length = 50, nullable = false, unique = true)
    var roomKey: String,

    @Column(length = 100, nullable = false)
    var name: String,

    @Column(nullable = false)
    var floor: Int,

    @Column(name = "sort_order", nullable = false)
    var sortOrder: Int,
) : BaseTimeEntity() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null
}