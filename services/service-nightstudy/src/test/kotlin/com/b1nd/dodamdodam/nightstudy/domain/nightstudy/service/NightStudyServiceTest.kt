package com.b1nd.dodamdodam.nightstudy.domain.nightstudy.service

import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.entity.NightStudyEntity
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.entity.NightStudyMemberEntity
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyStatusType
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.enumeration.NightStudyType
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.exception.NightStudyBannedException
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.exception.PeriodOverlappedException
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.repository.nightStudy.NightStudyBannedRepository
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.repository.nightStudy.NightStudyQueryRepository
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.repository.nightStudy.NightStudyRepository
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.repository.nightStudyMember.NightStudyMemberQueryRepository
import com.b1nd.dodamdodam.nightstudy.domain.nightstudy.repository.nightStudyMember.NightStudyMemberRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import java.time.LocalDate
import java.util.UUID

class NightStudyServiceTest {
    private val nightStudyRepository = mock(NightStudyRepository::class.java)
    private val nightStudyQueryRepository = mock(NightStudyQueryRepository::class.java)
    private val nightStudyMemberRepository = mock(NightStudyMemberRepository::class.java)
    private val nightStudyMemberQueryRepository = mock(NightStudyMemberQueryRepository::class.java)
    private val bannedRepository = mock(NightStudyBannedRepository::class.java)
    private val service = NightStudyService(
        nightStudyRepository = nightStudyRepository,
        nightStudyQueryRepository = nightStudyQueryRepository,
        nightStudyMemberRepository = nightStudyMemberRepository,
        nightStudyMemberQueryRepository = nightStudyMemberQueryRepository,
        bannedRepository = bannedRepository,
    )

    @Test
    fun `프로젝트 승인 시 상태만 변경하고 다른 심자를 생성하지 않는다`() {
        val publicId = UUID.randomUUID()
        val memberId = UUID.randomUUID()
        val project = nightStudy(NightStudyType.PROJECT)
        `when`(nightStudyRepository.findByPublicIdForUpdate(publicId)).thenReturn(project)
        `when`(nightStudyMemberQueryRepository.findAllUserIdsByNightStudy(project)).thenReturn(listOf(memberId))

        service.allow(publicId)

        assertEquals(NightStudyStatusType.ALLOWED, project.status)
        verify(nightStudyRepository, never()).save(org.mockito.ArgumentMatchers.any())
    }

    @Test
    fun `개인 심자 승인 시 상태만 변경한다`() {
        val publicId = UUID.randomUUID()
        val userId = UUID.randomUUID()
        val personal = nightStudy(NightStudyType.PERSONAL)
        `when`(nightStudyRepository.findByPublicIdForUpdate(publicId)).thenReturn(personal)
        `when`(nightStudyMemberQueryRepository.findAllUserIdsByNightStudy(personal)).thenReturn(listOf(userId))

        service.allow(publicId)

        assertEquals(NightStudyStatusType.ALLOWED, personal.status)
        verify(nightStudyRepository, never()).save(org.mockito.ArgumentMatchers.any())
    }

    @Test
    fun `신청자에게 같은 교시에 겹치는 심자가 있으면 신청할 수 없다`() {
        val userId = UUID.randomUUID()
        val personal = nightStudy(NightStudyType.PERSONAL)
        `when`(
            nightStudyQueryRepository.existsByUserIdsAndPeriodOverlap(
                listOf(userId),
                personal.period,
                NightStudyType.PERSONAL,
                personal.startAt,
                personal.endAt,
            )
        ).thenReturn(true)

        assertThrows(PeriodOverlappedException::class.java) {
            service.save(personal, userId, null)
        }

        verify(nightStudyRepository, never()).save(org.mockito.ArgumentMatchers.any())
    }

    @Test
    fun `프로젝트 리더에게 겹치는 프로젝트 심자가 있으면 신청할 수 없다`() {
        val leaderId = UUID.randomUUID()
        val memberId = UUID.randomUUID()
        val project = nightStudy(NightStudyType.PROJECT)
        `when`(
            nightStudyQueryRepository.existsByUserIdsAndPeriodOverlap(
                listOf(leaderId, memberId),
                project.period,
                NightStudyType.PROJECT,
                project.startAt,
                project.endAt,
            )
        ).thenReturn(true)

        assertThrows(PeriodOverlappedException::class.java) {
            service.save(project, leaderId, listOf(memberId))
        }

        verify(nightStudyRepository, never()).save(org.mockito.ArgumentMatchers.any())
    }

    @Test
    fun `프로젝트 멤버에게 겹치는 프로젝트 심자가 있으면 신청할 수 없다`() {
        val leaderId = UUID.randomUUID()
        val memberId = UUID.randomUUID()
        val project = nightStudy(NightStudyType.PROJECT)
        `when`(
            nightStudyQueryRepository.existsByUserIdsAndPeriodOverlap(
                listOf(leaderId, memberId),
                project.period,
                NightStudyType.PROJECT,
                project.startAt,
                project.endAt,
            )
        ).thenReturn(true)

        assertThrows(PeriodOverlappedException::class.java) {
            service.save(project, leaderId, listOf(memberId))
        }

        verify(nightStudyRepository, never()).save(org.mockito.ArgumentMatchers.any())
    }

    @Test
    fun `겹치는 심자가 없으면 신청이 저장된다`() {
        val userId = UUID.randomUUID()
        val personal = nightStudy(NightStudyType.PERSONAL)
        `when`(nightStudyRepository.save(personal)).thenReturn(personal)

        service.save(personal, userId, null)

        verify(nightStudyRepository).save(personal)
        verify(nightStudyQueryRepository).existsByUserIdsAndPeriodOverlap(
            listOf(userId),
            personal.period,
            NightStudyType.PERSONAL,
            personal.startAt,
            personal.endAt,
        )
    }

    @Test
    fun `신청자가 신청 시작일에 정지 중이면 신청할 수 없다`() {
        val userId = UUID.randomUUID()
        val personal = nightStudy(NightStudyType.PERSONAL)
        `when`(bannedRepository.existsByUserIdInAndEndAtGreaterThanEqual(listOf(userId), personal.startAt)).thenReturn(true)

        assertThrows(NightStudyBannedException::class.java) {
            service.save(personal, userId, null)
        }

        verify(nightStudyRepository, never()).save(org.mockito.ArgumentMatchers.any())
    }

    @Test
    fun `정지 여부는 신청 종료일이 아니라 시작일 기준으로 판단한다`() {
        val userId = UUID.randomUUID()
        val personal = nightStudy(NightStudyType.PERSONAL)
        `when`(bannedRepository.existsByUserIdInAndEndAtGreaterThanEqual(listOf(userId), personal.endAt)).thenReturn(true)
        `when`(bannedRepository.existsByUserIdInAndEndAtGreaterThanEqual(listOf(userId), personal.startAt)).thenReturn(false)
        `when`(nightStudyRepository.save(personal)).thenReturn(personal)

        service.save(personal, userId, null)

        verify(nightStudyRepository).save(personal)
    }

    @Test
    fun `프로젝트 멤버가 신청 시작일에 정지 중이면 신청할 수 없다`() {
        val leaderId = UUID.randomUUID()
        val memberId = UUID.randomUUID()
        val project = nightStudy(NightStudyType.PROJECT)
        `when`(bannedRepository.existsByUserIdInAndEndAtGreaterThanEqual(listOf(leaderId, memberId), project.startAt)).thenReturn(true)

        assertThrows(NightStudyBannedException::class.java) {
            service.save(project, leaderId, listOf(memberId))
        }

        verify(nightStudyRepository, never()).save(org.mockito.ArgumentMatchers.any())
    }

    @Test
    fun `정지와 겹침이 함께 있으면 정지 예외가 먼저 발생한다`() {
        val leaderId = UUID.randomUUID()
        val memberId = UUID.randomUUID()
        val project = nightStudy(NightStudyType.PROJECT)
        val userIds = listOf(leaderId, memberId)
        `when`(bannedRepository.existsByUserIdInAndEndAtGreaterThanEqual(userIds, project.startAt)).thenReturn(true)
        `when`(
            nightStudyQueryRepository.existsByUserIdsAndPeriodOverlap(
                userIds,
                project.period,
                NightStudyType.PROJECT,
                project.startAt,
                project.endAt,
            )
        ).thenReturn(true)

        assertThrows(NightStudyBannedException::class.java) {
            service.save(project, leaderId, listOf(memberId))
        }

        verify(nightStudyRepository, never()).save(org.mockito.ArgumentMatchers.any())
    }

    @Test
    fun `프로젝트 신청 시 정지와 겹침 검사는 인원 수와 관계없이 한 번씩만 실행한다`() {
        val leaderId = UUID.randomUUID()
        val members = listOf(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID())
        val project = nightStudy(NightStudyType.PROJECT)
        val userIds = listOf(leaderId) + members
        `when`(nightStudyRepository.save(project)).thenReturn(project)

        service.save(project, leaderId, members)

        verify(bannedRepository).existsByUserIdInAndEndAtGreaterThanEqual(userIds, project.startAt)
        verify(nightStudyQueryRepository).existsByUserIdsAndPeriodOverlap(
            userIds,
            project.period,
            NightStudyType.PROJECT,
            project.startAt,
            project.endAt,
        )
    }

    @Test
    fun `멤버 목록에 리더나 같은 멤버가 중복되면 한 번만 저장하고 리더는 한 명이다`() {
        val leaderId = UUID.randomUUID()
        val memberId = UUID.randomUUID()
        val project = nightStudy(NightStudyType.PROJECT)
        `when`(nightStudyRepository.save(project)).thenReturn(project)
        @Suppress("UNCHECKED_CAST")
        val captor = ArgumentCaptor.forClass(Iterable::class.java) as ArgumentCaptor<Iterable<NightStudyMemberEntity>>

        service.save(project, leaderId, listOf(leaderId, memberId, memberId))

        verify(nightStudyMemberRepository).saveAll(captor.capture())
        val saved = captor.value.toList()
        assertEquals(listOf(leaderId, memberId), saved.map { it.userId })
        assertEquals(listOf(true, false), saved.map { it.isLeader })
    }

    @Test
    fun `승인 시에는 겹침을 검사하지 않는다`() {
        val publicId = UUID.randomUUID()
        val project = nightStudy(NightStudyType.PROJECT)
        `when`(nightStudyRepository.findByPublicIdForUpdate(publicId)).thenReturn(project)

        service.allow(publicId)

        assertEquals(NightStudyStatusType.ALLOWED, project.status)
        verify(nightStudyMemberQueryRepository, never()).findAllUserIdsByNightStudy(project)
    }

    @Test
    fun `프로젝트 거절 시 상태와 거절 사유를 변경한다`() {
        val publicId = UUID.randomUUID()
        val project = nightStudy(NightStudyType.PROJECT).apply { allow() }
        `when`(nightStudyRepository.findByPublicIdForUpdate(publicId)).thenReturn(project)

        service.reject(publicId, "프로젝트 거절")

        assertEquals(NightStudyStatusType.REJECTED, project.status)
        assertEquals("프로젝트 거절", project.rejectionReason)
    }

    @Test
    fun `프로젝트 대기 전환 시 거절 사유를 지운다`() {
        val publicId = UUID.randomUUID()
        val project = nightStudy(NightStudyType.PROJECT).apply { reject("프로젝트 거절") }
        `when`(nightStudyRepository.findByPublicIdForUpdate(publicId)).thenReturn(project)

        service.pending(publicId)

        assertEquals(NightStudyStatusType.PENDING, project.status)
        assertEquals(null, project.rejectionReason)
    }

    @Test
    fun `프로젝트 삭제 시 멤버와 프로젝트를 삭제한다`() {
        val publicId = UUID.randomUUID()
        val userId = UUID.randomUUID()
        val project = nightStudy(NightStudyType.PROJECT)
        `when`(nightStudyRepository.findByPublicIdForUpdate(publicId)).thenReturn(project)
        `when`(nightStudyMemberRepository.existsByNightStudyAndUserId(project, userId)).thenReturn(true)
        `when`(nightStudyMemberQueryRepository.findLeaderUserIdByNightStudy(project)).thenReturn(userId)

        service.delete(userId, publicId)

        verify(nightStudyMemberRepository).deleteAllByNightStudy(project)
        verify(nightStudyRepository).delete(project)
    }

    private fun nightStudy(type: NightStudyType): NightStudyEntity {
        val nightStudy = NightStudyEntity(
            description = "심자",
            period = 1,
            startAt = LocalDate.of(2026, 8, 18),
            endAt = LocalDate.of(2026, 8, 21),
            needPhone = false,
            type = type,
        )
        NightStudyEntity::class.java.getDeclaredField("id").apply {
            isAccessible = true
            set(nightStudy, 1L)
        }
        return nightStudy
    }
}
