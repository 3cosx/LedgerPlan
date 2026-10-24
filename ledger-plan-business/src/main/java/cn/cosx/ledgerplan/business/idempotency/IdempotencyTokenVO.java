package cn.cosx.ledgerplan.business.idempotency;

public record IdempotencyTokenVO(String token, long expiresInSeconds) {
}
