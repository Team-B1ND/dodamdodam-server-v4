package com.b1nd.dodamdodam.nightstudy.application.room.data

import com.b1nd.dodamdodam.nightstudy.domain.room.entity.RoomEntity
import com.b1nd.dodamdodam.nightstudy.application.room.data.request.SaveProjectRoomRequest
import com.b1nd.dodamdodam.nightstudy.application.room.data.response.ProjectRoomResponse
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import com.b1nd.dodamdodam.nightstudy.domain.room.command.RoomPeriodCommand

fun SaveProjectRoomRequest.toEntity(): RoomEntity {
    val isPersonal = type == NightStudyType.PERSONAL
    return RoomEntity(
        name = name,
        floor = floor,
        type = type ?: NightStudyType.PROJECT,
        grade = grade.takeIf { isPersonal },
        classNo = classNo.takeIf { isPersonal },
    )
}

fun RoomEntity.toResponse(inUsePeriods: Set<Pair<Long, Int>>): ProjectRoomResponse {
    val roomId = id!!
    return ProjectRoomResponse(
        id = roomId,
        name = name,
        floor = floor,
        inUse = ProjectRoomResponse.InUse(
            period1 = (roomId to 1) in inUsePeriods,
            period2 = (roomId to 2) in inUsePeriods,
        ),
    )
}

fun List<RoomEntity>.toResponseList(inUsePeriods: List<RoomPeriodCommand>): List<ProjectRoomResponse> {
    val index = inUsePeriods.mapTo(mutableSetOf()) { it.roomId to it.period }
    return map { it.toResponse(index) }
}