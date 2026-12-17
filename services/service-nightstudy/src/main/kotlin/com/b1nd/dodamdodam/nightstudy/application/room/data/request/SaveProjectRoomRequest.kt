package com.b1nd.dodamdodam.nightstudy.application.room.data.request

import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull

data class SaveProjectRoomRequest(
    @NotBlank
    val name: String,
    @NotNull
    val floor: Int,
    val type: NightStudyType? = null,
    val grade: Int? = null,
    val classNo: Int? = null,
)
