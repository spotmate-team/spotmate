package com.example.spotmate;

// 기기에 저장하는 스팟 정보
public class Spot {
    public long id;
    public String authorName;
    public String placeName;
    public double latitude;
    public double longitude;
    public long createdAt;
    public String mediaPath;
    public String mediaType;
    public String comment;
    public String mood;
    public String tags;

    public Spot(long id, String authorName, String placeName,
                double latitude, double longitude, long createdAt,
                String mediaPath, String mediaType, String comment,
                String mood, String tags) {
        this.id = id;
        this.authorName = authorName;
        this.placeName = placeName;
        this.latitude = latitude;
        this.longitude = longitude;
        this.createdAt = createdAt;
        this.mediaPath = mediaPath;
        this.mediaType = mediaType;
        this.comment = comment;
        this.mood = mood;
        this.tags = tags;
    }

    public long getRemainingMillis() {
        return Math.max(0L, createdAt + 6L * 60L * 60L * 1000L - System.currentTimeMillis());
    }
}
