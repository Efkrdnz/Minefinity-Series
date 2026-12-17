package net.efkrdnz.minefinitygauntlet.law.model;

import java.util.Objects;

public record LawValidationIssue(LawValidationIssue.Severity severity, String code, String path, String message) {
    public LawValidationIssue {
        severity = Objects.requireNonNull(severity, "severity");
        code = Objects.requireNonNull(code, "code");
        path = Objects.requireNonNull(path, "path");
        message = Objects.requireNonNull(message, "message");
    }

    public enum Severity {
        ERROR,
        WARNING;
    }
}
