package dev.gustavogebhardt.hub.shared;

import java.util.List;

public record ErrorBody(ErrorDetail error) {

    public record ErrorDetail(String code, String message, List<FieldIssue> details) {
    }

    public record FieldIssue(String field, String message) {
    }

    public static ErrorBody of(String code, String message) {
        return new ErrorBody(new ErrorDetail(code, message, List.of()));
    }

    public static ErrorBody of(String code, String message, List<FieldIssue> details) {
        return new ErrorBody(new ErrorDetail(code, message, details));
    }
}
