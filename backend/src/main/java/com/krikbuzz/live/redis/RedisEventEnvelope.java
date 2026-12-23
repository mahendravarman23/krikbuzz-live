package com.krikbuzz.live.redis;

/**
 * Cross-instance Redis Pub/Sub message envelope.
 */
public record RedisEventEnvelope(
        EventType eventType,
        String originInstanceId,
        String matchId,
        long seq,
        String payloadJson
) {
    public enum EventType {
        BALL,
        COMMENTARY,
        CHAT,
        LEADERBOARD,
        INNINGS_SUMMARY
    }
}
