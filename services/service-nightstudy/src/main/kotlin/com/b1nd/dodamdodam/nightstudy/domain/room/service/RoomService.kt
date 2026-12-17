package com.b1nd.dodamdodam.nightstudy.domain.room.service

import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.repository.nightStudy.NightStudyQueryRepository
import com.b1nd.dodamdodam.nightstudy.domain.room.command.RoomPeriodCommand
import com.b1nd.dodamdodam.nightstudy.domain.room.entity.RoomEntity
import com.b1nd.dodamdodam.nightstudy.domain.room.exception.ProjectRoomAlreadyExistsException
import com.b1nd.dodamdodam.nightstudy.domain.room.exception.ProjectRoomNotFoundException
import com.b1nd.dodamdodam.nightstudy.domain.room.repository.RoomRepository
import org.springframework.stereotype.Service
import java.time.LocalDate

@Service
class RoomService(
    private val nightStudyQueryRepository: NightStudyQueryRepository,
    private val roomRepository: RoomRepository,
) {
    fun save(room: RoomEntity) {
        checkNameExists(room.name)
        roomRepository.save(room)
    }

    fun getAll(): List<RoomEntity> = roomRepository.findAllByType(NightStudyType.PROJECT)

    fun getInUsePeriods(): List<RoomPeriodCommand> =
        nightStudyQueryRepository.findInUseRoomPeriods(LocalDate.now())

    fun getById(id: Long): RoomEntity =
        roomRepository.findByIdAndType(id, NightStudyType.PROJECT)
            ?: throw ProjectRoomNotFoundException()

    fun update(id: Long, name: String, floor: Int) {
        checkNameExists(name)
        getById(id).update(name, floor)
    }

    fun delete(id: Long) {
        val room = getById(id)
        roomRepository.delete(room)
    }

    fun loadPersonalMappings(): PersonalRoomMappings =
        PersonalRoomMappings(roomRepository.findAllByTypeOrderByGradeAscClassNoAscIdAsc(NightStudyType.PERSONAL))

    private fun checkNameExists(name: String) {
        if (roomRepository.existsByName(name)) throw ProjectRoomAlreadyExistsException()
    }
}

class PersonalRoomMappings(
    val rooms: List<RoomEntity>
) {
    fun resolve(grade: Int, room: Int): RoomEntity? =
        rooms.firstOrNull { it.grade == grade && it.classNo == room }
            ?: rooms.firstOrNull { it.grade == grade && it.classNo == RoomEntity.GRADE_COMMON_CLASS_NO }
}