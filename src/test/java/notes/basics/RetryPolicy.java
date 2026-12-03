package notes.basics;

final class RetryPolicy {
    enum Verb { GET, HEAD, POST }

    record Request(Verb method, String idempotencyKey) {}

    private final int maxAttempts;

    RetryPolicy(int maxAttempts) {
        this.maxAttempts = maxAttempts;
    }

    boolean mayRetry(Request request, int status, int completedAttempts) {
        if (completedAttempts >= maxAttempts || (status != 429 && status != 503)) {
            return false;
        }
        return switch (request.method()) {
            case GET, HEAD -> true;
            case POST -> request.idempotencyKey() != null && !request.idempotencyKey().isBlank();
        };
    }
}
