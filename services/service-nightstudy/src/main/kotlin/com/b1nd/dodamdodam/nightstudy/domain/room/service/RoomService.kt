package com.b1nd.dodamdodam.nightstudy.domain.room.service

import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.repository.nightStudy.NightStudyQueryRepository
import com.b1nd.dodamdodam.nightstudy.domain.room.command.RoomPeriodCommand
import com.b1nd.dodamdodam.nightstudy.domain.room.entity.RoomEntity
import com.b1nd.dodamdodam.nightstudy.domain.room.exception.InvalidPersonalRoomClassException
import com.b1nd.dodamdodam.nightstudy.domain.room.exception.InvalidPersonalRoomFloorException
import com.b1nd.dodamdodam.nightstudy.domain.room.exception.PersonalRoomAlreadyExistsException
import com.b1nd.dodamdodam.nightstudy.domain.room.exception.PersonalRoomClassRequiredException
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
        val isPersonal = room.type == NightStudyType.PERSONAL
        if (isPersonal) validatePersonalRoom(room)
        checkNameExists(room.name)
        if (isPersonal) checkPersonalRoomExists(room)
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

    private fun validatePersonalRoom(room: RoomEntity) {
        val grade = room.grade ?: throw PersonalRoomClassRequiredException()
        val classNo = room.classNo ?: throw PersonalRoomClassRequiredException()
        val isValidClass = when (grade) {
            1, 2 -> classNo >= 1
            3 -> classNo == RoomEntity.GRADE_COMMON_CLASS_NO
            else -> false
        }
        if (!isValidClass) throw InvalidPersonalRoomClassException()
        if (room.floor !in PERSONAL_ROOM_FLOORS) throw InvalidPersonalRoomFloorException()
    }

    private fun checkPersonalRoomExists(room: RoomEntity) {
        if (roomRepository.existsByTypeAndGradeAndClassNo(room.type, room.grade!!, room.classNo!!)) {
            throw PersonalRoomAlreadyExistsException()
        }
    }

    private companion object {
        val PERSONAL_ROOM_FLOORS = 2..3
    }
}

class PersonalRoomMappings(
    val rooms: List<RoomEntity>
) {
    fun resolve(grade: Int, room: Int): RoomEntity? =
        rooms.firstOrNull { it.grade == grade && it.classNo == room }
            ?: rooms.firstOrNull { it.grade == grade && it.classNo == RoomEntity.GRADE_COMMON_CLASS_NO }
}