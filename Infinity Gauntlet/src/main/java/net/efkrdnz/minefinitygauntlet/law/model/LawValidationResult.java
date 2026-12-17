package net.efkrdnz.minefinitygauntlet.law.model;

import java.util.List;

public record LawValidationResult(List<LawValidationIssue> issues, int nodeCount, int actionCount, int estimatedCost) {
    public static final LawValidationResult OK = new LawValidationResult(List.of(), 0, 0, 0);

    public LawValidationResult {
        issues = issues == null ? List.of() : List.copyOf(issues);
    }

    public boolean valid() {
        return this.issues.stream().noneMatch(issue -> issue.severity() == LawValidationIssue.Severity.ERROR);
    }

    public List<LawValidationIssue> errors() {
        return this.issues.stream().filter(issue -> issue.severity() == LawValidationIssue.Severity.ERROR).toList();
    }

    public List<LawValidationIssue> warnings() {
        return this.issues.stream().filter(issue -> issue.severity() == LawValidationIssue.Severity.WARNING).toList();
    }

    public String firstErrorOr(String fallback) {
        return this.issues
            .stream()
            .filter(issue -> issue.severity() == LawValidationIssue.Severity.ERROR)
            .map(LawValidationIssue::message)
            .findFirst()
            .orElse(fallback);
    }
}
