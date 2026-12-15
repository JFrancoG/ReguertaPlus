package com.reguerta.user.presentation.shiftcoverage

import com.reguerta.user.R
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoverageDetailDeadlineTest {
    @Test
    fun volunteerDeadlineShowsClosureFromTheInstantItExpires() {
        assertEquals(
            CoverageDeadline(volunteerDeadline, R.string.coverage_volunteer_deadline),
            coverageDetailDeadline(vacancy, nowMillis = volunteerDeadline - 1),
        )
        val closed = CoverageDeadline(volunteerDeadline, R.string.coverage_volunteering_closed)
        assertEquals(closed, coverageDetailDeadline(vacancy, nowMillis = volunteerDeadline))
        assertEquals(closed, coverageDetailDeadline(vacancy, nowMillis = volunteerDeadline + 1))
    }

    @Test
    fun timedVolunteerPhaseKeepsItsUpcomingLabelAndShowsClosureAtTheSameDeadline() {
        val timedVolunteering = vacancy.copy(
            selectionPhase = ShiftCoverageSnapshot.Phase.volunteers,
            phaseClosesAtMillis = volunteerDeadline,
        )
        assertEquals(
            CoverageDeadline(volunteerDeadline, R.string.coverage_phase_deadline),
            coverageDetailDeadline(timedVolunteering, nowMillis = volunteerDeadline - 1),
        )
        assertEquals(
            CoverageDeadline(volunteerDeadline, R.string.coverage_volunteering_closed),
            coverageDetailDeadline(timedVolunteering, nowMillis = volunteerDeadline),
        )
    }

    @Test
    fun drawAndAdministrativeDeadlinesRetainTheirOwnDatesAndLabels() {
        val laterDeadline = volunteerDeadline + 1_000
        val pendingDraw = vacancy.copy(phaseClosesAtMillis = laterDeadline)
        val administrative = pendingDraw.copy(selectionPhase = ShiftCoverageSnapshot.Phase.adminRequired)

        assertEquals(
            CoverageDeadline(laterDeadline, R.string.coverage_phase_deadline),
            coverageDetailDeadline(pendingDraw, nowMillis = laterDeadline),
        )
        assertEquals(
            CoverageDeadline(laterDeadline, R.string.coverage_admin_deadline),
            coverageDetailDeadline(administrative, nowMillis = laterDeadline),
        )
        assertNull(coverageDetailDeadline(vacancy.copy(volunteerClosesAtMillis = null), nowMillis = laterDeadline))
    }

    private val volunteerDeadline = 1_000L
    private val vacancy = ShiftCoverageSnapshot.Case(
        caseId = "case-reparto",
        shiftId = "shift-reparto",
        type = ShiftCoverageSnapshot.Kind.delivery,
        positionIndex = 0,
        status = ShiftCoverageSnapshot.Status.open,
        revision = 2,
        shiftRevision = 1,
        scheduledAtMillis = 10_000,
        writable = true,
        absentUserId = "ana",
        acceptedUserId = null,
        offer = null,
        selectionPhase = ShiftCoverageSnapshot.Phase.drawRequired,
        volunteerClosesAtMillis = volunteerDeadline,
        volunteered = false,
        updatedAtMillis = volunteerDeadline,
        administration = null,
    )
}
