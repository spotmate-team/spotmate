package com.example.spotmate;

public class VisitHistory {

    private String placeName;
    private String date;
    private String review;
    private String remainingTime;

    public VisitHistory(String placeName, String date,
                        String review, String remainingTime) {
        this.placeName = placeName;
        this.date = date;
        this.review = review;
        this.remainingTime = remainingTime;
    }

    public String getPlaceName() {
        return placeName;
    }

    public String getDate() {
        return date;
    }

    public String getReview() {
        return review;
    }

    public String getRemainingTime() {
        return remainingTime;
    }
}