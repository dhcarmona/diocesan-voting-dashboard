package org.iecr.voting.dto;

import org.iecr.voting.entity.Gathering;
import org.iecr.voting.enums.GatheringStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record GatheringResponse(
        Long id,
        String name,
        LocalDate date,
        String location,
        GatheringStatus status,
        int attendanceQuorumPct,
        LocalDateTime createdAt
) {
    public static GatheringResponse from(Gathering g) {
        return new GatheringResponse(
                g.getId(),
                g.getName(),
                g.getDate(),
                g.getLocation(),
                g.getStatus(),
                g.getAttendanceQuorumPct(),
                g.getCreatedAt()
        );
    }
}
