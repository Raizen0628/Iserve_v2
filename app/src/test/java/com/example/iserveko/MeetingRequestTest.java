package com.example.iserveko;

import com.google.firebase.Timestamp;

import org.junit.Test;

import java.util.Date;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public class MeetingRequestTest {

    @Test
    public void handlesTimestampNullAndStringFieldsWithoutCrashing() {
        MeetingRequest req = new MeetingRequest();
        req.setDocumentId("doc-1");
        req.setMeetingDate(new Timestamp(new Date(1735689600000L)));
        req.setMeetingTime("9:00 AM");
        req.setRequestDate(new Timestamp(new Date(1735603200000L)));
        req.setProposedDate(new Timestamp(new Date(1735776000000L)));
        req.setProposedTime(null);
        req.setDecidedAt(new Timestamp(new Date(1735689600000L)));
        req.setRescheduleCountRaw(null);

        assertEquals(0, req.getRescheduleCount());
        assertEquals("", req.getProposedTime());
        assertEquals("", req.getResidentName());
        assertEquals("", req.getResidentEmail());
        assertEquals("", req.getPurpose());
        assertEquals("Pending", req.getStatus());
        assertNotNull(req.getMeetingDate());
        assertNotNull(req.getRequestDate());
        assertNotNull(req.getProposedDate());
        assertNotNull(req.getDecidedAt());

        req.setRescheduleCountRaw("3");
        assertEquals(3, req.getRescheduleCount());

        req.setRescheduleCountRaw(2L);
        assertEquals(2, req.getRescheduleCount());
    }

    @Test
    public void legacyUidAndRemarksFallbacksWork() {
        MeetingRequest req = new MeetingRequest();
        req.setLegacyResidentUid("legacy-uid-1");
        req.setLegacyRemarks("Legacy remark");

        assertEquals("legacy-uid-1", req.getResidentUid());
        assertEquals("Legacy remark", req.getRemarks());

        req.setResidentUid("new-uid-2");
        req.setRemarks("Official remark");

        assertEquals("new-uid-2", req.getResidentUid());
        assertEquals("Official remark", req.getRemarks());
    }
}
