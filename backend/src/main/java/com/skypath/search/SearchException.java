package com.skypath.search;

/** A search request that is well-formed but cannot be answered (unknown airport, same origin/destination). */
public class SearchException extends RuntimeException {

    public enum Reason { UNKNOWN_AIRPORT, SAME_ORIGIN_AND_DESTINATION }

    private final Reason reason;
    private final String field;

    public SearchException(Reason reason, String field, String message) {
        super(message);
        this.reason = reason;
        this.field = field;
    }

    public Reason reason() {
        return reason;
    }

    public String field() {
        return field;
    }
}
