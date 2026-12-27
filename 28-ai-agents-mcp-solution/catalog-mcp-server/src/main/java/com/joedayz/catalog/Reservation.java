package com.joedayz.catalog;

public record Reservation(long id, String courseCode, String student, Status status) {

    public enum Status {
        PENDING, APPROVED
    }

    Reservation approve() {
        return new Reservation(id, courseCode, student, Status.APPROVED);
    }
}
