package net.efkrdnz.minefinityironman.jarvis.ai;

public final class JarvisAiException extends Exception {
    private static final long serialVersionUID = 1L;
    private final boolean quotaExhausted;
    private final boolean credentialRejected;

    public JarvisAiException(String message) {
        this(message, false, false, null);
    }

    public JarvisAiException(String message, Throwable cause) {
        this(message, false, false, cause);
    }

    public JarvisAiException(String message, boolean quotaExhausted, boolean credentialRejected, Throwable cause) {
        super(JarvisKeyScrubber.scrub(message), cause);
        this.quotaExhausted = quotaExhausted;
        this.credentialRejected = credentialRejected;
    }

    public boolean quotaExhausted() {
        return this.quotaExhausted;
    }

    public boolean credentialRejected() {
        return this.credentialRejected;
    }
}
