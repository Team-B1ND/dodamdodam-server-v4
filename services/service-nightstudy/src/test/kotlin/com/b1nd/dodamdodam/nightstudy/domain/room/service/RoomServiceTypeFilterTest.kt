package com.b1nd.dodamdodam.nightstudy.domain.room.service

import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.repository.nightStudy.NightStudyQueryRepository
import com.b1nd.dodamdodam.nightstudy.domain.room.entity.RoomEntity
import com.b1nd.dodamdodam.nightstudy.domain.room.exception.ProjectRoomAlreadyExistsException
import com.b1nd.dodamdodam.nightstudy.domain.room.exception.ProjectRoomNotFoundException
import com.b1nd.dodamdodam.nightstudy.domain.room.repository.RoomRepository
import com.b1nd.dodamdodam.nightstudy.support.projectRoom
import com.b1nd.dodamdodam.nightstudy.support.seededPersonalRoomList
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import java.util.Optional

class RoomServiceTypeFilterTest {
    private val repository = mock(RoomRepository::class.java)
    private val service = RoomService(mock(NightStudyQueryRepository::class.java), repository)
    private val project = projectRoom(1L, "LAB1")
    private val personal = seededPersonalRoomList()
    private val personalId = personal.first().id!!

    @BeforeEach
    fun stubRepository() {
        // 필터 없는 조회는 두 타입을 모두 돌려주므로, 서비스가 이를 쓰면 개인 심자실이 노출된다.
        `when`(repository.findAll()).thenReturn(personal + project)
        `when`(repository.findById(personalId)).thenReturn(Optional.of(personal.first()))
        `when`(repository.findAllByType(NightStudyType.PROJECT)).thenReturn(listOf(project))
        `when`(repository.findByIdAndType(1L, NightStudyType.PROJECT)).thenReturn(project)
        `when`(repository.findAllByTypeOrderByGradeAscClassNoAscIdAsc(NightStudyType.PERSONAL)).thenReturn(personal)
    }

    @Test
    fun `getAll은 프로젝트실만 반환한다`() {
        assertEquals(listOf(project), service.getAll())
    }

    @Test
    fun `getById는 프로젝트실만 찾는다`() {
        assertSame(project, service.getById(1L))
        assertThrows(ProjectRoomNotFoundException::class.java) { service.getById(personalId) }
    }

    @Test
    fun `개인 심자실은 수정할 수 없다`() {
        assertThrows(ProjectRoomNotFoundException::class.java) { service.update(personalId, "새 이름", 5) }
        assertEquals("1학년 1반", personal.first().name)
        assertEquals(2, personal.first().floor)
    }

    @Test
    fun `개인 심자실은 삭제할 수 없다`() {
        assertThrows(ProjectRoomNotFoundException::class.java) { service.delete(personalId) }
        verify(repository, never()).delete(personal.first())
    }

    @Test
    fun `프로젝트실은 수정하고 삭제할 수 있다`() {
        service.update(1L, "LAB2", 3)
        service.delete(1L)

        assertEquals("LAB2", project.name)
        assertEquals(3, project.floor)
        verify(repository).delete(project)
    }

    @Test
    fun `이름 중복 검사는 개인 심자실 이름도 포함한다`() {
        `when`(repository.existsByName("1학년 1반")).thenReturn(true)
        val duplicated = RoomEntity(name = "1학년 1반", floor = 2)

        assertThrows(ProjectRoomAlreadyExistsException::class.java) { service.save(duplicated) }
        assertThrows(ProjectRoomAlreadyExistsException::class.java) { service.update(1L, "1학년 1반", 2) }
        verify(repository, never()).save(duplicated)
    }

    @Test
    fun `loadPersonalMappings는 개인 심자실만 담는다`() {
        assertEquals(personal, service.loadPersonalMappings().rooms)
    }
}
