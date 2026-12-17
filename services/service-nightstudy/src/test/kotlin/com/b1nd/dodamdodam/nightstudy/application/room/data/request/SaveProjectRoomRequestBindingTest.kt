package com.b1nd.dodamdodam.nightstudy.application.room.data.request

import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SaveProjectRoomRequestBindingTest {
    private val objectMapper = jacksonObjectMapper()

    @Test
    fun `이름과 층만 보내면 나머지는 null이다`() {
        assertEquals(
            SaveProjectRoomRequest("LAB20", 3, type = null, grade = null, classNo = null),
            bind("""{"name":"LAB20","floor":3}"""),
        )
    }

    @Test
    fun `type을 null로 보낼 수 있다`() {
        assertEquals(
            SaveProjectRoomRequest("LAB20", 3, type = null, grade = null, classNo = null),
            bind("""{"name":"LAB20","floor":3,"type":null}"""),
        )
    }

    @Test
    fun `개인 심자실의 학년과 반을 바인딩한다`() {
        assertEquals(
            SaveProjectRoomRequest("2학년 5반", 3, NightStudyType.PERSONAL, grade = 2, classNo = 5),
            bind("""{"name":"2학년 5반","floor":3,"type":"PERSONAL","grade":2,"classNo":5}"""),
        )
    }

    private fun bind(json: String): SaveProjectRoomRequest = objectMapper.readValue(json)
}
