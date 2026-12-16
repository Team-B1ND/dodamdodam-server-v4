package com.b1nd.dodamdodam.nightstudy.domain.room.service

import com.b1nd.dodamdodam.nightstudy.domain.room.entity.PersonalStudyRoomEntity
import com.b1nd.dodamdodam.nightstudy.domain.room.repository.PersonalStudyRoomRepository
import org.springframework.stereotype.Service

@Service
class PersonalStudyRoomService(
    private val personalStudyRoomRepository: PersonalStudyRoomRepository
) {
    fun getAll(): List<PersonalStudyRoomEntity> = personalStudyRoomRepository.findAllByOrderBySortOrderAscIdAsc()
    fun loadMappings(): PersonalStudyRoomMappings = PersonalStudyRoomMappings(getAll())
}

class PersonalStudyRoomMappings(
    val rooms: List<PersonalStudyRoomEntity>
) {

    fun resolve(grade: Int, classNo: Int): PersonalStudyRoomEntity? =
        rooms.firstOrNull { it.grade == grade && it.classNo == classNo }
            ?: rooms.firstOrNull { it.grade == grade && it.classNo == null }
}