package com.b1nd.dodamdodam.nightstudy.domain.room.repository

import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import com.b1nd.dodamdodam.nightstudy.domain.room.entity.RoomEntity
import org.springframework.data.jpa.repository.JpaRepository

interface RoomRepository : JpaRepository<RoomEntity, Long> {
    fun existsByName(name: String): Boolean
    fun existsByTypeAndGradeAndClassNo(type: NightStudyType, grade: Int, classNo: Int): Boolean
    fun findAllByType(type: NightStudyType): List<RoomEntity>
    fun findAllByTypeOrderByGradeAscClassNoAscIdAsc(type: NightStudyType): List<RoomEntity>
    fun findByIdAndType(id: Long, type: NightStudyType): RoomEntity?
}
