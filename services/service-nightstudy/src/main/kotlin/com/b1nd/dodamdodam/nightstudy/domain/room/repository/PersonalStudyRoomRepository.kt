package com.b1nd.dodamdodam.nightstudy.domain.room.repository

import com.b1nd.dodamdodam.nightstudy.domain.room.entity.PersonalStudyRoomEntity
import org.springframework.data.jpa.repository.JpaRepository

interface PersonalStudyRoomRepository : JpaRepository<PersonalStudyRoomEntity, Long> {
    fun findAllByOrderBySortOrderAscIdAsc(): List<PersonalStudyRoomEntity>
}