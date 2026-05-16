package org.iecr.voting.dto;

import org.iecr.voting.enums.GatheringEventType;

import java.time.Instant;

public class GatheringEvent {

    private GatheringEventType type;
    private Long gatheringId;
    private Object payload;
    private Instant timestamp;

    public GatheringEvent() {}

    public GatheringEvent(GatheringEventType type, Long gatheringId, Object payload) {
        this.type = type;
        this.gatheringId = gatheringId;
        this.payload = payload;
        this.timestamp = Instant.now();
    }

    public GatheringEventType getType() { return type; }
    public void setType(GatheringEventType type) { this.type = type; }

    public Long getGatheringId() { return gatheringId; }
    public void setGatheringId(Long gatheringId) { this.gatheringId = gatheringId; }

    public Object getPayload() { return payload; }
    public void setPayload(Object payload) { this.payload = payload; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
}
