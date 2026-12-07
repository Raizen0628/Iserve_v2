package com.example.iserveko;

import android.util.Log;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.DocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Holds announcement publication details and optional event scheduling fields. */
public class Announcement {
    private static final String TAG = "Announcement";

    @DocumentId
    private String documentId;
    private String title;
    private String description;
    private Object date;
    private boolean isPinned;
    private Object eventDate;
    private Object eventTime;

    public Announcement() {
        // Required for Firestore
    }

    public Announcement(int id, String title, String description, String date, boolean isPinned) {
        this(String.valueOf(id), title, description, date, isPinned, null, null);
    }

    public Announcement(int id, String title, String description, String date, boolean isPinned,
                        String eventDate, String eventTime) {
        this(String.valueOf(id), title, description, date, isPinned, eventDate, eventTime);
    }

    public Announcement(String documentId, String title, String description, Object date, boolean isPinned,
                        Object eventDate, Object eventTime) {
        this.documentId = documentId;
        this.title = title != null ? title : "";
        this.description = description != null ? description : "";
        this.date = date;
        this.isPinned = isPinned;
        this.eventDate = eventDate;
        this.eventTime = eventTime;
    }

    public static Announcement fromDocument(DocumentSnapshot doc) {
        if (doc == null) return null;
        try {
            Announcement ann = doc.toObject(Announcement.class);
            if (ann != null) {
                if (ann.getDocumentId() == null || ann.getDocumentId().isEmpty()) {
                    ann.setDocumentId(doc.getId());
                }
                return ann;
            }
        } catch (Exception e) {
            Log.w(TAG, "Falling back to manual Announcement parsing for doc " + doc.getId(), e);
        }

        Announcement fallback = new Announcement();
        fallback.setDocumentId(doc.getId());
        Object titleObj = doc.get("title");
        fallback.setTitle(titleObj != null ? titleObj.toString().trim() : "");
        Object descObj = doc.get("description");
        fallback.setDescription(descObj != null ? descObj.toString().trim() : "");
        fallback.setDate(doc.get("date") != null ? doc.get("date") : doc.get("createdAt"));
        Object pinnedObj = doc.get("isPinned");
        if (pinnedObj == null) pinnedObj = doc.get("pinned");
        boolean pinned = pinnedObj instanceof Boolean
                ? (Boolean) pinnedObj
                : (pinnedObj != null && Boolean.parseBoolean(pinnedObj.toString()));
        fallback.setPinned(pinned);
        fallback.setEventDate(doc.get("eventDate"));
        fallback.setEventTime(doc.get("eventTime"));
        return fallback;
    }

    @DocumentId
    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    public int getId() { return documentId != null ? documentId.hashCode() : 0; }

    public String getTitle() { return title != null ? title : ""; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description != null ? description : ""; }
    public void setDescription(String description) { this.description = description; }

    public String getDate() {
        return parseDateObj(date);
    }
    public void setDate(Object date) { this.date = date; }

    public boolean isPinned() { return isPinned; }
    public boolean getIsPinned() { return isPinned; }
    public void setPinned(boolean pinned) { isPinned = pinned; }
    public void setIsPinned(boolean pinned) { isPinned = pinned; }

    public String getEventDate() {
        return parseDateObj(eventDate);
    }
    public void setEventDate(Object eventDate) { this.eventDate = eventDate; }

    public String getEventTime() {
        return parseDateObj(eventTime);
    }
    public void setEventTime(Object eventTime) { this.eventTime = eventTime; }

    private String parseDateObj(Object obj) {
        if (obj == null) return "";
        if (obj instanceof Timestamp) {
            return new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(((Timestamp) obj).toDate());
        }
        if (obj instanceof Date) {
            return new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format((Date) obj);
        }
        return obj.toString();
    }
}
